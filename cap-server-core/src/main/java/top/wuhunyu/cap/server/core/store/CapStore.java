package top.wuhunyu.cap.server.core.store;

import top.wuhunyu.cap.server.core.model.Challenge;
import top.wuhunyu.cap.server.core.properties.StoreType;

import java.time.Instant;

/**
 * cap 存储
 *
 * @author wuhunyu
 * @date 2025/06/16 16:13
 **/

public interface CapStore {

    StoreType storeType();

    boolean putChallenge(String token, Challenge challenge);

    Challenge removeChallenge(String token);

    Challenge getChallenge(String token);

    /**
     * 原子占用 challenge token 的 nonce，防止同一 challenge 被重复兑换。
     *
     * @param nonce   challenge token 签名
     * @param expires nonce 过期时间
     * @return true 表示首次占用成功，false 表示已经被占用
     */
    boolean consumeNonce(String nonce, Instant expires);

    boolean putToken(String token, Instant expires);

    Instant removeToken(String token);

    Instant getToken(String token);

    void clean();

}
