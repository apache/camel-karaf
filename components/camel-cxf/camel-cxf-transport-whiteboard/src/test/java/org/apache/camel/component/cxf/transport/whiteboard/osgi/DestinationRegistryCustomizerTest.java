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

import java.util.Dictionary;

import org.apache.cxf.transport.http.DestinationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.osgi.framework.BundleContext;
import org.osgi.framework.Constants;
import org.osgi.framework.ServiceReference;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.cm.ManagedService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class DestinationRegistryCustomizerTest {

    @Mock
    private BundleContext bundleContext;
    @Mock
    private ServiceReference<DestinationRegistry> reference;
    @Mock
    private ServiceReference<DestinationRegistry> otherReference;
    @Mock
    private DestinationRegistry registry;
    @Mock
    private ServiceRegistration<ManagedService> registration;

    private DestinationRegistryCustomizer customizer;

    @BeforeEach
    public void setUp() {
        customizer = new DestinationRegistryCustomizer(bundleContext);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void testRegistersTheServletConfigurationForTheRegistry() {
        when(bundleContext.getService(reference)).thenReturn(registry);
        when(bundleContext.registerService(eq(ManagedService.class), any(ManagedService.class), any()))
                .thenReturn(registration);

        assertNotNull(customizer.addingService(reference));

        ArgumentCaptor<Dictionary<String, ?>> properties = ArgumentCaptor.forClass(Dictionary.class);
        verify(bundleContext).registerService(eq(ManagedService.class), any(ServletExporter.class),
                properties.capture());
        assertEquals("org.apache.cxf.osgi", properties.getValue().get(Constants.SERVICE_PID));
    }

    @Test
    public void testOnlyOneRegistryIsServed() {
        when(bundleContext.getService(reference)).thenReturn(registry);
        when(bundleContext.registerService(eq(ManagedService.class), any(ManagedService.class), any()))
                .thenReturn(registration);

        assertNotNull(customizer.addingService(reference));
        assertNull(customizer.addingService(otherReference), "a second servlet would clash on the same context");

        verify(bundleContext, never()).getService(otherReference);
        verify(bundleContext, times(1)).registerService(eq(ManagedService.class), any(ManagedService.class), any());
    }

    @Test
    public void testRemovingTheRegistryUnregistersTheServlet() {
        when(bundleContext.getService(reference)).thenReturn(registry);
        when(bundleContext.registerService(eq(ManagedService.class), any(ManagedService.class), any()))
                .thenReturn(registration);

        DestinationRegistryCustomizer.ServletPublisher publisher = customizer.addingService(reference);
        customizer.removedService(reference, publisher);

        verify(registration).unregister();
        verify(bundleContext).ungetService(reference);

        // once removed, a new registry (e.g. camel-cxf-all refreshed) is served again
        when(bundleContext.getService(otherReference)).thenReturn(registry);
        assertNotNull(customizer.addingService(otherReference));
    }

    @Test
    public void testNothingIsRegisteredWhenTheRegistryIsGone() {
        when(bundleContext.getService(reference)).thenReturn(null);

        assertNull(customizer.addingService(reference));

        verify(bundleContext, never()).registerService(eq(ManagedService.class), any(ManagedService.class), any());
    }
}
