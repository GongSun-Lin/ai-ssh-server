package cn.csl.domain.user.adapter.port;

/**
 * 登录失败次数与账号锁定端口。
 */
public interface LoginAttemptPort {

    /**
     * 检查账号是否处于登录失败锁定状态，锁定则抛出异常
     *
     * @param account 账号
     */
    void checkLocked(String account);

    /**
     * 记录一次登录失败
     *
     * @param account 账号
     */
    void recordFailure(String account);

    /**
     * 登录成功后清除失败计数与锁定标记
     *
     * @param account 账号
     */
    void clear(String account);
}
