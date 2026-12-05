package cn.csl.trigger.http.context;

import cn.csl.domain.user.model.entity.User;
import lombok.experimental.UtilityClass;

/**
 * 当前登录用户上下文（ThreadLocal）。
 * <p>由 {@code SaTokenInterceptor} 在登录校验通过后写入，请求结束后由
 * {@code ContextCleanupInterceptor} 统一清理，防止线程池复用导致内存泄漏和数据串号。</p>
 */
@UtilityClass
public final class UserContext {

    private static final ThreadLocal<User> USER_HOLDER = new ThreadLocal<>();

    /**
     * 写入当前登录用户
     */
    public static void setUser(User user) {
        USER_HOLDER.set(user);
    }

    /**
     * 获取当前登录用户，未登录或非 Web 上下文时返回 {@code null}
     */
    public static User getUser() {
        return USER_HOLDER.get();
    }

    /**
     * 获取当前登录用户 id，未登录时返回 {@code null}
     */
    public static Long getUserId() {
        User user = getUser();
        return user == null ? null : user.getId();
    }

    /**
     * 清理当前线程的用户上下文，必须在请求结束后调用
     */
    public static void clear() {
        USER_HOLDER.remove();
    }
}
