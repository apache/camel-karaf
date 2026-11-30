<!--
    Licensed to the Apache Software Foundation (ASF) under one
    or more contributor license agreements.  See the NOTICE file
    distributed with this work for additional information
    regarding copyright ownership.  The ASF licenses this file
    to you under the Apache License, Version 2.0 (the
    "License"); you may not use this file except in compliance
    with the License.  You may obtain a copy of the License at

      http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing,
    software distributed under the License is distributed on an
    "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
    KIND, either express or implied.  See the License for the
    specific language governing permissions and limitations
    under the License.
-->

# Templates and framework reference

Replace `Foo`/`foo` with the feature (for example `camel-foo-bar` → `FooBar` / `foo-bar`).
Each new file starts with the ASF license header. Copy it from any
neighbouring file; the templates below leave it out.

Existing modules to copy from, by pattern:

| Pattern | Good examples |
|---------|---------------|
| 1 Dataformat / language | `camel-base64`, `camel-csv`, `camel-jackson`, `camel-gson` |
| 2 Container back-end | `camel-kafka`, `camel-couchdb`, `camel-aws2-s3`, `camel-http` |
| 3 Consumer only | `camel-core/CamelTimerRouteSupplier`, `camel-quartz` |
| 4 In-JVM server / free port | `camel-ftp` (`FtpServerResource`) |
| 5 Blueprint | `camel-jms`, `camel-quartz`, `camel-amqp` |
| 6 Several scenarios | `camel-kafka` (two ITests), `camel-jcache` (shared abstract supplier), `camel-core` (one ITest, nested route tests) |

---

## §1 pom.xml (all patterns)

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!-- ASF license header -->
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <parent>
        <groupId>org.apache.camel.karaf</groupId>
        <artifactId>camel-karaf-features-test</artifactId>
        <version><!-- same as tests/features/pom.xml --></version>
    </parent>

    <artifactId>camel-foo-test</artifactId>
    <name>Apache Camel :: Karaf :: Tests :: Features :: Foo</name>

    <!-- Only if the supplier imports component classes (custom component config, constants) -->
    <dependencies>
        <dependency>
            <groupId>org.apache.camel</groupId>
            <artifactId>camel-foo</artifactId>
            <version>${camel-version}</version>
            <scope>provided</scope>
        </dependency>
        <!-- Only for pattern 2 -->
        <dependency>
            <groupId>org.testcontainers</groupId>
            <artifactId>testcontainers</artifactId> <!-- or testcontainers-<module> -->
            <version>${testcontainers-version}</version>
            <scope>test</scope>
        </dependency>
    </dependencies>

    <build>
        <resources>
            <!-- Only when the module has src/main/resources (Blueprint XML, templates).
                 Declaring <resources> replaces Maven's default, so list it explicitly. -->
            <resource>
                <directory>${project.basedir}/src/main/resources</directory>
            </resource>
            <!-- Always: LICENSE/NOTICE into the bundle -->
            <resource>
                <directory>../../../src/main/resources</directory>
                <filtering>false</filtering>
            </resource>
        </resources>
    </build>
</project>
```

Optional `<properties>` read by the parent's `maven-bundle-plugin`:
- `camel.karaf.test.additional.imports`: extra `Import-Package` entries, each
  ending with `,`, for packages bnd cannot see (classes named only in
  Blueprint XML, or loaded by reflection). Example: `camel-cxf`.
- `camel.karaf.test.fragment.host`: makes the test bundle a fragment (rarely
  needed; see `camel-cometd`).

---

## §2 Pattern 1: dataformat / language, no external resource

`src/main/java/org/apache/karaf/camel/test/CamelFooRouteSupplier.java`
```java
package org.apache.karaf.camel.test;

import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.model.RouteDefinition;
import org.apache.karaf.camel.itests.AbstractCamelSingleFeatureResultMockBasedRouteSupplier;
import org.apache.karaf.camel.itests.CamelRouteSupplier;
import org.osgi.service.component.annotations.Component;

