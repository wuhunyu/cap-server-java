package top.wuhunyu.cap.server.core.handler;

import lombok.RequiredArgsConstructor;
import top.wuhunyu.cap.server.core.exception.ChallengeStoreException;
import top.wuhunyu.cap.server.core.model.Challenge;
import top.wuhunyu.cap.server.core.model.ChallengeDetail;
import top.wuhunyu.cap.server.core.model.Token;
import top.wuhunyu.cap.server.core.properties.CapProperties;
import top.wuhunyu.cap.server.core.store.CapStore;
import top.wuhunyu.cap.server.core.utils.CryptoUtil;
import top.wuhunyu.cap.server.core.utils.RandomUtil;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;

/**
 * cap 处理器
 *
 * @author wuhunyu
 * @date 2025/06/16 16:22
 **/

@RequiredArgsConstructor
public class CapHandler {

    private static final int MAX_CHALLENGE_COUNT = 1000;

    private static final int MAX_CHALLENGE_SIZE = 256;

    private static final int MAX_CHALLENGE_DIFFICULTY = 16;

    private final CapProperties capProperties;

    private final CapStore capStore;

    private final DateHandler dateHandler;

    public Challenge createChallenge() {
        final var challengeCount = capProperties.getChallengeCount();
        final var challengeSize = capProperties.getChallengeSize();
        final var challengeDifficulty = capProperties.getChallengeDifficulty();
        this.validateChallengeProperties(challengeCount, challengeSize, challengeDifficulty);

        final var now = dateHandler.now();
        final var expires = now.plus(capProperties.getChallengeExpiresMs(), ChronoUnit.MILLIS);
        final var payload = new LinkedHashMap<String, Object>();
        payload.put("n", CryptoUtil.randomHex(25));
        payload.put("c", challengeCount);
        payload.put("s", challengeSize);
        payload.put("d", challengeDifficulty);
        payload.put("exp", expires.toEpochMilli());
        payload.put("iat", now.toEpochMilli());

        final var token = CryptoUtil.jwtSign(payload, capProperties.getSecret());
        return Challenge.builder()
                .challenge(ChallengeDetail.builder()
                        .c(challengeCount)
                        .s(challengeSize)
                        .d(challengeDifficulty)
                        .build())
                .token(token)
                .expires(expires)
                .build();
    }

    public Token redeemChallenge(
            final String token,
            final List<Long> solutions
    ) throws IllegalArgumentException, IllegalStateException, ChallengeStoreException {
        if (isBlank(token) || solutions == null) {
            throw new IllegalArgumentException("Invalid body");
        }

        final var payload = CryptoUtil.jwtVerify(token, capProperties.getSecret());
        if (payload == null) {
            throw new IllegalStateException("Invalid challenge token");
        }

        final var now = dateHandler.now();
        final var expiresMs = this.longValue(payload.get("exp"));
        if (expiresMs == null || expiresMs < now.toEpochMilli()) {
            throw new IllegalStateException("Challenge expired");
        }

        final var challengeCount = this.integerValue(payload.get("c"));
        final var challengeSize = this.integerValue(payload.get("s"));
        final var challengeDifficulty = this.integerValue(payload.get("d"));
        try {
            this.validateChallengeProperties(challengeCount, challengeSize, challengeDifficulty);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Invalid challenge token", e);
        }

        if (solutions.size() != challengeCount) {
            throw new IllegalArgumentException("Invalid solutions");
        }

        final var tokenFnv = RandomUtil.fnv1a(token);
        for (var i = 0; i < challengeCount; i++) {
            final var solution = solutions.get(i);
            if (solution == null) {
                throw new IllegalArgumentException("Invalid solutions");
            }

            final var index = String.valueOf(i + 1);
            final var saltSeed = RandomUtil.fnv1aResume(tokenFnv, index);
            final var targetSeed = RandomUtil.fnv1aResume(saltSeed, "d");
            final var salt = RandomUtil.prngFromHash(saltSeed, challengeSize);
            final var target = RandomUtil.prngFromHash(targetSeed, challengeDifficulty);
            if (!CryptoUtil.sha256Hex(salt + solution).startsWith(target)) {
                throw new IllegalStateException("Invalid solution");
            }
        }

        final var signature = CryptoUtil.jwtSignatureHex(token);
        if (signature == null) {
            throw new IllegalStateException("Invalid challenge token");
        }
        if (!capStore.consumeNonce(signature, Instant.ofEpochMilli(expiresMs))) {
            throw new IllegalStateException("Challenge already redeemed");
        }

        final var verToken = CryptoUtil.randomHex(15);
        final var tokenExpires = now.plus(capProperties.getTokenExpiresMs(), ChronoUnit.MILLIS);
        final var hash = CryptoUtil.sha256Hex(verToken);
        final var id = this.randomHexString(Math.toIntExact(capProperties.getIdSize()));
        if (!capStore.putToken(this.makeupToken(id, hash), tokenExpires)) {
            throw new ChallengeStoreException("Storage token failed, please try again later.");
        }

        return Token.builder()
                .token(this.makeupVerToken(id, verToken))
                .expires(tokenExpires)
                .build();
    }

    public Boolean validateToken(final String tokenStr) throws IllegalArgumentException {
        if (isBlank(tokenStr) || !tokenStr.contains(capProperties.getTokenKeySplitter())) {
            throw new IllegalArgumentException("Invalid body");
        }

        final var splits = tokenStr.split(Pattern.quote(capProperties.getTokenKeySplitter()), 2);
        if (splits.length != 2 || isBlank(splits[0]) || isBlank(splits[1])) {
            throw new IllegalArgumentException("Invalid body");
        }

        final var hash = CryptoUtil.sha256Hex(splits[1]);
        final var tokenKey = this.makeupToken(splits[0], hash);
        final var expires = capStore.removeToken(tokenKey);
        return expires != null && !expires.isBefore(dateHandler.now());
    }

    private String makeupToken(final String id, final String hash) {
        return String.format("%s%s%s", id, capProperties.getTokenKeySplitter(), hash);
    }

    private String makeupVerToken(final String id, final String verToken) {
        return String.format("%s%s%s", id, capProperties.getTokenKeySplitter(), verToken);
    }

    private String randomHexString(final int length) {
        if (length <= 0) {
            throw new IllegalArgumentException("Id size must be greater than 0");
        }
        return CryptoUtil.randomHex((length + 1) / 2).substring(0, length);
    }

    private void validateChallengeProperties(
            final Integer challengeCount,
            final Integer challengeSize,
            final Integer challengeDifficulty
    ) {
        if (challengeCount == null || challengeCount < 1 || challengeCount > MAX_CHALLENGE_COUNT ||
                challengeSize == null || challengeSize < 1 || challengeSize > MAX_CHALLENGE_SIZE ||
                challengeDifficulty == null || challengeDifficulty < 1 || challengeDifficulty > MAX_CHALLENGE_DIFFICULTY) {
            throw new IllegalArgumentException("Invalid challenge properties");
        }
    }

    private Integer integerValue(final Object value) {
        if (!(value instanceof Number number)) {
            return null;
        }
        final var longValue = number.longValue();
        if (longValue < Integer.MIN_VALUE || longValue > Integer.MAX_VALUE) {
            return null;
        }
        return (int) longValue;
    }

    private Long longValue(final Object value) {
        return value instanceof Number number ? number.longValue() : null;
    }

    private boolean isBlank(final String value) {
        return value == null || value.isBlank();
    }

}
