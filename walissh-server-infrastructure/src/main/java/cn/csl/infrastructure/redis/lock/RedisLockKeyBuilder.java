package cn.csl.infrastructure.redis.lock;

import org.springframework.stereotype.Component;

import static cn.csl.types.constant.RedisConstant.LOCK_KEY_PREFIX;

/**
 * Redis 锁 key 的构造器。
 * <p>只负责「全局前缀 + 可选的用户维度」，不读取任何 Web 上下文 ——
 * 当前用户 id 由 trigger 的切面从 {@code UserContext} 取出后作为参数传入，
 * 从而保证 infrastructure 不反向依赖 trigger。</p>
 * <p>最终格式：{@code {全局前缀}{baseKey}[:{userId}]}</p>
 */
@Component
public class RedisLockKeyBuilder {

    /**
     * 构造最终锁 key。
     *
     * @param baseKey 业务 key，<b>不要自带全局前缀</b>，否则会拼成两段前缀
     * @param userId  按用户加锁时的用户 id；不需要用户维度时传 {@code null}
     * @return 最终锁 key
     */
    public String build(String baseKey, Long userId) {
        String key = LOCK_KEY_PREFIX + baseKey;
        return userId == null ? key : key + ":" + userId;
    }
}
