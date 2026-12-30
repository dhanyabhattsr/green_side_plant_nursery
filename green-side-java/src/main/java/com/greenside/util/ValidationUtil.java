package com.greenside.util;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * Input validation and sanitization helpers shared across Servlets and DAOs.
 */
public final class ValidationUtil {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");

    private static final Set<String> ALLOWED_PAYMENT_METHODS = Set.of(
            "UPI",
            "Credit Card",
            "Cash on Delivery"
    );

    private ValidationUtil() {
        // Utility class
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String trimmed = email.trim().toLowerCase();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static boolean isValidEmail(String email) {
        return !isBlank(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 6 && password.length() <= 128;
    }

    public static boolean isValidPaymentMethod(String method) {
        return !isBlank(method) && ALLOWED_PAYMENT_METHODS.contains(method.trim());
    }

    /**
     * Masks credit card values so raw card numbers are never stored in MySQL.
     */
    public static String sanitizePaymentInfo(String paymentMethod, String rawPaymentInfo) {
        String method = paymentMethod == null ? "" : paymentMethod.trim();
        String info = rawPaymentInfo == null ? "" : rawPaymentInfo.trim();

        if ("Cash on Delivery".equals(method)) {
            return "";
        }

        if ("Credit Card".equals(method)) {
            if (info.startsWith("XXXX-XXXX-") && info.length() >= 14) {
                return info.substring(0, 14);
            }
            String digitsOnly = info.replaceAll("\\D", "");
            if (digitsOnly.length() >= 4) {
                return "XXXX-XXXX-" + digitsOnly.substring(digitsOnly.length() - 4);
            }
            return "XXXX-XXXX-XXXX";
        }

        // UPI or other permitted value
        return info.length() > 100 ? info.substring(0, 100) : info;
    }

    public static boolean exceedsLength(String value, int maxLength) {
        return value != null && value.length() > maxLength;
    }
}