@Component(name = "karaf-camel-foo-test", immediate = true, service = CamelRouteSupplier.class)
public class CamelFooRouteSupplier extends AbstractCamelSingleFeatureResultMockBasedRouteSupplier {

    public static final String SAMPLE = "Hello Foo";

    @Override
    protected boolean consumerEnabled() {
        return false;
    }

    @Override
    protected void configureProducer(RouteBuilder builder, RouteDefinition producerRoute) {
        producerRoute.log("Will marshal: ${body}")
                .marshal().foo()
                .log("Will unmarshal: ${body}")
                .unmarshal().foo()
                .toF("mock:%s", getResultMockName());
    }
}
```

`src/test/java/org/apache/karaf/camel/itest/CamelFooITest.java`
```java
package org.apache.karaf.camel.itest;

import org.apache.camel.component.mock.MockEndpoint;
import org.apache.karaf.camel.itests.AbstractCamelSingleFeatureResultMockBasedRouteITest;
import org.apache.karaf.camel.test.CamelFooRouteSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.ops4j.pax.exam.junit.PaxExam;
import org.ops4j.pax.exam.spi.reactors.ExamReactorStrategy;
import org.ops4j.pax.exam.spi.reactors.PerClass;

@RunWith(PaxExam.class)
@ExamReactorStrategy(PerClass.class)
public class CamelFooITest extends AbstractCamelSingleFeatureResultMockBasedRouteITest {

    @Override
    public String getBodyToSend() {
        return CamelFooRouteSupplier.SAMPLE;
    }

    @Override
    public void configureMock(MockEndpoint mock) {
        mock.expectedBodiesReceived(CamelFooRouteSupplier.SAMPLE);
    }

    @Test
    public void testResultMock() throws Exception {
        assertMockEndpointsSatisfied();
    }
}
```

---

## §3 Pattern 2: container back-end (producer → server → consumer)

Supplier:
```java
@Component(name = "karaf-camel-foo-test", immediate = true, service = CamelRouteSupplier.class)
public class CamelFooRouteSupplier extends AbstractCamelSingleFeatureResultMockBasedRouteSupplier {

    private static final String URI = "foo://%s:%s/test".formatted(
            System.getProperty("foo.host"), System.getProperty("foo.port"));

    // Optional: configure the component programmatically (credentials, endpoint override)
    @Override
    public void configure(CamelContext camelContext) {
        // FooComponent foo = new FooComponent(); ... camelContext.addComponent("foo", foo);
    }

    @Override
    protected void configureProducer(RouteBuilder builder, RouteDefinition producerRoute) {
        producerRoute.setBody(builder.constant("OK")).to(URI);
    }

    @Override
    protected Function<RouteBuilder, RouteDefinition> consumerRoute() {
        // the base class appends .to("mock:camel-foo-test")
        return builder -> builder.from(URI).log("Received: ${body}");
    }
}
```

ITest:
```java
@CamelKarafTestHint(externalResourceProvider = CamelFooITest.ExternalResourceProviders.class)
@RunWith(PaxExamWithExternalResource.class)
@ExamReactorStrategy(PerClass.class)
public class CamelFooITest extends AbstractCamelSingleFeatureResultMockBasedRouteITest {

    @Override
    public void configureMock(MockEndpoint mock) {
        mock.expectedBodiesReceived("OK");
    }

    @Test
    public void testResultMock() throws Exception {
        assertMockEndpointsSatisfied();
    }

    public static final class ExternalResourceProviders {

        private static final int FOO_PORT = 1234;

        // Prefer a Testcontainers module class (KafkaContainer, LocalStackContainer, ...) when one exists
        public static GenericContainerResource<FooContainer> createFooContainer() {
            FooContainer container = new FooContainer("foo/foo:1.2.3"); // pinned tag
            return new GenericContainerResource<>(container, resource -> {
                resource.setProperty("foo.host", container.getHost());
                resource.setProperty("foo.port", Integer.toString(container.getMappedPort(FOO_PORT)));
            });
        }
    }

