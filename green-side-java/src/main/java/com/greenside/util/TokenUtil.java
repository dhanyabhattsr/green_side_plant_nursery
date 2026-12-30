package com.greenside.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;

/**
 * Pure-Java HMAC-SHA256 (HS256) JWT token utility.
 * Preserves the Authorization: Bearer &lt;token&gt; contract with the existing
 * frontend without introducing external security frameworks.
 */
public final class TokenUtil {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private TokenUtil() {
        // Utility class
    }

    /**
     * Generates a signed HS256 token containing the user's numeric ID, email,
     * issued-at timestamp (iat), and expiration timestamp (exp).
     */
    public static String generateToken(int userId, String email) {
        long nowSeconds = Instant.now().getEpochSecond();
        long expiryHours = parseExpiryHours();
        long expSeconds = nowSeconds + (expiryHours * 3600L);

        JsonObject payload = new JsonObject();
        payload.addProperty("sub", userId);
        payload.addProperty("email", email);
        payload.addProperty("iat", nowSeconds);
        payload.addProperty("exp", expSeconds);

        String encodedHeader = URL_ENCODER.encodeToString(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
        String encodedPayload = URL_ENCODER.encodeToString(payload.toString().getBytes(StandardCharsets.UTF_8));
        String signingInput = encodedHeader + "." + encodedPayload;
        String signature = sign(signingInput);

        return signingInput + "." + signature;
    }

    /**
     * Verifies token signature and expiration.
     *
     * @return authenticated user ID, or {@code null} if invalid or expired
     */
    public static Integer verifyAndGetUserId(String token) {
        if (ValidationUtil.isBlank(token)) {
            return null;
        }

        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return null;
        }

        String signingInput = parts[0] + "." + parts[1];
        String expectedSignature = sign(signingInput);

        boolean signatureValid = MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8));

        if (!signatureValid) {
            return null;
        }

        try {
            byte[] payloadBytes = URL_DECODER.decode(parts[1]);
            String payloadJson = new String(payloadBytes, StandardCharsets.UTF_8);
            JsonObject payload = JsonParser.parseString(payloadJson).getAsJsonObject();

            if (!payload.has("sub") || !payload.has("exp")) {
                return null;
            }

            long expSeconds = payload.get("exp").getAsLong();
            if (Instant.now().getEpochSecond() >= expSeconds) {
                return null;
            }

            return payload.get("sub").getAsInt();
        } catch (IllegalArgumentException | JsonSyntaxException | IllegalStateException e) {
            return null;
        }
    }

    private static String sign(String data) {
        String secret = getSecret();
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec keySpec = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
            mac.init(keySpec);
            byte[] rawHmac = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return URL_ENCODER.encodeToString(rawHmac);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("Failed to sign token: " + e.getMessage(), e);
        }
    }

    private static String getSecret() {
        String secret = DBConnection.getConfigValue("APP_TOKEN_SECRET", "app.token.secret");
        if (ValidationUtil.isBlank(secret) || secret.length() < 16) {
            throw new IllegalStateException(
                    "app.token.secret must be configured (minimum 16 characters) in db.properties or APP_TOKEN_SECRET.");
        }
        return secret;
    }

    private static long parseExpiryHours() {
        String raw = DBConnection.getProperty("app.token.expiry.hours", "24");
        try {
            long hours = Long.parseLong(raw);
            return hours > 0 ? hours : 24L;
        } catch (NumberFormatException e) {
            return 24L;
        }
    }
}
