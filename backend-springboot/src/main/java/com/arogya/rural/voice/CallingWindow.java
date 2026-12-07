package com.arogya.rural.voice;

import java.time.*;

/** Start inclusive, end exclusive. Equal bounds are invalid, not an all-day window. */
public final class CallingWindow {
    private CallingWindow() {}
    public static boolean contains(Instant instant, VoicePreference preference) {
        LocalTime time = instant.atZone(ZoneId.of(preference.getTimezone())).toLocalTime();
        LocalTime start = preference.getWindowStart(), end = preference.getWindowEnd();
        if (start.equals(end)) return false;
        return start.isBefore(end) ? !time.isBefore(start) && time.isBefore(end)
                : !time.isBefore(start) || time.isBefore(end);
    }
    public static Instant next(Instant instant, VoicePreference preference) {
        if (contains(instant, preference)) return instant;
        ZonedDateTime local = instant.atZone(ZoneId.of(preference.getTimezone()));
        ZonedDateTime candidate = local.toLocalDate().atTime(preference.getWindowStart()).atZone(local.getZone());
        if (!candidate.toInstant().isAfter(instant)) candidate = candidate.plusDays(1);
        return candidate.toInstant();
    }
}
