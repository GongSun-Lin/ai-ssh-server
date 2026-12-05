package cn.csl.infrastructure.redis.crawler;

import cn.csl.domain.common.adapter.port.CrawlerGuardPort;
import cn.csl.infrastructure.redis.counter.CounterManager;
import cn.csl.types.constant.RedisConstant;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 反爬虫防护端口实现：基于 Redis 计数器、临时封禁标记和原子计数。
 */
@Component
@RequiredArgsConstructor
public class RedissonCrawlerGuardAdapter implements CrawlerGuardPort {

    private final CounterManager counterManager;
    private final RedissonClient redissonClient;

    /**
     * 增加并返回计数
     * @param key           计数 key
     * @param window        窗口大小
     * @param timeUnit      窗口单位
     * @param expireSeconds 计数器过期时间（秒）
     * @return
     */
    @Override
    public long incrementCounter(String key, int window, TimeUnit timeUnit, long expireSeconds) {
        return counterManager.incrAndGetCounter(key, window, timeUnit, expireSeconds);
    }

    /**
     * 检查用户是否被临时封禁
     * @param userId
     * @return
     */
    @Override
    public boolean isTempBanned(Long userId) {
        return redissonClient.getBucket(tempBanKey(userId)).isExists();
    }

    /**
     * 临时封禁用户
     *
     * @param userId   用户 id
     * @param time     封禁时长
     * @param timeUnit 时长单位
     */
    @Override
    public void tempBan(Long userId, long time, TimeUnit timeUnit) {
        redissonClient.getBucket(tempBanKey(userId)).set(true, time, timeUnit);
    }

    /**
     * 记录并返回累计的临时封禁次数
     *
     * @param userId 用户 id
     * @param ttl    累计次数的观察窗口
     * @return
     */
    @Override
    public long recordBanStrike(Long userId, Duration ttl) {
        RAtomicLong strikes = redissonClient.getAtomicLong(banStrikesKey(userId));
        long total = strikes.incrementAndGet();
        if (total == 1) {
            // 只在首次触发时设置过期，形成「从第一次违规起固定窗口」；
            // 每次触发都续期会变成滑动窗口，让长期轻度违规也无限累积。
            strikes.expire(ttl);
        }
        return total;
    }

    /**
     * 临时封禁标记 key（用户级，不区分接口）
     */
    private String tempBanKey(Long userId) {
        return RedisConstant.CRAWLER_KEY_PREFIX + "ban:" + userId;
    }

    /**
     * 累计触发临时封禁的次数 key
     */
    private String banStrikesKey(Long userId) {
        return RedisConstant.CRAWLER_KEY_PREFIX + "ban-strikes:" + userId;
    }
}
