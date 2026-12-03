package com.simcare.backend.platform.time;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Database local dates/times use Asia/Shanghai; API instants remain ISO-8601 UTC. */
public final class BeijingTime {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private BeijingTime() { }
    public static LocalDateTime now() { return LocalDateTime.now(ZONE); }
    public static LocalDate today() { return LocalDate.now(ZONE); }
    public static String toInstant(LocalDateTime value) {
        return value == null ? null : value.atZone(ZONE).toInstant().toString();
    }
}
