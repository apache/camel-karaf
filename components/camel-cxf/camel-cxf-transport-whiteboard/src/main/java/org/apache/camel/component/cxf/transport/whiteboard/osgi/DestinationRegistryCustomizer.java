/**
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements. See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License. You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.apache.camel.component.cxf.transport.whiteboard.osgi;

import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.apache.cxf.common.logging.LogUtils;
import org.apache.cxf.transport.http.DestinationRegistry;
import org.apache.cxf.transport.servlet.CXFNonSpringServlet;
import org.osgi.framework.BundleContext;
import org.osgi.framework.Constants;
import org.osgi.framework.ServiceReference;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.cm.ManagedService;
import org.osgi.util.tracker.ServiceTrackerCustomizer;

/**
 * Registers a CXF servlet, configured by the {@code org.apache.cxf.osgi} PID, for the {@link DestinationRegistry}
 * published by the HTTP transport of camel-cxf-all, and removes it when that registry goes away.
 */
class DestinationRegistryCustomizer
        implements ServiceTrackerCustomizer<DestinationRegistry, DestinationRegistryCustomizer.ServletPublisher> {

    static final String CXF_CONFIG_PID = "org.apache.cxf.osgi";
    private static final Logger LOG = LogUtils.getL7dLogger(DestinationRegistryCustomizer.class);

    private final BundleContext context;
    private ServletPublisher current;

    DestinationRegistryCustomizer(BundleContext context) {
        this.context = context;
    }

    @Override
    public synchronized ServletPublisher addingService(ServiceReference<DestinationRegistry> reference) {
        if (current != null) {
            // the servlet is registered on a single context (/cxf by default), so only one registry can be served
            LOG.log(Level.WARNING, "A CXF servlet is already registered, ignoring the CXF destination registry "
                    + reference);
            return null;
        }
        DestinationRegistry registry = context.getService(reference);
        if (registry == null) {
            return null;
        }
        ServletExporter exporter = new ServletExporter(new CXFNonSpringServlet(registry, false), context);
        Hashtable<String, Object> properties = new Hashtable<>();
        properties.put(Constants.SERVICE_PID, CXF_CONFIG_PID);
        ServiceRegistration<ManagedService> registration =
                context.registerService(ManagedService.class, exporter, properties);
        current = new ServletPublisher(exporter, registration);
        return current;
    }

    @Override
    public void modifiedService(ServiceReference<DestinationRegistry> reference, ServletPublisher publisher) {
        // nothing depends on the registry service properties
    }

    @Override
    public synchronized void removedService(ServiceReference<DestinationRegistry> reference,
                                            ServletPublisher publisher) {
        publisher.close();
        context.ungetService(reference);
        if (current == publisher) {
            current = null;
        }
    }

    /**
     * The {@code org.apache.cxf.osgi} ManagedService, which (re)registers the CXF servlet on each configuration
     * update, and its registration.
     */
    static final class ServletPublisher {
        private final ServletExporter exporter;
        private final ServiceRegistration<ManagedService> registration;

        ServletPublisher(ServletExporter exporter, ServiceRegistration<ManagedService> registration) {
            this.exporter = exporter;
            this.registration = registration;
        }

        void close() {
            try {
                registration.unregister();
            } catch (IllegalStateException e) {
                // already unregistered
            }
            exporter.destroy();
        }
    }
}
