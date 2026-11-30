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

import java.util.Collection;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.common.CompletableResultCode;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
import org.apache.camel.CamelContext;
import org.apache.camel.builder.RouteBuilder;
import org.apache.camel.model.RouteDefinition;
import org.apache.camel.opentelemetry2.OpenTelemetryTracer;
import org.apache.karaf.camel.itests.AbstractCamelSingleFeatureResultMockBasedRouteSupplier;
import org.apache.karaf.camel.itests.CamelRouteSupplier;
import org.osgi.service.component.annotations.Component;

@Component(name = "karaf-camel-opentelemetry2-test", immediate = true, service = CamelRouteSupplier.class)
public class CamelOpentelemetry2RouteSupplier extends AbstractCamelSingleFeatureResultMockBasedRouteSupplier {

    public static final String CUSTOM_SPAN_NAME = "karaf-custom-span";
    public static final String CUSTOM_ATTRIBUTE = "karaf.test.attribute";
    public static final String CUSTOM_ATTRIBUTE_VALUE = "karaf-value";
    public static final String TRACER_STARTED = "tracer-started";
    public static final String TRACER_MISSING = "tracer-missing";

    /** Spans finished so far, filled by the in-memory exporter below. */
    private static final List<SpanData> EXPORTED_SPANS = new CopyOnWriteArrayList<>();

    private static final SpanExporter IN_MEMORY_EXPORTER = new SpanExporter() {
        @Override
        public CompletableResultCode export(Collection<SpanData> spans) {
            EXPORTED_SPANS.addAll(spans);
            return CompletableResultCode.ofSuccess();
        }

        @Override
        public CompletableResultCode flush() {
            return CompletableResultCode.ofSuccess();
        }

        @Override
        public CompletableResultCode shutdown() {
            return CompletableResultCode.ofSuccess();
        }
    };

    private OpenTelemetrySdk sdk;
    private Tracer otelTracer;
    private OpenTelemetryTracer tracer;

    /**
     * Names of the spans exported so far. Only JDK types are exposed so the test probe bundle
     * does not need to import any OpenTelemetry package.
     */
    public static List<String> exportedSpanNames() {
        return EXPORTED_SPANS.stream().map(SpanData::getName).toList();
    }

    /** Value of the custom attribute on the exported custom span, or null if it was not exported. */
    public static String exportedCustomAttribute() {
        return EXPORTED_SPANS.stream()
                .filter(s -> CUSTOM_SPAN_NAME.equals(s.getName()))
                .map(s -> s.getAttributes().get(AttributeKey.stringKey(CUSTOM_ATTRIBUTE)))
                .findFirst()
                .orElse(null);
    }

    @Override
    public void configure(CamelContext camelContext) {
        EXPORTED_SPANS.clear();
        SdkTracerProvider provider = SdkTracerProvider.builder()
                .addSpanProcessor(SimpleSpanProcessor.create(IN_MEMORY_EXPORTER))
                .build();
        ContextPropagators propagators = ContextPropagators.create(W3CTraceContextPropagator.getInstance());
        sdk = OpenTelemetrySdk.builder()
                .setTracerProvider(provider)
                .setPropagators(propagators)
                .build();
        otelTracer = sdk.getTracer("camel");

        // OpenTelemetryTracer looks these up by type in the registry (instead of GlobalOpenTelemetry)
        camelContext.getRegistry().bind("otelTracer", otelTracer);
        camelContext.getRegistry().bind("otelPropagators", propagators);

        tracer = new OpenTelemetryTracer();
        tracer.init(camelContext);
    }

    @Override
    public void cleanUp(CamelContext camelContext) {
        if (tracer != null) {
            try {
                camelContext.removeService(tracer);
            } catch (Exception e) {
                // ignore cleanup failure
            }
            tracer = null;
        }
        if (sdk != null) {
            sdk.close();
            sdk = null;
        }
        otelTracer = null;
    }

    @Override
    protected boolean consumerEnabled() {
        return false;
    }

    @Override
    protected void configureProducer(RouteBuilder builder, RouteDefinition producerRoute) {
        producerRoute.process(exchange -> {
            Span span = otelTracer.spanBuilder(CUSTOM_SPAN_NAME)
                    .setAttribute(AttributeKey.stringKey(CUSTOM_ATTRIBUTE), CUSTOM_ATTRIBUTE_VALUE)
                    .startSpan();
            span.end();
            exchange.getMessage().setBody(
                    exchange.getContext().hasService(OpenTelemetryTracer.class) != null
                            ? TRACER_STARTED : TRACER_MISSING);
        }).toF("mock:%s", getResultMockName());
    }
}
