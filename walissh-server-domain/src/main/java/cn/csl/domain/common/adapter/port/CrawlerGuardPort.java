package cn.csl.domain.common.adapter.port;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 反爬虫防护端口。
 * <p>封装计数器、临时封禁标记、临时封禁触发次数等技术操作，
 * trigger 的 {@code @CrawlerDetect} 切面只负责策略判断，具体存储交给 infrastructure。</p>
 */
public interface CrawlerGuardPort {

    /**
     * 固定窗口计数 +1 并返回当前窗口计数。
     *
     * @param key           计数 key
     * @param window        窗口大小
     * @param timeUnit      窗口单位
     * @param expireSeconds 计数器过期时间（秒）
     * @return 当前窗口计数
     */
    long incrementCounter(String key, int window, TimeUnit timeUnit, long expireSeconds);

    /**
     * 用户是否处于临时封禁期。
     */
    boolean isTempBanned(Long userId);

    /**
     * 对用户设置临时封禁。
     *
     * @param userId   用户 id
     * @param time     封禁时长
     * @param timeUnit 时长单位
     */
    void tempBan(Long userId, long time, TimeUnit timeUnit);

    /**
     * 记录一次「触发临时封禁」，返回观察窗口内的累计次数。
     *
     * @param userId 用户 id
     * @param ttl    累计次数的观察窗口
     * @return 累计触发次数
     */
    long recordBanStrike(Long userId, Duration ttl);
}
