package com.fooddelivery.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Shared display formatting for money and dates.
 */
public final class FormatUtil {
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter SHORT_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private FormatUtil() {
    }

    public static String formatCurrency(double amount) {
        DecimalFormat format = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.US));
        return format.format(amount) + " VND";
    }

    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : DATE_TIME_FORMAT.format(dateTime);
    }

    public static String formatShortDateTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : SHORT_DATE_TIME_FORMAT.format(dateTime);
    }

    /** Turns an enum status such as {@code OrderStatus.DELIVERING} into {@code Delivering}. */
    public static String formatStatus(Enum<?> status) {
        return status == null ? "" : formatStatus(status.name());
    }

    /** Turns an order status constant such as {@code DELIVERING} into {@code Delivering}. */
    public static String formatStatus(String status) {
        if (status == null || status.isEmpty()) {
            return "";
        }
        String lower = status.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
