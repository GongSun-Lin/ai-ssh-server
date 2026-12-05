package cn.csl.infrastructure.adapter.port.agent;

import com.google.adk.sessions.State;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 按 ADK 的 state 作用域拆分 delta：
 *
 * <ul>
 *   <li>{@code app:}  -> app 级全局状态（去前缀）</li>
 *   <li>{@code user:} -> user 级全局状态（去前缀）</li>
 *   <li>{@code temp:} -> 不持久化</li>
 *   <li>其余           -> session 级状态</li>
 * </ul>
 */
final class StateDeltaSplit {

    private final Map<String, Object> session;
    private final Map<String, Object> app;
    private final Map<String, Object> user;

    private StateDeltaSplit(Map<String, Object> session,
                            Map<String, Object> app,
                            Map<String, Object> user) {
        this.session = session;
        this.app = app;
        this.user = user;
    }

    static StateDeltaSplit split(Map<String, Object> state) {
        Map<String, Object> session = new LinkedHashMap<>();
        Map<String, Object> app = new LinkedHashMap<>();
        Map<String, Object> user = new LinkedHashMap<>();

        if (state != null) {
            state.forEach((key, value) -> {
                if (key == null || key.startsWith(State.TEMP_PREFIX)) {
                    return;
                }
                if (key.startsWith(State.APP_PREFIX)) {
                    app.put(key.substring(State.APP_PREFIX.length()), value);
                } else if (key.startsWith(State.USER_PREFIX)) {
                    user.put(key.substring(State.USER_PREFIX.length()), value);
                } else {
                    session.put(key, value);
                }
            });
        }
        return new StateDeltaSplit(session, app, user);
    }

    static void apply(Map<String, Object> target, Map<String, Object> delta) {
        if (target == null || delta == null || delta.isEmpty()) {
            return;
        }
        delta.forEach((key, value) -> {
            if (value == State.REMOVED || value == null) {
                target.remove(key);
            } else {
                target.put(key, value);
            }
        });
    }

    static Map<String, Object> withoutRemoved(Map<String, Object> state) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (state != null) {
            state.forEach((key, value) -> {
                if (key != null && value != null && value != State.REMOVED) {
                    result.put(key, value);
                }
            });
        }
        return result;
    }

    Map<String, Object> session() {
        return session;
    }

    Map<String, Object> app() {
        return app;
    }

    Map<String, Object> user() {
        return user;
    }
}
