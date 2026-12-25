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
package org.apache.karaf.camel.itest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.TimeUnit;

import org.apache.karaf.camel.itests.AbstractCamelSingleFeatureRouteITest;
import org.apache.karaf.camel.test.CamelCxfWhiteboardRouteSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.ops4j.pax.exam.junit.PaxExam;
import org.ops4j.pax.exam.spi.reactors.ExamReactorStrategy;
import org.ops4j.pax.exam.spi.reactors.PerClass;
import org.osgi.framework.Bundle;

import static org.awaitility.Awaitility.await;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

@RunWith(PaxExam.class)
@ExamReactorStrategy(PerClass.class)
public class CamelCxfWhiteboardITest extends AbstractCamelSingleFeatureRouteITest {

    private static final String WHITEBOARD_TRANSPORT = "camel-cxf-transport-whiteboard";
    private static final String PAX_WEB_WHITEBOARD = "org.ops4j.pax.web.pax-web-extender-whiteboard";

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    public void testRelativeAddressIsServedThroughTheWhiteboard() throws Exception {
        assertGreetingServed(greetingUri());
    }

    @Test
    public void testRelativeAddressIsNotServedWithoutTheWhiteboardTransport() throws Exception {
        URI uri = greetingUri();
        assertGreetingServed(uri);

        Bundle transport = findBundleByName(WHITEBOARD_TRANSPORT);
        assertNotNull("The camel-cxf-whiteboard feature must install " + WHITEBOARD_TRANSPORT, transport);
        transport.stop();
        try {
            // the whiteboard stays installed: what camel-cxf leaves when another feature installs http-whiteboard
            assertEquals(Bundle.ACTIVE, findBundleByName(PAX_WEB_WHITEBOARD).getState());
            await().atMost(30, TimeUnit.SECONDS)
                    .untilAsserted(() -> assertEquals("A relative address must only be served when the CXF servlet"
                            + " is registered by camel-cxf-whiteboard", 404, get(uri).statusCode()));
        } finally {
            transport.start();
        }
        assertGreetingServed(uri);
    }

    private URI greetingUri() throws Exception {
        // the CXF servlet is registered on /cxf by default (org.apache.cxf.servlet.context in the
        // org.apache.cxf.osgi PID), and the endpoint is published there under its relative address
        return URI.create("http://localhost:%s/cxf%s/greeting".formatted(getHttpPort(),
                CamelCxfWhiteboardRouteSupplier.ADDRESS));
    }

    private void assertGreetingServed(URI uri) {
        // the servlet is registered asynchronously, once Config Admin delivers the org.apache.cxf.osgi configuration
        await().atMost(30, TimeUnit.SECONDS).untilAsserted(() -> {
            HttpResponse<String> response = get(uri);
            assertEquals(200, response.statusCode());
            assertEquals(CamelCxfWhiteboardRouteSupplier.GREETING, response.body());
        });
    }

    private HttpResponse<String> get(URI uri) throws Exception {
        return client.send(HttpRequest.newBuilder().uri(uri).header("Accept", "text/plain").build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
