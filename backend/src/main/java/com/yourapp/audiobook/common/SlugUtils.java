package com.yourapp.audiobook.common;

import java.util.Locale;

public final class SlugUtils {

    private SlugUtils() {
    }

    public static String safeExtension(String filename, String fallback) {
        if (filename == null || filename.isBlank()) {
            return fallback;
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return fallback;
        }
        String ext = filename.substring(dot + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return ext.isEmpty() || ext.length() > 10 ? fallback : ext;
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
