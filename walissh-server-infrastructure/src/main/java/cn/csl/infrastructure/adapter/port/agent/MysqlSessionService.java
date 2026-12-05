package cn.csl.infrastructure.adapter.port.agent;

import com.google.adk.events.Event;
import com.google.adk.sessions.BaseSessionService;
import com.google.adk.sessions.GetSessionConfig;
import com.google.adk.sessions.ListEventsResponse;
import com.google.adk.sessions.ListSessionsResponse;
import com.google.adk.sessions.Session;
import io.reactivex.rxjava3.core.Completable;
import io.reactivex.rxjava3.core.Maybe;
import io.reactivex.rxjava3.core.Single;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentMap;

/**
 * 基于 MySQL 的 ADK {@link BaseSessionService}。
 *
 * <p>本类只做参数校验与 RxJava 包装；所有 JDBC 和事务都在 {@link MysqlSessionStore}
 * 中同步执行。这样调用返回时数据已经落库，避免 @Transactional 包住返回 Single 的方法
 * 导致“订阅时才执行、事务代理已返回”的失效问题。</p>
 */
public class MysqlSessionService implements BaseSessionService {

    private final MysqlSessionStore store;

    public MysqlSessionService(MysqlSessionStore store) {
        this.store = Objects.requireNonNull(store, "store cannot be null");
    }


    @Deprecated
    @Override
    public Single<Session> createSession(String appName,
                                         String userId,
                                         @Nullable ConcurrentMap<String, Object> state,
                                         @Nullable String sessionId) {
        return doCreateSession(appName, userId, state, sessionId);
    }

    @Override
    public Single<Session> createSession(String appName,
                                         String userId,
                                         @Nullable Map<String, Object> state,
                                         @Nullable String sessionId) {
        return doCreateSession(appName, userId, state, sessionId);
    }

    private Single<Session> doCreateSession(String appName,
                                            String userId,
                                            @Nullable Map<String, Object> state,
                                            @Nullable String sessionId) {
        Objects.requireNonNull(appName, "appName cannot be null");
        Objects.requireNonNull(userId, "userId cannot be null");
        try {
            return Single.just(store.createSession(appName, userId, state, sessionId));
        } catch (RuntimeException e) {
            return Single.error(e);
        }
    }

    @Override
    public Maybe<Session> getSession(String appName,
                                     String userId,
                                     String sessionId,
                                     Optional<GetSessionConfig> config) {
        Objects.requireNonNull(appName, "appName cannot be null");
        Objects.requireNonNull(userId, "userId cannot be null");
        Objects.requireNonNull(sessionId, "sessionId cannot be null");
        Objects.requireNonNull(config, "config cannot be null");
        try {
            Optional<Session> session = store.getSession(
                    appName, userId, sessionId, config.orElse(null));
            return session.isPresent() ? Maybe.just(session.get()) : Maybe.empty();
        } catch (RuntimeException e) {
            return Maybe.error(e);
        }
    }

    @Override
    public Single<ListSessionsResponse> listSessions(String appName, String userId) {
        Objects.requireNonNull(appName, "appName cannot be null");
        Objects.requireNonNull(userId, "userId cannot be null");
        try {
            return Single.just(store.listSessions(appName, userId));
        } catch (RuntimeException e) {
            return Single.error(e);
        }
    }

    @Override
    public Completable deleteSession(String appName, String userId, String sessionId) {
        Objects.requireNonNull(appName, "appName cannot be null");
        Objects.requireNonNull(userId, "userId cannot be null");
        Objects.requireNonNull(sessionId, "sessionId cannot be null");
        try {
            store.deleteSession(appName, userId, sessionId);
            return Completable.complete();
        } catch (RuntimeException e) {
            return Completable.error(e);
        }
    }

    @Override
    public Single<ListEventsResponse> listEvents(String appName, String userId, String sessionId) {
        Objects.requireNonNull(appName, "appName cannot be null");
        Objects.requireNonNull(userId, "userId cannot be null");
        Objects.requireNonNull(sessionId, "sessionId cannot be null");
        try {
            return Single.just(store.listEvents(appName, userId, sessionId));
        } catch (RuntimeException e) {
            return Single.error(e);
        }
    }

    @Override
    public Single<Event> appendEvent(Session session, Event event) {
        Objects.requireNonNull(session, "session cannot be null");
        Objects.requireNonNull(event, "event cannot be null");

        // partial 事件不落库、不改 state/events
        if (event.partial().orElse(false)) {
            return Single.just(event);
        }

        try {
            boolean appended = store.appendEvent(session, event);
            // 幂等命中时不要再 super：否则内存 Session 会重复追加事件、重复应用 delta
            if (appended) {
                BaseSessionService.super.appendEvent(session, event);
                session.lastUpdateTime(Instant.ofEpochMilli(event.timestamp()));
            }
            return Single.just(event);
        } catch (RuntimeException e) {
            return Single.error(e);
        }
    }
}
