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

package org.apache.camel.component.cxf.transport.http.osgi;

import java.util.List;

import org.apache.cxf.bus.extension.Extension;
import org.apache.cxf.bus.extension.ExtensionRegistry;
import org.apache.cxf.common.util.CollectionUtils;
import org.apache.cxf.common.util.PropertyUtils;
import org.apache.cxf.transport.http.DestinationRegistry;
import org.apache.cxf.transport.http.DestinationRegistryImpl;
import org.apache.cxf.transport.http.HTTPConduitConfigurer;
import org.apache.cxf.transport.http.HTTPTransportFactory;
import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;
import org.osgi.framework.Constants;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.cm.ManagedServiceFactory;

public class HTTPTransportActivator implements BundleActivator {
    private static final String DISABLE_DEFAULT_HTTP_TRANSPORT = "org.apache.cxf.osgi.http.transport.disable";

    private List<Extension> extensions;

    @Override
    public void start(final BundleContext context) throws Exception {

        ConfigAdminHttpConduitConfigurer conduitConfigurer = new ConfigAdminHttpConduitConfigurer();

        registerService(context, ManagedServiceFactory.class, conduitConfigurer,
                ConfigAdminHttpConduitConfigurer.FACTORY_PID);
        registerService(context, HTTPConduitConfigurer.class, conduitConfigurer,
                "org.apache.cxf.http.conduit-configurer");

        if (PropertyUtils.isTrue(context.getProperty(DISABLE_DEFAULT_HTTP_TRANSPORT))) {
            return;
        }

        DestinationRegistry destinationRegistry = new DestinationRegistryImpl();
        HTTPTransportFactory transportFactory = new HTTPTransportFactory(destinationRegistry);

        // Endpoints with a relative address (e.g. cxf:///hello) are added to this registry. They are only served
        // when camel-cxf-transport-whiteboard (the camel-cxf-whiteboard feature) registers a CXF servlet for it as
        // an OSGi Servlet Whiteboard service: it isn't done here, so that installing a whiteboard for another
        // purpose doesn't expose them
        context.registerService(DestinationRegistry.class.getName(), destinationRegistry, null);
        context.registerService(HTTPTransportFactory.class.getName(), transportFactory, null);

        // Upstream, the CXF HTTP transport is a bundle of its own, and CXFExtensionBundleListener makes every bus use
        // the HTTPTransportFactory it registers as a service. camel-cxf-all embeds it, and the listener skips its own
        // bundle: register the extension here, or each bus creates its own HTTPTransportFactory and registry, and
        // the endpoints with a relative address never reach the registry published above
        extensions = List.of(createTransportFactoryExtension(transportFactory));
        ExtensionRegistry.addExtensions(extensions);
    }

    private static Extension createTransportFactoryExtension(final HTTPTransportFactory transportFactory) {
        Extension extension = new Extension(HTTPTransportFactory.class) {

            @Override
            public Object getLoadedObject() {
                return transportFactory;
            }

            @Override
            public Extension cloneNoObject() {
                return this;
            }
        };
        extension.setDeferred(true);
        return extension;
    }

    private <T> ServiceRegistration<T> registerService(BundleContext context, Class<T> serviceInterface,
                                                       T serviceObject, String servicePid) {
        return context.registerService(serviceInterface, serviceObject,
                CollectionUtils.singletonDictionary(Constants.SERVICE_PID, servicePid));
    }

    @Override
    public void stop(BundleContext context) throws Exception {
        // the services are unregistered with the bundle
        if (extensions != null) {
            ExtensionRegistry.removeExtensions(extensions);
            extensions = null;
        }
    }
}
