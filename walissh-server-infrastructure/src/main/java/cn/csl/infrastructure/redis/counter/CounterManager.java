package cn.csl.infrastructure.redis.counter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RScript;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.IntegerCodec;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/**
 * 通用计数器（可用于统计频率、限流、封禁等）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CounterManager {

    private final RedissonClient redissonClient;

    /**
     * 增加并返回计数，默认统计一分钟内的计数结果
     *
     * @param key 缓存键
     * @return 当前窗口计数
     */
    public long incrAndGetCounter(String key) {
        return incrAndGetCounter(key, 1, TimeUnit.MINUTES);
    }

    /**
     * 增加并返回计数
     *
     * @param key          缓存键
     * @param timeInterval 时间间隔
     * @param timeUnit     时间间隔单位
     * @return 当前窗口计数
     */
    public long incrAndGetCounter(String key, int timeInterval, TimeUnit timeUnit) {
        long expirationTimeInSeconds = timeUnit.toSeconds(timeInterval);
        return incrAndGetCounter(key, timeInterval, timeUnit, expirationTimeInSeconds);
    }

    /**
     * 增加并返回计数
     *
     * @param key                     缓存键
     * @param timeInterval            时间间隔
     * @param timeUnit                时间间隔单位
     * @param expirationTimeInSeconds 计数器缓存过期时间
     * @return 当前窗口计数
     */
    public long incrAndGetCounter(String key, int timeInterval, TimeUnit timeUnit, long expirationTimeInSeconds) {
        if (StringUtils.isBlank(key)) {
            return 0;
        }

        // 过期时间至少等于窗口时长，避免窗口内 key 提前过期导致计数丢失
        long minExpire = timeUnit.toSeconds(timeInterval);
        long effectiveExpire = Math.max(expirationTimeInSeconds, minExpire);

        // 根据时间粒度生成 redisKey
        long timeFactor = switch (timeUnit) {
            case SECONDS -> Instant.now().getEpochSecond() / timeInterval;
            case MINUTES -> Instant.now().getEpochSecond() / 60 / timeInterval;
            case HOURS -> Instant.now().getEpochSecond() / 3600 / timeInterval;
            default -> throw new IllegalArgumentException("不支持的时间Unit: " + timeUnit);
        };

        String redisKey = key + ":" + timeFactor;

        // Lua 脚本
        String luaScript =
                "if redis.call('exists', KEYS[1]) == 1 then " +
                        "  return redis.call('incr', KEYS[1]); " +
                        "else " +
                        "  redis.call('set', KEYS[1], 1); " +
                        "  redis.call('expire', KEYS[1], ARGV[1]); " +
                        "  return 1; " +
                        "end";

        // 执行 Lua 脚本
        RScript script = redissonClient.getScript(IntegerCodec.INSTANCE);
        Object countObj = script.eval(
                RScript.Mode.READ_WRITE,
                luaScript,
                RScript.ReturnType.LONG,
                Collections.singletonList(redisKey), effectiveExpire);
        return (long) countObj;
    }
}
