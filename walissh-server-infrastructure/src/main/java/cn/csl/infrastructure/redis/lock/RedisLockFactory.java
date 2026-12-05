package cn.csl.infrastructure.redis.lock;

import cn.csl.types.lock.RedisLockType;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

/**
 * Redis 锁工厂。
 */
@Component
@RequiredArgsConstructor
public class RedisLockFactory {

    private final RedissonClient redissonClient;

    /**
     * 获取锁
     *
     * @param lockType 锁类型
     * @param name     锁名称
     * @return 锁
     */
    public RLock getLock(RedisLockType lockType, String name) {
        if (lockType == RedisLockType.FAIR_LOCK) {
            return redissonClient.getFairLock(name);
        }
        return redissonClient.getLock(name);
    }

    /**
     * 获取联锁：把多个锁作为<b>原子整体</b>获取与释放 —— 要么全部拿到，要么一个都不拿。
     * <p>中途失败会自动释放已获得的那些子锁，调用方不必自己回滚，也就不会因为漏写回滚而泄漏锁。</p>
     * <p><b>子锁顺序由调用方保证</b>：Redisson 的 MultiLock 不会重排，
     * 若一处按 A→B 加锁、另一处按 B→A，两边会互相死锁。编程式模板会先排序，
     * 直接调用本方法时请自行排序。</p>
     *
     * @param locks 子锁
     * @return 联锁对象
     */
    public RLock getMultiLock(RLock... locks) {
        return redissonClient.getMultiLock(locks);
    }
}