    // GenericContainerResource<T extends GenericContainer<T>> needs a self-typed container;
    // a plain GenericContainer<?> only compiles with raw types (as in camel-http), so declare one.
    public static class FooContainer extends GenericContainer<FooContainer> {
        public FooContainer(String image) {
            super(image);
            withExposedPorts(ExternalResourceProviders.FOO_PORT)
                    .waitingFor(Wait.forListeningPort());
        }
    }
}
```

Producer-only variant (request/reply, like `camel-http`): `consumerEnabled() = false`
and end the producer route with `.toF("mock:%s", getResultMockName())`.

---

## §4 Pattern 3: consumer only

```java
@Override
protected boolean producerEnabled() {
    return false;
}

@Override
protected Function<RouteBuilder, RouteDefinition> consumerRoute() {
    return builder -> builder.from("timer://testTimer?repeatCount=1")   // your scheduler/consumer URI
            .setBody(builder.constant("OK"));
}
```
The ITest expects `"OK"`. `triggerProducerRoute()` does nothing when
`direct:camel-foo-test` does not exist. `expectedBodiesReceived("OK")` also
fixes the message count to 1. If the consumer can't be limited to one firing,
use `mock.expectedMinimumMessageCount(1)` and check the first exchange body.

---

## §5 Pattern 4: custom external resource and free ports

```java
public class FooServerResource extends ExternalResourceWithPrerequisite {

    private final AvailablePortProvider ports = new AvailablePortProvider(List.of("foo.port"));
    private FooServer server;

    @Override
    protected List<ExternalResource> getPrerequisites() {
        return List.of(ports);          // started first; its properties are copied into this resource
    }

    @Override
    protected void doStart() {
        int port = Integer.parseInt(properties().get("foo.port"));
        server = new FooServer(port);
        server.start();
        setProperty("foo.username", "scott");
    }

    @Override
    protected void doStop() {
        if (server != null) {
            server.stop();
        }
    }
}
```
If you only need a port for a server that runs **inside** Karaf (jetty,
netty-http), return `new AvailablePortProvider(List.of("foo.port"))` directly
from `ExternalResourceProviders`. Use `TemporaryFile` for a temp-file path
property.

---

## §6 Pattern 5: Blueprint

No supplier class. ITest:
```java
@CamelKarafTestHint(isBlueprintTest = true)   // + externalResourceProvider / additionalRequiredFeatures if needed
@RunWith(PaxExam.class)
@ExamReactorStrategy(PerClass.class)
public class CamelFooITest extends AbstractCamelSingleFeatureResultMockBasedRouteITest { ... same body ... }
```

`src/main/resources/OSGI-INF/blueprint/route.xml` (remember the extra
`<resource>` in the pom):
```xml
<blueprint xmlns="http://www.osgi.org/xmlns/blueprint/v1.0.0"
           xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
           xmlns:ext="http://aries.apache.org/blueprint/xmlns/blueprint-ext/v1.0.0"
           xsi:schemaLocation="
             http://www.osgi.org/xmlns/blueprint/v1.0.0 https://www.osgi.org/xmlns/blueprint/v1.0.0/blueprint.xsd
             http://camel.apache.org/schema/blueprint http://camel.apache.org/schema/blueprint/camel-blueprint.xsd">

    <!-- system properties set by external resources -->
    <ext:property-placeholder placeholder-prefix="$[" placeholder-suffix="]"/>

    <camelContext id="camel" xmlns="http://camel.apache.org/schema/blueprint">
        <route id="producer-camel-foo-test">
            <from uri="direct:camel-foo-test"/>
            <to uri="foo://$[foo.host]:$[foo.port]/test"/>
        </route>
        <route id="consumer-camel-foo-test">
            <from uri="foo://$[foo.host]:$[foo.port]/test"/>
            <to uri="mock:camel-foo-test"/>
        </route>
    </camelContext>
