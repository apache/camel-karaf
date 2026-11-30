---
name: camel-karaf-feature-itest
description: Create a Pax Exam integration test under tests/features for a Camel Karaf feature (camel-<component>) that has none yet, following the shared camel-integration-test framework. Use when asked to add, write or scaffold an integration test / itest for a Camel component, dataformat or language feature, to find which features lack tests, or to check that a feature installs and works in Karaf.
---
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

# Add a feature integration test (tests/features)

Each module under `tests/features/camel-<feature>` installs one Karaf feature
in a real Karaf, deploys a small test bundle with a route, and checks a mock
endpoint. All modules are built on the classes in
`tests/camel-integration-test` (package `org.apache.karaf.camel.itests`).
Most of the wiring comes from **naming conventions**, so a new test is often
only two short classes and a 20-line pom.

Copy-ready templates for every file are in [reference.md](reference.md).
Read it before you write anything.

## 0. Pick the feature

```bash
.claude/skills/camel-karaf-feature-itest/list-untested-features.sh
```

This prints the `camel-*` features in `features/src/main/feature/camel-features.xml`
that no test covers yet. A feature that only appears in
`additionalRequiredFeatures` of another test (for example `camel-sql`,
`camel-mongodb`) counts as tested, but you may still give it its own module.

Before you start:
- Check the feature exists: `grep -n "<feature name='camel-<feature>'" features/src/main/feature/camel-features.xml`.
- Read the upstream Camel component doc and tests
  (`components/camel-<x>/src/test` in apache/camel) to pick the simplest
  meaningful round-trip.
- If you work from a GitHub issue, follow the issue-ownership rules in `AGENTS.md`.

## 1. Choose the pattern

Pick the **first** row that fits. Most tests (about 65 of 75) are rows 1–3.

| # | Component kind | Supplier hooks | External resource |
|---|----------------|----------------|-------------------|
| 1 | Dataformat / language / transformer (base64, csv, jackson, jq) | `consumerEnabled() = false`; producer route transforms then `.toF("mock:%s", getResultMockName())` | none, `@RunWith(PaxExam.class)` |
| 2 | Talks to a server (kafka, couchdb, aws2-*, http, mail) | producer sends, `consumerRoute()` reads back; or producer only, ending in the mock | Testcontainers `GenericContainerResource`, `@RunWith(PaxExamWithExternalResource.class)` |
| 3 | Consumer only / scheduler (timer, cron, quartz) | `producerEnabled() = false`; `consumerRoute()` | none |
| 4 | Needs an in-JVM server or a free port (ftp, mina, netty) | as 2 | custom `ExternalResource`, `AvailablePortProvider` |
| 5 | Mainly used from Blueprint, or needs beans you can only wire in XML | **no supplier**; `OSGI-INF/blueprint/route.xml` | `isBlueprintTest = true` |
| 6 | Several scenarios for the same feature | several suppliers + ITests filtered with `camelRouteSuppliers`, or one `AbstractCamelRouteWithBundleITest` with nested route tests | see reference.md §7 |

Rows 1–3 and 5 are about 20 lines of Java each. If yours grows much bigger,
check that you are not testing Camel itself. The goal is: **does the feature
install, resolve and work in OSGi**. Camel's own test suite covers how the
component behaves.

## 2. The naming chain (get this right first)

`CamelSingleFeatureRoute` and `AbstractCamelSingleFeatureRouteSupplier` derive
everything from class names with `toKebabCase` (`([a-z0-9])([A-Z])` → `$1-$2`,
lower-cased). For feature `camel-foo-bar`:

| Item | Value |
|------|-------|
| Module dir | `tests/features/camel-foo-bar` |
| `artifactId` (= Bundle-SymbolicName = test bundle name) | `camel-foo-bar-test` |
| ITest class (`src/test/java/org/apache/karaf/camel/itest`) | `CamelFooBarITest` |
| Feature installed (`getCamelFeatureName()`) | `camel-foo-bar` |
| Supplier class (`src/main/java/org/apache/karaf/camel/test`) | `CamelFooBarRouteSupplier` |
| `@Component(name = …)` | `karaf-camel-foo-bar-test` |
| Producer entry endpoint | `direct:camel-foo-bar-test` |
| Result mock | `mock:camel-foo-bar-test` |
| Producer route id | `producer-camel-foo-bar-test` |

Rules:
- Write acronyms in camel case: `CamelHttpITest`, not `CamelHTTPITest`.
  Digits stay attached to what comes before them: `CamelAws2S3ITest` →
  `camel-aws2-s3`, `CamelPahoMqtt5ITest` → `camel-paho-mqtt5`.
- If the class name cannot produce the feature name, or the module has several
  ITests, override `getCamelFeatureName()` / `getTestComponentName()` in the
  ITest **and** `getTestComponentName()` in the supplier so they still match
  (see `camel-kafka/CamelKafkaCompressionITest`). A wrong name usually shows up
  as an `IllegalArgumentException("Feature … is not available")` or a mock
  that never receives anything.
- Extra features (a client library, a second component) go in
  `@CamelKarafTestHint(additionalRequiredFeatures = "camel-xyz")`. Do not
  override `getRequiredFeatures()` (it is `final`).

## 3. Write the files

1. `tests/features/camel-<feature>/pom.xml`. Use the template. Keep the
   `../../../src/main/resources` resource (it puts LICENSE and NOTICE in the
   bundle). Add `org.apache.camel:camel-<x>` with scope `provided` only if the
   supplier imports its classes. Testcontainers artifacts are `test` scope with
   `${testcontainers-version}` (2.x module names: `testcontainers-kafka`,
   `testcontainers-localstack`, …). Look for an existing `*-version` property in
   the root `pom.xml` before adding a new one.
