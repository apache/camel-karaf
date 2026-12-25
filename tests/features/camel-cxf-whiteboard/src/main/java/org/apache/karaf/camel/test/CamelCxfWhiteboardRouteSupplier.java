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
package org.apache.karaf.camel.test;

import org.apache.camel.builder.RouteBuilder;
import org.apache.karaf.camel.itests.CamelRouteSupplier;
import org.apache.karaf.camel.test.beans.GreetingService;
import org.osgi.service.component.annotations.Component;

@Component(
        name = "karaf-camel-cxf-whiteboard-test",
        immediate = true,
        service = CamelRouteSupplier.class
)
public class CamelCxfWhiteboardRouteSupplier implements CamelRouteSupplier {

    public static final String GREETING = "Hello from the CXF servlet";
    // a relative address: no HTTP server of its own, the endpoint is only reachable through the CXF servlet that
    // camel-cxf-whiteboard registers on the OSGi Servlet Whiteboard, i.e. on /cxf/whiteboard
    public static final String ADDRESS = "/whiteboard";
    private static final String ENDPOINT_URI = "cxfrs://" + ADDRESS + "?resourceClasses="
            + GreetingService.class.getName() + "&bindingStyle=SimpleConsumer";

    @Override
    public void createRoutes(RouteBuilder builder) {
        builder.from(ENDPOINT_URI)
                .setBody(builder.constant(GREETING));
    }
}
