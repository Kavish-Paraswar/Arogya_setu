package com.arogya.rural.config;

import com.arogya.rural.exception.ResourceNotFoundException;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Opt-in features. Every flag defaults to false, so a deployment behaves exactly as before until a
 * flag is switched on. A disabled feature's endpoints answer 404 and its UI stays hidden.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "features")
public class FeatureFlags {

    private boolean explainEnabled;
    private boolean previsitSummaryEnabled;
    private boolean noShowEnabled;
    private boolean demandForecastEnabled;
    private boolean triageTrendsEnabled;
    private boolean allergyCheckEnabled;

    public Map<String, Boolean> asMap() {
        Map<String, Boolean> flags = new LinkedHashMap<>();
        flags.put("explain", explainEnabled);
        flags.put("previsitSummary", previsitSummaryEnabled);
        flags.put("noShow", noShowEnabled);
        flags.put("demandForecast", demandForecastEnabled);
        flags.put("triageTrends", triageTrendsEnabled);
        flags.put("allergyCheck", allergyCheckEnabled);
        return flags;
    }

    public static void require(boolean enabled) {
        if (!enabled) {
            throw new ResourceNotFoundException("Not found");
        }
    }
}
