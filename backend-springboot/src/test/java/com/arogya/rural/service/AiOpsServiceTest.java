package com.arogya.rural.service;

import com.arogya.rural.config.AiLimitsProperties;
import com.arogya.rural.config.AiServiceConfig;
import com.arogya.rural.config.AiServiceProperties;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class AiOpsServiceTest {

    private static final String SECRET = "configured-shared-secret-value";

    private HttpServer server;
    private final AtomicInteger healthCalls = new AtomicInteger();
    private final AtomicReference<String> statusQuery = new AtomicReference<>();
    private final AtomicReference<String> requestId = new AtomicReference<>();
    private int statusCode = 200;

    private String startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/health", exchange -> {
            healthCalls.incrementAndGet();
            respond(exchange, 200, "{\"status\":\"ok\"}");
        });
        server.createContext("/status", exchange -> {
            statusQuery.set(exchange.getRequestURI().getQuery());
            requestId.set(exchange.getRequestHeaders().getFirst(AiCallMonitor.REQUEST_ID_HEADER));
            respond(exchange, statusCode, "{\"geminiModel\":\"gemini-2.5-flash\",\"geminiKeyConfigured\":true}");
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int code, String json) throws java.io.IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(code, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    private record Setup(AiOpsService ops, AiCallMonitor monitor, AiLimitsProperties limits, MutableClock clock,
                         ExecutorService executor) {
    }

    private Setup setup(String baseUrl) {
        AiServiceProperties properties = new AiServiceProperties();
        properties.setBaseUrl(baseUrl);
        properties.setSharedSecret(SECRET);
        properties.setReadTimeout(Duration.ofSeconds(5));
        AiCallMonitor monitor = new AiCallMonitor();
        AiLimitsProperties limits = new AiLimitsProperties();
        MutableClock clock = new MutableClock();
        ExecutorService executor = Executors.newSingleThreadExecutor();
        AiOpsService ops = new AiOpsService(new AiServiceConfig().aiRestClient(properties, monitor), properties, limits,
                monitor, clock, executor);
        return new Setup(ops, monitor, limits, clock, executor);
    }

    @Test
    void statusCombinesBothSidesWithoutTheSecret() throws Exception {
        Setup setup = setup(startServer());

        Map<String, Object> status = setup.ops().status(true);

        assertThat(statusQuery.get()).isEqualTo("probe=true");
        assertThat(requestId.get()).matches("[0-9a-f]{8}"); // correlates the backend log line with the AI service
        @SuppressWarnings("unchecked")
        Map<String, Object> backend = (Map<String, Object>) status.get("backend");
        assertThat(backend).containsEntry("sharedSecretConfigured", true).containsEntry("readTimeoutMs", 5000L);
        @SuppressWarnings("unchecked")
        Map<String, Object> ai = (Map<String, Object>) status.get("aiService");
        assertThat(ai).containsEntry("reachable", true).containsEntry("geminiModel", "gemini-2.5-flash");
        assertThat(status.toString()).doesNotContain(SECRET);
        // The status call itself was logged and recorded by the monitor.
        assertThat(setup.monitor().lastCalls()).containsKey("/status");
        assertThat(setup.monitor().lastCalls().get("/status")).containsEntry("outcome", "ok").containsEntry("status", 200);
    }

    @Test
    void statusExplainsASecretMismatchAndAnUnreachableService() throws Exception {
        statusCode = 401;
        Setup mismatch = setup(startServer());
        @SuppressWarnings("unchecked")
        Map<String, Object> ai = (Map<String, Object>) mismatch.ops().status(false).get("aiService");
        assertThat(ai).containsEntry("reachable", true).containsEntry("error", "shared_secret_mismatch");
        assertThat(mismatch.monitor().lastCalls().get("/status")).containsEntry("outcome", "unauthorized");

        Setup down = setup("http://127.0.0.1:9"); // nothing listens on the discard port
        @SuppressWarnings("unchecked")
        Map<String, Object> unreachable = (Map<String, Object>) down.ops().status(false).get("aiService");
        assertThat(unreachable).containsEntry("reachable", false).containsEntry("error", "unreachable");
        assertThat(down.monitor().lastCalls().get("/status")).containsEntry("outcome", "unreachable");
    }

    @Test
    void warmupPingsInTheBackgroundAtMostOncePerInterval() throws Exception {
        Setup setup = setup(startServer());

        assertThat(setup.ops().warmup()).isEqualTo("started");
        assertThat(setup.ops().warmup()).isEqualTo("recent");
        setup.clock().advance(Duration.ofSeconds(setup.limits().getWarmup().getMinIntervalSeconds()));
        assertThat(setup.ops().warmup()).isEqualTo("started");

        setup.executor().shutdown();
        assertThat(setup.executor().awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        assertThat(healthCalls.get()).isEqualTo(2);
    }

    @Test
    void warmupCanBeDisabled() throws Exception {
        Setup setup = setup(startServer());
        setup.limits().getWarmup().setEnabled(false);
        assertThat(setup.ops().warmup()).isEqualTo("disabled");
        setup.executor().shutdown();
        setup.executor().awaitTermination(5, TimeUnit.SECONDS);
        assertThat(healthCalls.get()).isZero();
    }

    @Test
    void outcomesAreCategorised() {
        assertThat(AiCallMonitor.outcomeFor(200)).isEqualTo("ok");
        assertThat(AiCallMonitor.outcomeFor(413)).isEqualTo("too_large");
        assertThat(AiCallMonitor.outcomeFor(503)).isEqualTo("server_error");
        assertThat(AiCallMonitor.outcomeFor(422)).isEqualTo("client_error");
        assertThat(AiCallMonitor.outcomeFor(new java.net.SocketTimeoutException())).isEqualTo("timeout");
    }

    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-12-08T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
