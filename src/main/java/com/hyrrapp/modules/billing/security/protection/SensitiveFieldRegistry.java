package com.hyrrapp.modules.billing.security.protection;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Centralized registry of field names and HTTP headers classified as sensitive.
 */
public final class SensitiveFieldRegistry {

    private static final Set<String> SENSITIVE_FIELDS = ConcurrentHashMap.newKeySet();
    private static final Set<String> SENSITIVE_HEADERS = ConcurrentHashMap.newKeySet();
    private static final Set<String> PARTIALLY_MASKABLE_FIELDS = ConcurrentHashMap.newKeySet();

    static {
        // Authentication & Security Credentials
        registerSensitiveField("password");
        registerSensitiveField("currentpassword");
        registerSensitiveField("newpassword");
        registerSensitiveField("confirmpassword");
        registerSensitiveField("accesstoken");
        registerSensitiveField("refreshtoken");
        registerSensitiveField("idtoken");
        registerSensitiveField("bearertoken");
        registerSensitiveField("authorization");
        registerSensitiveField("cookie");
        registerSensitiveField("setcookie");
        registerSensitiveField("clientsecret");
        registerSensitiveField("secretkey");
        registerSensitiveField("privatekey");
        registerSensitiveField("jwt");
        registerSensitiveField("jwtsecret");
        registerSensitiveField("apikey");
        registerSensitiveField("webhooksecret");
        registerSensitiveField("signature");
        registerSensitiveField("credential");
        registerSensitiveField("credentials");
        registerSensitiveField("masterkey");
        registerSensitiveField("authsecret");
        registerSensitiveField("passphrase");

        // Financial & Payment Data
        registerSensitiveField("cvv");
        registerSensitiveField("cvc");
        registerSensitiveField("cvv2");
        registerSensitiveField("cardnumber");
        registerSensitiveField("pan");
        registerSensitiveField("accountnumber");
        registerSensitiveField("routingnumber");
        registerSensitiveField("bankaccount");
        registerSensitiveField("securitycode");
        registerSensitiveField("cardsecret");
        registerSensitiveField("razorpaykeysecret");
        registerSensitiveField("razorpaywebhooksecret");
        registerSensitiveField("stripekey");
        registerSensitiveField("stripesecret");

        // Headers
        registerSensitiveHeader("authorization");
        registerSensitiveHeader("cookie");
        registerSensitiveHeader("set-cookie");
        registerSensitiveHeader("proxy-authorization");
        registerSensitiveHeader("x-webhook-signature");
        registerSensitiveHeader("x-razorpay-signature");
        registerSensitiveHeader("x-api-key");
        registerSensitiveHeader("x-auth-token");

        // Partially maskable (can retain leading/trailing chars for operator visibility)
        PARTIALLY_MASKABLE_FIELDS.add("cardnumber");
        PARTIALLY_MASKABLE_FIELDS.add("pan");
        PARTIALLY_MASKABLE_FIELDS.add("accountnumber");
        PARTIALLY_MASKABLE_FIELDS.add("razorpaykeyid");
        PARTIALLY_MASKABLE_FIELDS.add("apikey");
    }

    private SensitiveFieldRegistry() {
    }

    public static void registerSensitiveField(String fieldName) {
        if (fieldName != null) {
            SENSITIVE_FIELDS.add(normalize(fieldName));
        }
    }

    public static void registerSensitiveHeader(String headerName) {
        if (headerName != null) {
            SENSITIVE_HEADERS.add(headerName.toLowerCase(Locale.ROOT).trim());
        }
    }

    public static boolean isSensitive(String fieldName) {
        if (fieldName == null || fieldName.isBlank()) {
            return false;
        }
        String normalized = normalize(fieldName);
        if (SENSITIVE_FIELDS.contains(normalized)) {
            return true;
        }
        // Substring / suffix matches
        return normalized.endsWith("password")
                || normalized.endsWith("secret")
                || normalized.endsWith("token")
                || normalized.endsWith("key")
                || normalized.endsWith("cvv")
                || normalized.endsWith("cardnumber")
                || normalized.endsWith("pan")
                || normalized.endsWith("credentials");
    }

    public static boolean isSensitiveHeader(String headerName) {
        if (headerName == null || headerName.isBlank()) {
            return false;
        }
        return SENSITIVE_HEADERS.contains(headerName.toLowerCase(Locale.ROOT).trim());
    }

    public static boolean isPartiallyMaskable(String fieldName) {
        if (fieldName == null) return false;
        return PARTIALLY_MASKABLE_FIELDS.contains(normalize(fieldName));
    }

    public static Set<String> getRegisteredFields() {
        return Collections.unmodifiableSet(SENSITIVE_FIELDS);
    }

    private static String normalize(String input) {
        return input.toLowerCase(Locale.ROOT)
                .replace("_", "")
                .replace("-", "")
                .replace(" ", "")
                .trim();
    }
}