2. Add `<module>camel-<feature></module>` to `tests/features/pom.xml`,
   **in alphabetical order**.
3. Supplier in `src/main/java/org/apache/karaf/camel/test/`. This class goes
   into the bundle and runs **inside Karaf**.
4. ITest in `src/test/java/org/apache/karaf/camel/itest/`. External resources
   (containers, servers) run **outside Karaf**, in the JUnit JVM. Put them in a
   `public static final class ExternalResourceProviders` nested in the ITest,
   or in a separate class next to it. Never put them on the ITest class itself.
   Each `public static` no-arg method that returns an `ExternalResource` is
   started before Karaf boots.
5. Test resources (sample files, mapping files) go in `src/test/resources`.
   Read them in Karaf through `getBaseDir() + "/test-classes/..."`, or with
   `assertResultFileIsSameAs` for file-based results.

### How values reach Karaf

`resource.setProperty("foo.port", …)` on a resource becomes a **JVM system
property of the Karaf instance**. Read it in the supplier with
`System.getProperty("foo.port")`, or in Blueprint with
`<ext:property-placeholder placeholder-prefix="$[" placeholder-suffix="]"/>`
and `$[foo.port]`. Name properties `<component>.<what>` (`kafka.server`,
`couchdb.port`).

### Writing the test body

- `configureMock(MockEndpoint mock)` sets expectations **before** the producer
  route is triggered. Prefer `expectedBodiesReceived(...)`. Use
  `expectedMessageCount(n)` plus checks on `getMockEndpoint().getExchanges()`
  when the body is not a simple value.
- The default body sent to `direct:camel-<feature>-test` is the ITest simple
  class name. Override `getBodyToSend()` for a real payload. Share constants
  through `public static final` fields on the supplier (the test bundle is on
  the ITest classpath).
- One `@Test public void testResultMock()` that calls
  `assertMockEndpointsSatisfied()` is the norm. Add more only for distinct
  scenarios.
- Never use `Thread.sleep`. Use Awaitility with `atMost`, or
  `mock.setResultWaitTime(...)` for slow back-ends.
- Pin container images to an exact tag (`confluentinc/cp-kafka:7.6.1`), never
  `latest`. Use the matching Testcontainers module when there is one,
  otherwise `GenericContainer` with `withExposedPorts` and a `Wait` strategy.
- Inside Karaf, `localhost` may fail to resolve for some SDKs (AWS). Use
  `127.0.0.1` in that case, as the aws2 tests do.

## 4. Build and run

Run this from the repo root. The test resolves the features descriptor and
`camel-integration-test` from the local Maven repo, so install them first
(once per change to features or the framework):

```bash
mvn clean install -DskipTests                                   # once, or after editing camel-features.xml
mvn clean install -f tests/features/camel-<feature>/pom.xml     # build and run the new test
```

Useful flags:
- `-Ddump.logs.on.failure=true` prints karaf.log when the test fails.
- `-Dcamel.karaf.itest.debug=5005` makes Karaf wait for a debugger on that port.
- `-Dkeep.docker.images.on.exit=true` keeps pulled images between runs.

The Karaf log is also in
`tests/features/camel-<feature>/target/exam/<uuid>/data/log/karaf.log`.
Container tests need a running Docker daemon. Do not run Pax Exam modules in
parallel (`-T`).

## 5. When it fails: read the cause before you change the test

Finding these failures is the reason the tests exist. Typical causes:

| Symptom in karaf.log / output | Usual fix |
|-------------------------------|-----------|
| `Unable to resolve … missing requirement … osgi.wiring.package=…` while installing the feature | The **feature** is missing a bundle, or needs a `wrap:` instruction. Fix `features/src/main/feature/camel-features.xml`, rebuild `features`, rerun. Past examples: #713 tika, #665 elasticsearch, #648 kafka compression. |
| Test bundle `camel-<feature>-test` not `Active`, with an `Import-Package` error | Supplier imports a package nobody exports. Add the right `provided` dependency, or set `camel.karaf.test.additional.imports` in the module pom (see camel-cxf, camel-cometd). |
| `ClassNotFoundException` at runtime for a class loaded by reflection | Usually a feature or wrapper problem: an `Import-Package`/`DynamicImport-Package` is missing in `components/camel-<x>` or the feature. Check whether the fix belongs in camel-karaf or upstream (see `AGENTS.md`, Issue Investigation). |
| `Feature camel-… is not available` | Naming chain mismatch (§2), or the features artifact in `~/.m2` is stale. |
| `No CamelContext could be found` | Supplier `@Component` not activated (check the bundle state), or a Blueprint XML error. |
| Mock not satisfied, no error in the log | Wrong endpoint name (`direct:`/`mock:` must be `camel-<feature>-test`), or a property not passed from the external resource. |

If a feature fix is needed, it belongs in the same PR. Say so in the PR
description and commit it as `fix(#NNN): …`.

## 6. Before you finish

- [ ] `mvn clean install -f tests/features/camel-<feature>/pom.xml` passes locally.
      Report the real output; if Docker was not available, say so.
- [ ] Module is listed alphabetically in `tests/features/pom.xml`.
- [ ] ASF license header on every new file (copy it from a neighbouring file).
- [ ] No unused imports, no raw `GenericContainerResource` types when the
      container type is known, no `Thread.sleep`.
- [ ] Image tags are pinned. Credentials are test-only constants.
- [ ] `list-untested-features.sh` no longer lists the feature.
- [ ] Commit: `feat(#NNN): add camel-<feature> integration test` (or `test:`
      without an issue). Follow the PR and reviewer rules in `AGENTS.md`.
