package com.arogya.rural.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One log line per backend -> AI service call, and the last outcome per AI endpoint for the admin status page.
 * Metadata only (path, status, latency, outcome): never request or response bodies, which hold health data.
 */
@Slf4j
@Component
public class AiCallMonitor implements ClientHttpRequestInterceptor {

    private final Map<String, Map<String, Object>> lastCalls = new ConcurrentHashMap<>();

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        String path = request.getURI().getPath();
        long started = System.nanoTime();
        try {
            ClientHttpResponse response = execution.execute(request, body);
            int status = response.getStatusCode().value();
            record(path, status, started, outcomeFor(status));
            return response;
        } catch (IOException exception) {
            record(path, null, started, outcomeFor(exception));
            throw exception;
        }
    }

    static String outcomeFor(int status) {
        if (status < 300) {
            return "ok";
        }
        if (status == 401 || status == 403) {
            return "unauthorized";
        }
        if (status == 413) {
            return "too_large";
        }
        if (status == 429) {
            return "rate_limited";
        }
        return status >= 500 ? "server_error" : "client_error";
    }

    static String outcomeFor(IOException exception) {
        if (exception instanceof SocketTimeoutException) {
            return "timeout";
        }
        if (exception instanceof ConnectException) {
            return "unreachable";
        }
        return "io_error";
    }

    private void record(String path, Integer status, long started, String outcome) {
        long latencyMs = (System.nanoTime() - started) / 1_000_000;
        log.info("ai_call path={} status={} latency_ms={} outcome={}", path, status == null ? "-" : status, latencyMs, outcome);
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("outcome", outcome);
        entry.put("status", status);
        entry.put("latencyMs", latencyMs);
        entry.put("at", Instant.now().toString());
        lastCalls.put(path, entry);
    }

    /** Last call per AI endpoint path, sorted by path. */
    public Map<String, Map<String, Object>> lastCalls() {
        return new TreeMap<>(lastCalls);
    }
}
