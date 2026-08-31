package top.wuhunyu.cap.server.core.store;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import top.wuhunyu.cap.server.core.handler.DateHandler;
import top.wuhunyu.cap.server.core.model.Challenge;
import top.wuhunyu.cap.server.core.properties.StoreType;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存存储
 *
 * @author wuhunyu
 * @date 2025/06/16 16:11
 **/

@RequiredArgsConstructor
public class InMemoryStore implements CapStore {

    private final Map<String, Challenge> challengeMap = new ConcurrentHashMap<>();

    private final Map<String, Instant> nonceMap = new ConcurrentHashMap<>();

    private final Map<String, Instant> tokenMap = new ConcurrentHashMap<>();

    private final DateHandler dateHandler;

    @Override
    public StoreType storeType() {
        return StoreType.IN_MEMORY;
    }

    @Override
    public boolean putChallenge(@NonNull final String token, @NonNull final Challenge challenge) {
        this.cleanChallenge(dateHandler.now());
        challengeMap.put(token, challenge);
        return true;
    }

    @Override
    public Challenge removeChallenge(@NonNull final String token) {
        this.cleanChallenge(dateHandler.now());
        return challengeMap.remove(token);
    }

    @Override
    public Challenge getChallenge(@NonNull final String token) {
        return challengeMap.get(token);
    }

    @Override
    public boolean consumeNonce(@NonNull final String nonce, @NonNull final Instant expires) {
        this.cleanNonce(dateHandler.now());
        return nonceMap.putIfAbsent(nonce, expires) == null;
    }

    @Override
    public boolean putToken(@NonNull final String token, @NonNull final Instant expires) {
        this.cleanToken(dateHandler.now());
        tokenMap.put(token, expires);
        return true;
    }

    @Override
    public Instant removeToken(@NonNull final String token) {
        this.cleanToken(dateHandler.now());
        return tokenMap.remove(token);
    }

    @Override
    public Instant getToken(@NonNull final String token) {
        return tokenMap.get(token);
    }

    @Override
    public void clean() {
        final var now = dateHandler.now();
        this.cleanChallenge(now);
        this.cleanNonce(now);
        this.cleanToken(now);
    }

    private void cleanChallenge(final Instant now) {
        challengeMap.entrySet().removeIf(entry -> entry.getValue().getExpires().isBefore(now));
    }

    private void cleanNonce(final Instant now) {
        nonceMap.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }

    private void cleanToken(final Instant now) {
        tokenMap.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }

}
