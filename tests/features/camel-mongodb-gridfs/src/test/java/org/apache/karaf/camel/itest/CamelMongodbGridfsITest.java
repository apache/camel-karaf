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

import org.apache.camel.component.mock.MockEndpoint;
import org.apache.karaf.camel.itests.AbstractCamelSingleFeatureResultMockBasedRouteITest;
import org.apache.karaf.camel.itests.CamelKarafTestHint;
import org.apache.karaf.camel.itests.GenericContainerResource;
import org.apache.karaf.camel.itests.PaxExamWithExternalResource;
import org.apache.karaf.camel.test.CamelMongodbGridfsRouteSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.ops4j.pax.exam.spi.reactors.ExamReactorStrategy;
import org.ops4j.pax.exam.spi.reactors.PerClass;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

@CamelKarafTestHint(externalResourceProvider = CamelMongodbGridfsITest.ExternalResourceProviders.class)
@RunWith(PaxExamWithExternalResource.class)
@ExamReactorStrategy(PerClass.class)
public class CamelMongodbGridfsITest extends AbstractCamelSingleFeatureResultMockBasedRouteITest {

    private static final int MONGO_PORT = 27017;

    @Override
    public String getBodyToSend() {
        return CamelMongodbGridfsRouteSupplier.CONTENT;
    }

    @Override
    public void configureMock(MockEndpoint mock) {
        mock.expectedBodiesReceived(CamelMongodbGridfsRouteSupplier.CONTENT);
    }

    @Test
    public void testResultMock() throws Exception {
        assertMockEndpointsSatisfied();
    }

    public static final class ExternalResourceProviders {
        public static GenericContainerResource<MongoContainer> createMongoContainer() {
            MongoContainer container = new MongoContainer("mongo:8.3.17");
            return new GenericContainerResource<>(container, resource ->
                    resource.setProperty("mongo.connection",
                            "mongodb://%s:%d".formatted(container.getHost(), container.getMappedPort(MONGO_PORT))));
        }
    }

    public static class MongoContainer extends GenericContainer<MongoContainer> {
        public MongoContainer(final String image) {
            super(image);
            withExposedPorts(MONGO_PORT)
                    .waitingFor(Wait.forLogMessage(".*[Ww]aiting for connections.*", 1));
        }
    }
}
