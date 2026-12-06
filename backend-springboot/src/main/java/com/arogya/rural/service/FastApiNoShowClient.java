package com.arogya.rural.service;

import com.arogya.rural.exception.AiServiceUnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FastApiNoShowClient {

    static final String UNAVAILABLE = "No-show risk scoring is temporarily unavailable. Please try again later.";

    private final RestClient aiRestClient;

    public ScoreResponse score(List<Row> history, List<UpcomingRow> upcoming) {
        try {
            ScoreResponse response = aiRestClient.post().uri("/ml/no-show/score")
                    .body(new ScoreRequest(history, upcoming)).retrieve().body(ScoreResponse.class);
            if (response == null || response.scores() == null) {
                throw new AiServiceUnavailableException(UNAVAILABLE);
            }
            return response;
        } catch (AiServiceUnavailableException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new AiServiceUnavailableException(UNAVAILABLE, exception);
        }
    }

    /** A past appointment: features plus the proxy label. No identities. */
    public record Row(double leadDays, int weekday, double priorNoShowRate, double priorCancelRate,
                      boolean firstVisit, Long specializationId, boolean noShow) {
    }

    /** An upcoming appointment: features plus the appointment id, which the AI service only echoes back. */
    public record UpcomingRow(long id, double leadDays, int weekday, double priorNoShowRate, double priorCancelRate,
                              boolean firstVisit, Long specializationId) {
    }

    public record Score(long id, double risk, String level) {
    }

    public record ScoreResponse(String method, int trainedOn, List<Score> scores) {
    }

    private record ScoreRequest(List<Row> history, List<UpcomingRow> upcoming) {
    }
}
