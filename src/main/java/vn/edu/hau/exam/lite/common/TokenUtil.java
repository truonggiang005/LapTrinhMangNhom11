package vn.edu.hau.exam.lite.common;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Ký và kiểm tra token đăng nhập (HMAC-SHA256) để 4 server dùng chung phiên qua Load Balancer. */
public final class TokenUtil {
    private static final long TOKEN_TTL_MS = 24L * 60 * 60 * 1000;

    public record Claims(String username, String role) { }

    private TokenUtil() { }

    public static String issue(User user, String secret) {
        long exp = System.currentTimeMillis() + TOKEN_TTL_MS;
        String payload = b64(user.username) + "." + b64(user.role) + "." + exp;
        String sig = hmac(payload, secret);
        return payload + "." + sig;
    }

    public static Claims verify(String token, String secret) {
        if (token == null || token.isBlank() || secret == null || secret.isBlank()) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 4) {
            return null;
        }
        String payload = parts[0] + "." + parts[1] + "." + parts[2];
        String expected = hmac(payload, secret);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                parts[3].getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        try {
            long exp = Long.parseLong(parts[2]);
            if (System.currentTimeMillis() > exp) {
                return null;
            }
            return new Claims(unb64(parts[0]), unb64(parts[1]));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String hmac(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] out = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(String s) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String unb64(String s) {
        return new String(Base64.getUrlDecoder().decode(s), StandardCharsets.UTF_8);
    }
}