</blueprint>
```
The test finds the first `BlueprintCamelContext` service. If there are several
contexts, set `camelContextName` in the hint, or use
`getProvider().getContext("ctx1")` (see `camel-disruptor`).

---

## §7 Pattern 6: several scenarios in one module

**A. Several ITests and suppliers** (`camel-kafka`, `camel-jcache`): give each
supplier its own `@Component` name and restrict each ITest to its supplier.
Otherwise every supplier in the bundle starts in every test.
```java
@CamelKarafTestHint(camelRouteSuppliers = "karaf-camel-kafka-compression-test", externalResourceProvider = ...)
public class CamelKafkaCompressionITest extends AbstractCamelSingleFeatureResultMockBasedRouteITest {
    @Override public String getCamelFeatureName()  { return "camel-kafka"; }       // feature to install
    @Override public String getTestComponentName() { return "camel-kafka-test"; }  // = bundle name, direct:/mock: names
```
Then the supplier must also override `getTestComponentName()` (and use
distinct `direct:`/`mock:` endpoints or route ids if both suppliers could run
together).

**B. One ITest, nested route tests** (`camel-core`, `camel-disruptor`): extend
`AbstractCamelRouteWithBundleITest`, implement `getTestBundleName()` and
`getRequiredFeatures()`, and for each scenario add a nested
`AbstractCamelSingleFeatureResultMockBasedRoute` (or `…FileBasedRoute`)
subclass that you call from a `@Test` with `new X(this).testRoutes()`. The
nested class simple name (`CamelSedaITest`) drives the `direct:`/`mock:` names
exactly as for top-level ITests.

---

## §8 Framework cheat-sheet (`tests/camel-integration-test`)

| Class | Role |
|-------|------|
| `AbstractCamelRouteITest` | Pax Exam config: Karaf + `apache-camel` features repo + `scr` + `camel-core` or `camel-blueprint`. Installs the required features and bundles in `@Before`, removes them in `@After`. Gives access to contexts and templates. |
| `AbstractCamelRouteWithBundleITest` | Installs `target/<testBundleName>-<version>.jar` and checks it is Active. |
| `AbstractCamelSingleFeatureRouteITest` | Derives the feature, bundle and component names from the class name. `getRequiredFeatures()` is final. |
| `AbstractCamelSingleFeatureResultMockBasedRouteITest` | `@Before`: `setupMock()` → `configureMock()` → `triggerProducerRoute()`. `@After`: resets the mocks. **The default base class for new tests.** |
| `AbstractCamelSingleFeatureResultFileBasedRouteITest` | Same, but you assert on `target/<component>-test` with `assertResultFileContains` / `assertResultFileIsSameAs`. |
| `AbstractCamelSingleFeatureResultMockBasedRouteSupplier` | Supplier base: producer `direct:X` → your code; consumer route → `mock:X`. Hooks: `configure(CamelContext)`, `configureProducer`, `consumerRoute`, `producerEnabled`, `consumerEnabled`, `cleanUp`. |
| `CamelSuppliedRouteLauncher` | SCR component in Karaf that creates the `supplied-route-launcher` context and adds the routes of every `CamelRouteSupplier` service. |
| `@CamelKarafTestHint` | `externalResourceProvider`, `isBlueprintTest`, `additionalRequiredFeatures`, `camelRouteSuppliers`, `ignoreRouteSuppliers`, `camelContextName`, `retryOnFailure`, `timeout` (seconds, default 300). |
| `PaxExamWithExternalResource` | JUnit runner that starts the resources before Karaf, passes their `properties()` as Karaf system properties, and stops them in reverse order afterwards. |
| `GenericContainerResource<T>` | Wraps a Testcontainers container. The `onStarted` callback publishes properties. `addDependency()` adds a resource that starts after the container. |
| `ExternalResourceWithPrerequisite`, `AvailablePortProvider`, `TemporaryFile` | Building blocks for non-container resources. |
