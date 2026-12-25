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

import org.apache.cxf.transport.http.DestinationRegistry;
import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;
import org.osgi.util.tracker.ServiceTracker;

/**
 * Serves the CXF endpoints published with a relative address (e.g. {@code cxf:///hello}) through the OSGi Servlet
 * Whiteboard. The HTTP transport of camel-cxf-all registers its {@link DestinationRegistry} as a service, and this
 * bundle registers a CXF servlet for it. The servlet is only registered when this bundle (the camel-cxf-whiteboard
 * feature) is installed, so installing a whiteboard for another purpose doesn't expose the CXF endpoints.
 */
public class ServletWhiteboardActivator implements BundleActivator {

    private ServiceTracker<DestinationRegistry, DestinationRegistryCustomizer.ServletPublisher> tracker;

    @Override
    public void start(BundleContext context) throws Exception {
        tracker = new ServiceTracker<>(context, DestinationRegistry.class, new DestinationRegistryCustomizer(context));
        tracker.open();
    }

    @Override
    public void stop(BundleContext context) throws Exception {
        if (tracker != null) {
            tracker.close();
            tracker = null;
        }
    }
}
