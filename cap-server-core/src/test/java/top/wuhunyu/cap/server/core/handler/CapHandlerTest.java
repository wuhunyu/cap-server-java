package top.wuhunyu.cap.server.core.handler;

import org.junit.jupiter.api.Test;
import top.wuhunyu.cap.server.core.properties.CapProperties;
import top.wuhunyu.cap.server.core.store.InMemoryStore;
import top.wuhunyu.cap.server.core.utils.CryptoUtil;
import top.wuhunyu.cap.server.core.utils.RandomUtil;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CapHandlerTest {

    private static final String SECRET = "cap-server-java-test-secret";

    @Test
    void shouldCreateJwtChallengeCompatibleWithCap0156() {
        final var dateHandler = new FixedDateHandler();
        final var handler = this.createHandler(dateHandler);

        final var challenge = handler.createChallenge();
        final var payload = CryptoUtil.jwtVerify(challenge.getToken(), SECRET);

        assertNotNull(payload);
        assertEquals(2, ((Number) payload.get("c")).intValue());
        assertEquals(16, ((Number) payload.get("s")).intValue());
        assertEquals(2, ((Number) payload.get("d")).intValue());
        assertEquals(dateHandler.now().toEpochMilli(), ((Number) payload.get("iat")).longValue());
        assertEquals(challenge.getExpires().toEpochMilli(), ((Number) payload.get("exp")).longValue());
    }

    @Test
    void shouldRejectRedeemingChallengeTwice() {
        final var dateHandler = new FixedDateHandler();
        final var handler = this.createHandler(dateHandler);
        final var challenge = handler.createChallenge();
        final var solutions = this.solve(challenge.getToken(), 2, 16, 2);

        final var token = handler.redeemChallenge(challenge.getToken(), solutions);
        assertNotNull(token.getToken());
        assertThrows(
                IllegalStateException.class,
                () -> handler.redeemChallenge(challenge.getToken(), solutions)
        );
    }

    @Test
    void shouldConsumeVerificationTokenOnce() {
        final var dateHandler = new FixedDateHandler();
        final var handler = this.createHandler(dateHandler);
        final var challenge = handler.createChallenge();
        final var token = handler.redeemChallenge(
                challenge.getToken(),
                this.solve(challenge.getToken(), 2, 16, 2)
        );

        assertTrue(handler.validateToken(token.getToken()));
        assertFalse(handler.validateToken(token.getToken()));
    }

    private CapHandler createHandler(final DateHandler dateHandler) {
        final var properties = CapProperties.builder()
                .secret(SECRET)
                .challengeCount(2)
                .challengeSize(16)
                .challengeDifficulty(2)
                .challengeExpiresMs(600000L)
                .tokenExpiresMs(1200000L)
                .idSize(16L)
                .tokenKeySplitter(":")
                .build();
        return new CapHandler(
                properties,
                new InMemoryStore(dateHandler),
                dateHandler
        );
    }

    private List<Long> solve(
            final String token,
            final int count,
            final int size,
            final int difficulty
    ) {
        final var solutions = new ArrayList<Long>(count);
        for (var i = 1; i <= count; i++) {
            final var salt = RandomUtil.prng(token + i, size);
            final var target = RandomUtil.prng(token + i + "d", difficulty);
            long solution = 0;
            while (!CryptoUtil.sha256Hex(salt + solution).startsWith(target)) {
                solution++;
            }
            solutions.add(solution);
        }
        return solutions;
    }

    private static class FixedDateHandler extends DateHandler {

        private final Instant now = Instant.parse("2026-08-31T01:00:00Z");

        @Override
        public Instant now() {
            return now;
        }

    }

}
