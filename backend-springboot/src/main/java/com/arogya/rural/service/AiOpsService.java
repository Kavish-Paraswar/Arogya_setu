package com.arogya.rural.service;

import com.arogya.rural.config.AiLimitsProperties;
import com.arogya.rural.config.AiServiceProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Operator view of the AI integration (admin status page) and the wake-up ping sent when a user opens an AI screen.
 * Never returns the shared secret or provider error text.
 */
@Slf4j
@Service
public class AiOpsService implements DisposableBean {

    private final RestClient aiRestClient;
    private final AiServiceProperties service;
    private final AiLimitsProperties limits;
    private final AiCallMonitor monitor;
    private final Clock clock;
    private final ExecutorService warmupExecutor;
    private final AtomicLong lastWarmupMillis = new AtomicLong(Long.MIN_VALUE / 2);

    @org.springframework.beans.factory.annotation.Autowired
    public AiOpsService(RestClient aiRestClient, AiServiceProperties service, AiLimitsProperties limits,
                        AiCallMonitor monitor) {
        this(aiRestClient, service, limits, monitor, Clock.systemUTC(), Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "ai-warmup");
            thread.setDaemon(true);
            return thread;
        }));
    }

    AiOpsService(RestClient aiRestClient, AiServiceProperties service, AiLimitsProperties limits, AiCallMonitor monitor,
                 Clock clock, ExecutorService warmupExecutor) {
        this.aiRestClient = aiRestClient;
        this.service = service;
        this.limits = limits;
        this.monitor = monitor;
        this.clock = clock;
        this.warmupExecutor = warmupExecutor;
    }

    /** Backend-side AI settings plus the AI service's own /status (with a live Gemini probe when asked). */
    public Map<String, Object> status(boolean probe) {
        Map<String, Object> backend = new LinkedHashMap<>();
        backend.put("baseUrl", service.getBaseUrl());
        backend.put("connectTimeoutMs", service.getConnectTimeout().toMillis());
        backend.put("readTimeoutMs", service.getReadTimeout().toMillis());
        backend.put("sharedSecretConfigured", service.getSharedSecret() != null && !service.getSharedSecret().isBlank());
        backend.put("ragMaxDocuments", limits.getRag().getMaxDocuments());
        backend.put("ragMaxDocumentChars", limits.getRag().getMaxDocumentChars());
        backend.put("voiceMaxAudioBytes", limits.getVoice().getMaxAudioBytes());
        backend.put("ocrMaxImageBytes", limits.getOcr().getMaxImageBytes());
        backend.put("warmupEnabled", limits.getWarmup().isEnabled());
        backend.put("warmupMinIntervalSeconds", limits.getWarmup().getMinIntervalSeconds());
        backend.put("lastCalls", monitor.lastCalls());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("backend", backend);
        result.put("aiService", aiServiceStatus(probe));
        return result;
    }

    private Map<String, Object> aiServiceStatus(boolean probe) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = aiRestClient.get().uri(probe ? "/status?probe=true" : "/status")
                    .retrieve().body(Map.class);
            result.put("reachable", true);
            if (body != null) {
                result.putAll(body);
            }
        } catch (RestClientResponseException exception) {
            result.put("reachable", true);
            int code = exception.getStatusCode().value();
            result.put("error", code == 401 || code == 403 ? "shared_secret_mismatch"
                    : code == 404 ? "status_endpoint_missing (older AI service build)" : "http_" + code);
        } catch (ResourceAccessException exception) {
            result.put("reachable", false);
            result.put("error", exception.getCause() instanceof SocketTimeoutException ? "timeout" : "unreachable");
        } catch (RestClientException exception) {
            result.put("reachable", false);
            result.put("error", "unexpected_response");
        }
        return result;
    }

    /**
     * Wake a sleeping AI service without making the caller wait. At most one ping per configured interval
     * across all users; returns what happened ("started", "recent" or "disabled").
     */
    public String warmup() {
        AiLimitsProperties.Warmup settings = limits.getWarmup();
        if (!settings.isEnabled()) {
            return "disabled";
        }
        long now = clock.millis();
        long minInterval = settings.getMinIntervalSeconds() * 1000L;
        long previous = lastWarmupMillis.get();
        if (now - previous < minInterval || !lastWarmupMillis.compareAndSet(previous, now)) {
            return "recent";
        }
        warmupExecutor.execute(() -> {
            try {
                aiRestClient.get().uri("/health").retrieve().toBodilessEntity();
            } catch (RestClientException exception) {
                log.info("AI service warm-up ping failed: {}", exception.getClass().getSimpleName());
            }
        });
        return "started";
    }

    @Override
    public void destroy() {
        warmupExecutor.shutdownNow();
    }
}
