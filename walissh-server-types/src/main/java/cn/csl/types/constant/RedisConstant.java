package cn.csl.types.constant;

/**
 * @Description: Redis 常量
 */
public interface RedisConstant {

    /**
     * @param null
     * @return java.lang.String
     * @Description: 用户签到 Redis 前缀
     */
    String USER_SIGN_IN_REDIS_PREFIX = "user:signins";

    /**
     * @Description: 验证码 Redis 前缀
     */
    String CAPTCHA_KEY_PREFIX = "user:captcha:";

    /**
     * Redis 锁 key 前缀，用于隔离锁 key
     */
    String LOCK_KEY_PREFIX = "redis-lock:";

    /**
     * Redis 限流 key 前缀，用于隔离限流器 key
     */
    String RATE_LIMIT_KEY_PREFIX = "redis-rate-limit:";

    /**
     * Redis 爬虫 key 前缀，用于隔离爬虫器 key
     */
    String CRAWLER_KEY_PREFIX = "crawler:";

    /**
     * 登录失败计数 / 锁定 Redis Key
     */
    String REDIS_KEY_LOGIN_FAIL_COUNT = "login:fail:count:";
    String REDIS_KEY_LOGIN_LOCK = "login:lock:";
    int MAX_LOGIN_FAIL_COUNT = 5;

    /**
     * @param year
     * @param userId
     * @return java.lang.String
     * @Description: 获取用户签到 Redis key
     */
    static String getUserSignInRedisKey(int year, long userId) {
        return String.format("%s:%d:%d", USER_SIGN_IN_REDIS_PREFIX, year, userId);

    }

}
