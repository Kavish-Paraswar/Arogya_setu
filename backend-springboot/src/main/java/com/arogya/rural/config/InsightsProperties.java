package com.arogya.rural.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Tunable values for the admin analytics: demand forecast, triage trend alerts, no-show windows and the dashboard
 * trend chart. Defaults are the values used before these became configurable. Invalid values stop startup.
 */
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "insights")
public class InsightsProperties {

    @Valid private Forecast forecast = new Forecast();
    @Valid private Trends trends = new Trends();
    @Valid private NoShow noShow = new NoShow();
    @Valid private Dashboard dashboard = new Dashboard();

    @Getter
    @Setter
    public static class Forecast {
        /** Weeks of past appointments the village forecast learns from. */
        @Min(2) @Max(104) private int historyWeeks = 12;
        /** Holt's level smoothing: higher follows recent weeks more closely. */
        @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("1.0") private double holtAlpha = 0.5;
        /** Holt's trend smoothing. */
        @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("1.0") private double holtBeta = 0.3;
        /** Longest forecast an admin can request. */
        @Min(1) @Max(26) private int maxHorizonWeeks = 8;
        /** Villages listed, busiest first. */
        @Min(1) @Max(1000) private int maxVillages = 50;
    }

    @Getter
    @Setter
    public static class Trends {
        /** Weeks before the latest one that form the baseline for the spike alert. */
        @Min(2) @Max(52) private int baselineWeeks = 8;
        /** Longest window an admin can request. */
        @Min(3) @Max(104) private int maxWeeks = 26;
        /** A group alerts when its latest week is this many standard deviations above the baseline... */
        @DecimalMin("0.5") @DecimalMax("10.0") private double alertZScore = 2.0;
        /** ...and has at least this many cases (avoids alerts on 0 -> 1). */
        @Min(1) @Max(1000) private int alertMinCount = 3;
        /** Village and specialization groups listed, alerts first. */
        @Min(1) @Max(1000) private int maxGroups = 50;

        @AssertTrue(message = "insights.trends.max-weeks must be greater than insights.trends.baseline-weeks")
        public boolean isWindowLargerThanBaseline() {
            return maxWeeks > baselineWeeks;
        }
    }

    @Getter
    @Setter
    public static class NoShow {
        /** Days of past appointments used to learn no-show patterns. */
        @Min(30) @Max(1095) private int historyDays = 365;
        /** Upcoming appointments scored, in days from today. */
        @Min(1) @Max(90) private int lookaheadDays = 14;
    }

    @Getter
    @Setter
    public static class Dashboard {
        /** Weeks shown in the admin dashboard's appointment trend chart, including this week. */
        @Min(1) @Max(104) private int trendWeeks = 12;
    }
}
