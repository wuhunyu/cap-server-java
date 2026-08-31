package top.wuhunyu.cap.server.core.utils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;

/**
 * 加密工具类
 *
 * @author wuhunyu
 **/
public final class CryptoUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();

    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();

    private static final String JWT_HEADER = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";

    private static final String JWT_HEADER_BASE64 = base64Url(JWT_HEADER.getBytes(StandardCharsets.UTF_8));

    private CryptoUtil() {
    }

    public static String randomHex(final int bytesCount) {
        if (bytesCount <= 0) {
            throw new IllegalArgumentException("Bytes count must be greater than 0");
        }
        final var bytes = new byte[bytesCount];
        SECURE_RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public static String sha256Hex(final String value) {
        try {
            final var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(
                    digest.digest(value.getBytes(StandardCharsets.UTF_8))
            );
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm is unavailable", e);
        }
    }

    public static String jwtSign(
            final Map<String, Object> payload,
            final String secret
    ) {
        validateSecret(secret);
        try {
            final var body = base64Url(
                    OBJECT_MAPPER.writeValueAsBytes(payload)
            );
            final var signingInput = String.format("%s.%s", JWT_HEADER_BASE64, body);
            final var signature = hmacSha256(secret, signingInput);
            return String.format(
                    "%s.%s",
                    signingInput,
                    base64Url(signature)
            );
        } catch (Exception e) {
            throw new IllegalStateException("Failed to create challenge token", e);
        }
    }

    public static Map<String, Object> jwtVerify(
            final String token,
            final String secret
    ) {
        validateSecret(secret);
        if (token == null || token.isBlank()) {
            return null;
        }

        final var firstDot = token.indexOf('.');
        final var lastDot = token.lastIndexOf('.');
        if (firstDot < 1 || lastDot <= firstDot || token.indexOf('.', firstDot + 1) != lastDot) {
            return null;
        }

        try {
            final var signingInput = token.substring(0, lastDot);
            final var expected = hmacSha256(secret, signingInput);
            final var actual = BASE64_URL_DECODER.decode(token.substring(lastDot + 1));
            if (!MessageDigest.isEqual(expected, actual)) {
                return null;
            }

            final var payload = BASE64_URL_DECODER.decode(
                    token.substring(firstDot + 1, lastDot)
            );
            return OBJECT_MAPPER.readValue(
                    payload,
                    new TypeReference<>() {
                    }
            );
        } catch (Exception e) {
            return null;
        }
    }

    public static String jwtSignatureHex(final String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        final var lastDot = token.lastIndexOf('.');
        if (lastDot < 0 || lastDot == token.length() - 1) {
            return null;
        }
        try {
            return HexFormat.of().formatHex(
                    BASE64_URL_DECODER.decode(token.substring(lastDot + 1))
            );
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static void validateSecret(final String secret) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Cap server secret is required");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 16) {
            throw new IllegalArgumentException("Cap server secret must be at least 16 bytes");
        }
    }

    private static byte[] hmacSha256(
            final String secret,
            final String value
    ) throws Exception {
        final var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(
                secret.getBytes(StandardCharsets.UTF_8),
                "HmacSHA256"
        ));
        return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String base64Url(final byte[] value) {
        return BASE64_URL_ENCODER.encodeToString(value);
    }

}
