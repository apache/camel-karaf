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
package org.apache.karaf.camel.test;

import java.util.function.Function;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;

import org.apache.camel.CamelContext;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.model.RouteDefinition;
import org.apache.karaf.camel.itests.AbstractCamelSingleFeatureResultMockBasedRouteSupplier;
import org.apache.karaf.camel.itests.CamelRouteSupplier;
import org.osgi.service.component.annotations.Component;

@Component(name = "karaf-camel-mongodb-gridfs-test", immediate = true, service = CamelRouteSupplier.class)
public class CamelMongodbGridfsRouteSupplier extends AbstractCamelSingleFeatureResultMockBasedRouteSupplier {

    public static final String FILE_NAME = "karaf-test.txt";
    public static final String CONTENT = "Hello GridFS from Karaf";

    private static final String URI = "mongodb-gridfs:gridfsClient?database=karaf&bucket=karafbucket";

    private MongoClient mongoClient;

    @Override
    public void configure(CamelContext camelContext) {
        mongoClient = MongoClients.create(System.getProperty("mongo.connection"));
        camelContext.getRegistry().bind("gridfsClient", mongoClient);
    }

    @Override
    protected void configureProducer(RouteBuilder builder, RouteDefinition producerRoute) {
        producerRoute.setHeader(Exchange.FILE_NAME, builder.constant(FILE_NAME))
                .to(URI + "&operation=create");
    }

    @Override
    protected Function<RouteBuilder, RouteDefinition> consumerRoute() {
        return builder -> builder.from(URI + "&delay=500&queryStrategy=FileAttribute")
                .convertBodyTo(String.class);
    }

    @Override
    public void cleanUp(CamelContext camelContext) {
        if (mongoClient != null) {
            mongoClient.close();
        }
    }
}
