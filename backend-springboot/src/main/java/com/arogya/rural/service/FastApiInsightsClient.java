package com.arogya.rural.service;

import com.arogya.rural.dto.response.AiExplainResponse;
import com.arogya.rural.dto.response.PreVisitSummaryResponse;
import com.arogya.rural.exception.AiServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FastApiInsightsClient {

    static final String EXPLAIN_UNAVAILABLE = "AI explanation is temporarily unavailable. Please try again later.";
    static final String SUMMARY_UNAVAILABLE = "AI visit summary is temporarily unavailable. Please try again later.";

    private final RestClient aiRestClient;

    public AiExplainResponse explain(ExplainPayload payload) {
        return post("/insights/explain", payload, AiExplainResponse.class, EXPLAIN_UNAVAILABLE);
    }

    public PreVisitSummaryResponse summarize(List<FastApiMedicalRecordRagClient.RagDocument> documents) {
        return post("/insights/summary", new SummaryPayload(documents), PreVisitSummaryResponse.class, SUMMARY_UNAVAILABLE);
    }

    private <T> T post(String uri, Object body, Class<T> type, String unavailable) {
        try {
            T response = aiRestClient.post().uri(uri).body(body).retrieve().body(type);
            if (response == null) {
                throw new AiServiceUnavailableException(unavailable);
            }
            return response;
        } catch (AiServiceUnavailableException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new AiServiceUnavailableException(unavailable, exception);
        }
    }

    /** Only clinical text and the response language: no names, ids or contact details. */
    public record ExplainPayload(String kind, String diagnosis, String treatment, String medicines,
                                 String dosageInstructions, String language) {
    }

    private record SummaryPayload(List<FastApiMedicalRecordRagClient.RagDocument> documents) {
    }
}
