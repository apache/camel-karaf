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

import jakarta.servlet.Servlet;
import org.apache.cxf.Bus;
import org.apache.cxf.bus.extension.ExtensionManagerBus;
import org.apache.cxf.transport.DestinationFactoryManager;
import org.apache.cxf.transport.http.DestinationRegistry;
import org.apache.cxf.transport.http.HTTPTransportFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.osgi.framework.BundleContext;
import org.osgi.service.cm.ManagedService;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class HTTPTransportActivatorTest {

    @Mock
    private BundleContext bundleContext;

    @Test
    public void testPublishesTheDestinationRegistryWithoutRegisteringAServlet() throws Exception {
        new HTTPTransportActivator().start(bundleContext);

        verify(bundleContext).registerService(eq(DestinationRegistry.class.getName()), any(DestinationRegistry.class),
                isNull());
        verify(bundleContext).registerService(eq(HTTPTransportFactory.class.getName()),
                any(HTTPTransportFactory.class), isNull());
        // serving the registry is opt in, through the camel-cxf-whiteboard feature
        verify(bundleContext, never()).registerService(eq(Servlet.class), any(Servlet.class), any());
        verify(bundleContext, never()).registerService(eq(ManagedService.class), any(ManagedService.class), any());
    }

    @Test
    public void testBusesUseThePublishedTransportFactory() throws Exception {
        HTTPTransportActivator activator = new HTTPTransportActivator();
        activator.start(bundleContext);
        ArgumentCaptor<Object> transportFactory = ArgumentCaptor.forClass(Object.class);
        verify(bundleContext).registerService(eq(HTTPTransportFactory.class.getName()), transportFactory.capture(),
                isNull());
        Bus bus = new ExtensionManagerBus();
        try {
            // the endpoints with a relative address must be added to the published DestinationRegistry, the one
            // the CXF servlet of camel-cxf-transport-whiteboard serves, not to a registry of the bus
            assertSame(transportFactory.getValue(), httpDestinationFactory(bus));
        } finally {
            bus.shutdown(true);
            activator.stop(bundleContext);
        }

        // once stopped (e.g. camel-cxf-all refreshed), the extension is gone
        Bus other = new ExtensionManagerBus();
        try {
            assertNotSame(transportFactory.getValue(), httpDestinationFactory(other));
        } finally {
            other.shutdown(true);
        }
    }

    private static Object httpDestinationFactory(Bus bus) throws Exception {
        return bus.getExtension(DestinationFactoryManager.class)
                .getDestinationFactory("http://cxf.apache.org/transports/http");
    }

    @Test
    public void testNoDestinationRegistryWhenTheTransportIsDisabled() throws Exception {
        when(bundleContext.getProperty("org.apache.cxf.osgi.http.transport.disable")).thenReturn("true");

        new HTTPTransportActivator().start(bundleContext);

        verify(bundleContext, never()).registerService(anyString(), any(), any());
    }
}
