package pos.admin.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

public final class TokenUtils {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private TokenUtils() {}

    public static String generateRawToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return URL_ENCODER.encodeToString(bytes);
    }

    public static String sha256Hex(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Token tidak boleh kosong.");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 tidak tersedia.", ex);
        }
    }

    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) return "";
        String trimmed = email.trim();
        int atIdx = trimmed.indexOf('@');
        if (atIdx <= 0 || atIdx == trimmed.length() - 1) return "***";

        String local = trimmed.substring(0, atIdx);
        String domain = trimmed.substring(atIdx + 1);
        String maskedLocal = maskSegment(local);

        int dotIdx = domain.indexOf('.');
        String maskedDomain;
        if (dotIdx > 0) {
            String domainHead = domain.substring(0, dotIdx);
            String domainTail = domain.substring(dotIdx);
            maskedDomain = domainHead.charAt(0) + "***" + domainTail;
        } else {
            maskedDomain = domain.charAt(0) + "***";
        }
        return maskedLocal + "@" + maskedDomain;
    }

    private static String maskSegment(String segment) {
        if (segment.length() <= 1) return segment + "***";
        if (segment.length() == 2) return segment.charAt(0) + "***";
        return segment.charAt(0) + "***" + segment.charAt(segment.length() - 1);
    }
}
