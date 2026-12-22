package neo.sketchware.marketplace;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

public final class MarketplaceDateFormatter {
    private static final long MINUTE = 60_000L;
    private static final long HOUR = 60L * MINUTE;
    private static final long DAY = 24L * HOUR;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter
            .ofPattern("MMM d, yyyy", Locale.getDefault())
            .withZone(ZoneId.systemDefault());

    private MarketplaceDateFormatter() {
    }

    public static long parseMillis(String value) {
        if (value == null || value.isBlank()) return -1L;
        String timestamp = value.trim();
        try {
            long numeric = Long.parseLong(timestamp);
            return numeric >= -9_999_999_999L && numeric <= 9_999_999_999L
                    ? numeric * 1000L : numeric;
        } catch (NumberFormatException ignored) {
        }
        try {
            return Instant.parse(timestamp).toEpochMilli();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return OffsetDateTime.parse(timestamp).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(timestamp, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    .toInstant(ZoneOffset.UTC).toEpochMilli();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDate.parse(timestamp, DateTimeFormatter.ISO_LOCAL_DATE)
                    .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        } catch (DateTimeParseException ignored) {
            return -1L;
        }
    }

    public static String format(String value) {
        long timestamp = parseMillis(value);
        if (timestamp < 0L) return "";
        long now = System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate updatedDate = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate();
        if (timestamp > now) {
            return updatedDate.equals(today) ? "Today" : DATE_FORMAT.format(Instant.ofEpochMilli(timestamp));
        }
        long difference = now - timestamp;
        if (difference < MINUTE) return "Just now";
        if (updatedDate.equals(today)) {
            if (difference < HOUR) return quantity(difference / MINUTE, "minute");
            return quantity(difference / HOUR, "hour");
        }
        if (updatedDate.equals(today.minusDays(1))) return "Yesterday";
        long days = ChronoUnit.DAYS.between(updatedDate, today);
        if (days < 7L) return quantity(days, "day");
        return DATE_FORMAT.format(Instant.ofEpochMilli(timestamp));
    }

    private static String quantity(long value, String unit) {
        return value + " " + unit + (value == 1L ? "" : "s") + " ago";
    }
}
