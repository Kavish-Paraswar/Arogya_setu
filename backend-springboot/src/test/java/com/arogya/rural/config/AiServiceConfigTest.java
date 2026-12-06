package com.arogya.rural.config;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class AiServiceConfigTest {

    private HttpServer server;
    private final AtomicReference<String> receivedKey = new AtomicReference<>();

    private String startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/health", exchange -> {
            receivedKey.set(exchange.getRequestHeaders().getFirst(AiServiceConfig.SERVICE_KEY_HEADER));
            byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop(0);
    }

    @Test
    void sendsServiceKeyWhenConfigured() throws Exception {
        AiServiceProperties properties = new AiServiceProperties();
        properties.setBaseUrl(startServer());
        properties.setSharedSecret("configured-shared-secret");

        new AiServiceConfig().aiRestClient(properties).get().uri("/health").retrieve().toBodilessEntity();

        assertThat(receivedKey.get()).isEqualTo("configured-shared-secret");
    }

    @Test
    void omitsServiceKeyWhenBlank() throws Exception {
        AiServiceProperties properties = new AiServiceProperties();
        properties.setBaseUrl(startServer());

        new AiServiceConfig().aiRestClient(properties).get().uri("/health").retrieve().toBodilessEntity();

        assertThat(receivedKey.get()).isNull();
    }
}
