package cn.csl.domain.user.adapter.port;

/**
 * 登录态端口。
 * <p>由基础设施层对接 sa-token 等具体实现，领域层只依赖抽象。</p>
 */
public interface LoginStatePort {

    /**
     * 登录并记录登录态
     *
     * @param userId     用户 id
     * @param deviceType 设备类型
     */
    void login(Long userId, String deviceType);

    /**
     * 注销当前登录态
     */
    void logout();

    /**
     * 踢下线指定用户的所有登录态
     *
     * @param userId 用户 id
     */
    void kickout(Long userId);

    /**
     * 当前请求是否已登录
     */
    boolean isLogin();

    /**
     * 获取当前登录用户 id，未登录返回 null
     */
    Long currentUserId();
}
