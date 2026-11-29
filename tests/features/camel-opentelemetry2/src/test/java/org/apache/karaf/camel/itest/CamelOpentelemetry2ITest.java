/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.apache.karaf.camel.itest;

import java.util.concurrent.TimeUnit;

import org.apache.camel.component.mock.MockEndpoint;
import org.apache.karaf.camel.itests.AbstractCamelSingleFeatureResultMockBasedRouteITest;
import org.apache.karaf.camel.test.CamelOpentelemetry2RouteSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.ops4j.pax.exam.junit.PaxExam;
import org.ops4j.pax.exam.spi.reactors.ExamReactorStrategy;
import org.ops4j.pax.exam.spi.reactors.PerClass;

import static org.awaitility.Awaitility.await;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(PaxExam.class)
@ExamReactorStrategy(PerClass.class)
public class CamelOpentelemetry2ITest extends AbstractCamelSingleFeatureResultMockBasedRouteITest {

    @Override
    public void configureMock(MockEndpoint mock) {
        mock.expectedBodiesReceived(CamelOpentelemetry2RouteSupplier.TRACER_STARTED);
    }

    @Test
    public void testResultMock() throws Exception {
        assertMockEndpointsSatisfied();
    }

    @Test
    public void testCustomSpanIsExported() {
        await().atMost(20, TimeUnit.SECONDS).untilAsserted(() -> {
            assertTrue("custom span not exported",
                    CamelOpentelemetry2RouteSupplier.exportedSpanNames()
                            .contains(CamelOpentelemetry2RouteSupplier.CUSTOM_SPAN_NAME));
            assertEquals(CamelOpentelemetry2RouteSupplier.CUSTOM_ATTRIBUTE_VALUE,
                    CamelOpentelemetry2RouteSupplier.exportedCustomAttribute());
        });
        // the Camel tracer must also have produced its own spans for the route
        await().atMost(20, TimeUnit.SECONDS).untilAsserted(() -> assertTrue("no Camel span exported",
                CamelOpentelemetry2RouteSupplier.exportedSpanNames().stream()
                        .anyMatch(n -> !CamelOpentelemetry2RouteSupplier.CUSTOM_SPAN_NAME.equals(n))));
    }
}
