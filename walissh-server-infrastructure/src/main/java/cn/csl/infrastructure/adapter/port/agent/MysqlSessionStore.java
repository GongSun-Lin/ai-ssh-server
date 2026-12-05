package cn.csl.infrastructure.adapter.port.agent;

import cn.csl.infrastructure.dao.AdkAppStateMapper;
import cn.csl.infrastructure.dao.AdkEventMapper;
import cn.csl.infrastructure.dao.AdkSessionMapper;
import cn.csl.infrastructure.dao.AdkUserStateMapper;
import cn.csl.infrastructure.dao.po.AdkAppStatePO;
import cn.csl.infrastructure.dao.po.AdkEventPO;
import cn.csl.infrastructure.dao.po.AdkSessionPO;
import cn.csl.infrastructure.dao.po.AdkUserStatePO;
import com.google.adk.events.Event;
import com.google.adk.events.EventActions;
import com.google.adk.sessions.GetSessionConfig;
import com.google.adk.sessions.ListEventsResponse;
import com.google.adk.sessions.ListSessionsResponse;
import com.google.adk.sessions.Session;
import com.google.adk.sessions.SessionException;
import com.google.adk.sessions.SessionNotFoundException;
import com.google.adk.sessions.State;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * ADK Session 的 MySQL 事务内核。
 *
 * <p>本类只做同步 JDBC 操作并返回普通 Java 对象，由 {@link MysqlSessionService}
 * 在方法体内同步调用后再包装成 RxJava 的 Single/Maybe/Completable。不要把 JDBC
 * 放进 Single.fromCallable/defer，否则 @Transactional 代理已经返回，事务不会生效。</p>
 *
 * <p>锁序固定：adk_session -> adk_app_state -> adk_user_state。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MysqlSessionStore {

    private static final int MAX_KEY_LENGTH = 128;
    private static final int TITLE_MAX_LENGTH = 50;
    private static final int TITLE_SOURCE_FIRST_USER_MESSAGE = 1;

    private final AdkSessionMapper sessionMapper;
    private final AdkEventMapper eventMapper;
    private final AdkAppStateMapper appStateMapper;
    private final AdkUserStateMapper userStateMapper;

    // ------------------------------------------------------------------
    // create
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public Session createSession(String appName,
                                 String userId,
                                 Map<String, Object> initialState,
                                 String requestedSessionId) {
        Objects.requireNonNull(appName, "appName cannot be null");
        Objects.requireNonNull(userId, "userId cannot be null");
        checkKeyLength("appName", appName);
        checkKeyLength("userId", userId);

        String sessionId = normalizeSessionId(requestedSessionId);

        StateDeltaSplit split = StateDeltaSplit.split(initialState);
        Map<String, Object> sessionState = StateDeltaSplit.withoutRemoved(split.session());

        long nowMs = System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now();

        AdkSessionPO sessionPO = AdkSessionPO.builder()
                .appName(appName)
                .userId(userId)
                .sessionId(sessionId)
                .state(AdkStateJsonCodec.toJson(sessionState))
                .lastUpdateTimeMs(nowMs)
                .nextEventSeq(0L)
                .version(0L)
                .createTime(now)
                .updateTime(now)
                .build();
        try {
            sessionMapper.insert(sessionPO);
        } catch (DataIntegrityViolationException e) {
            // 业务唯一键 (app_name,user_id,session_id) 冲突：对齐 ADK 1.14+ 的 REJECT 语义
            throw new SessionException(SessionException.SESSION_ALREADY_EXISTS, e);
        }

        Map<String, Object> appState = mergeAppState(appName, split.app());
        Map<String, Object> userState = mergeUserState(appName, userId, split.user());

        Map<String, Object> merged = new LinkedHashMap<>(sessionState);
        appState.forEach((key, value) -> merged.put(State.APP_PREFIX + key, value));
        userState.forEach((key, value) -> merged.put(State.USER_PREFIX + key, value));

        return Session.builder(sessionId)
                .appName(appName)
                .userId(userId)
                .state(merged)
                .events(List.of())
                .lastUpdateTime(Instant.ofEpochMilli(nowMs))
                .build();
    }

    // ------------------------------------------------------------------
    // read
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public Optional<Session> getSession(String appName,
                                        String userId,
                                        String sessionId,
                                        GetSessionConfig config) {
        AdkSessionPO sessionPO = sessionMapper.selectByBusinessKey(appName, userId, sessionId);
        if (sessionPO == null) {
            // 必须返回 empty：Runner.runAsync 的 autoCreateSession 分支依赖它
            return Optional.empty();
        }

        Integer numRecentEvents = config == null ? null : config.numRecentEvents().orElse(null);
        if (numRecentEvents != null && numRecentEvents < 0) {
            throw new SessionException("numRecentEvents must be greater than or equal to 0.");
        }
        Instant afterTimestamp = config == null ? null : config.afterTimestamp().orElse(null);

        List<Event> events;
        if (numRecentEvents != null && numRecentEvents == 0) {
            events = List.of();
        } else {
            events = loadRecentEvents(appName, userId, sessionId, afterTimestamp, numRecentEvents);
            // SQL 按 desc 取最近 N 条，返回给 ADK 前恢复时间正序
            Collections.reverse(events);
        }

        Map<String, Object> state = new LinkedHashMap<>(
                AdkStateJsonCodec.fromJson(sessionPO.getState()));
        loadAppState(appName).forEach((key, value) -> state.put(State.APP_PREFIX + key, value));
        loadUserState(appName, userId).forEach((key, value) -> state.put(State.USER_PREFIX + key, value));

        Session session = Session.builder(sessionPO.getSessionId())
                .appName(sessionPO.getAppName())
                .userId(sessionPO.getUserId())
                .state(state)
                .events(events)
                .lastUpdateTime(toInstant(sessionPO.getLastUpdateTimeMs()))
                .build();
        return Optional.of(session);
    }

    @Transactional(readOnly = true)
    public ListSessionsResponse listSessions(String appName, String userId) {
        List<AdkSessionPO> rows = sessionMapper.selectByUser(appName, userId);
        if (rows.isEmpty()) {
            return ListSessionsResponse.builder().build();
        }

        Map<String, Object> appState = loadAppState(appName);
        Map<String, Object> userState = loadUserState(appName, userId);

        List<Session> sessions = new ArrayList<>(rows.size());
        for (AdkSessionPO row : rows) {
            Map<String, Object> state = new LinkedHashMap<>(
                    AdkStateJsonCodec.fromJson(row.getState()));
            appState.forEach((key, value) -> state.put(State.APP_PREFIX + key, value));
            userState.forEach((key, value) -> state.put(State.USER_PREFIX + key, value));

            sessions.add(Session.builder(row.getSessionId())
                    .appName(row.getAppName())
                    .userId(row.getUserId())
                    .state(state)
                    .events(List.of())
                    .lastUpdateTime(toInstant(row.getLastUpdateTimeMs()))
                    .build());
        }
        return ListSessionsResponse.builder().sessions(sessions).build();
    }

    @Transactional(readOnly = true)
    public ListEventsResponse listEvents(String appName, String userId, String sessionId) {
        List<AdkEventPO> rows = eventMapper.selectAllAsc(appName, userId, sessionId);
        List<Event> events = new ArrayList<>(rows.size());
        for (AdkEventPO row : rows) {
            events.add(toEvent(row));
        }
        return ListEventsResponse.builder().events(events).build();
    }

    // ------------------------------------------------------------------
    // write
    // ------------------------------------------------------------------

    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(String appName, String userId, String sessionId) {
        AdkSessionPO sessionPO = sessionMapper.selectByBusinessKeyForUpdate(appName, userId, sessionId);
        if (sessionPO == null) {
            // 与 InMemorySessionService 一致：不存在时静默成功
            return;
        }
        eventMapper.deleteBySession(appName, userId, sessionId);
        sessionMapper.deleteByPrimaryKey(sessionPO.getId());
        // 不删除 app/user 全局状态：它们跨会话共享
    }

    /**
     * @return true 表示新事件已落库；false 表示同一 eventId 已存在且内容一致（幂等重试）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean appendEvent(Session session, Event event) {
        String appName = Objects.requireNonNull(session.appName(), "session.appName cannot be null");
        String userId = Objects.requireNonNull(session.userId(), "session.userId cannot be null");
        String sessionId = Objects.requireNonNull(session.id(), "session.id cannot be null");
        checkKeyLength("appName", appName);
        checkKeyLength("userId", userId);
        checkKeyLength("sessionId", sessionId);

        // 1. 锁会话行：同一会话的 append 在此串行
        AdkSessionPO sessionPO = sessionMapper.selectByBusinessKeyForUpdate(appName, userId, sessionId);
        if (sessionPO == null) {
            throw new SessionNotFoundException("Session not found: " + sessionId);
        }

        // 首条用户消息自动生成标题（不覆盖客户端/用户已设置的标题）
        applyAutoTitleIfNeeded(sessionPO, event);

        if (StringUtils.isBlank(event.id())) {
            event.setId(Event.generateEventId());
        }
        checkKeyLength("eventId", event.id());
        if (event.invocationId() != null && event.invocationId().length() > 256) {
            throw new SessionException("invocationId length must be <= 256");
        }
        if (event.author() != null) {
            checkKeyLength("author", event.author());
        }
        if (event.timestamp() <= 0) {
            event.setTimestamp(System.currentTimeMillis());
        }

        String eventJson = AdkEventJsonCodec.toStorageJson(event);

        // 2. 幂等：同一 eventId 已存在时，内容一致直接返回；内容不同视为冲突
        String existingJson = eventMapper.selectEventJsonByEventId(appName, userId, sessionId, event.id());
        if (existingJson != null) {
            if (AdkEventJsonCodec.sameContent(existingJson, eventJson)) {
                return false;
            }
            throw new SessionException(
                    "Event id already exists with different content: " + event.id());
        }

        // 3. 拆分 state delta
        EventActions actions = event.actions();
        Map<String, Object> stateDelta = actions == null ? Map.of() : actions.stateDelta();
        StateDeltaSplit split = StateDeltaSplit.split(stateDelta);

        // 4. 事件序号在会话行锁内分配
        long eventSeq = (sessionPO.getNextEventSeq() == null ? 0L : sessionPO.getNextEventSeq()) + 1L;
        long eventTimestampMs = event.timestamp();

        AdkEventPO eventPO = AdkEventPO.builder()
                .appName(appName)
                .userId(userId)
                .sessionId(sessionId)
                .eventId(event.id())
                .eventSeq(eventSeq)
                .invocationId(event.invocationId())
                .author(event.author())
                .eventTimestampMs(eventTimestampMs)
                .isPartial(0)
                .eventJson(eventJson)
                .createTime(LocalDateTime.now())
                .build();
        eventMapper.insert(eventPO);

        // 5. 会话级 state 读改写 + lastUpdateTime/nextEventSeq/version
        Map<String, Object> sessionState = AdkStateJsonCodec.fromJson(sessionPO.getState());
        StateDeltaSplit.apply(sessionState, split.session());

        long lastUpdateTimeMs = Math.max(
                sessionPO.getLastUpdateTimeMs() == null ? 0L : sessionPO.getLastUpdateTimeMs(),
                eventTimestampMs);

        AdkSessionPO update = new AdkSessionPO();
        update.setId(sessionPO.getId());
        update.setState(AdkStateJsonCodec.toJson(sessionState));
        update.setLastUpdateTimeMs(lastUpdateTimeMs);
        update.setNextEventSeq(eventSeq);
        sessionMapper.updateState(update);

        // 6. app/user 全局状态：只有确实带对应前缀 delta 时才加锁更新
        if (!split.app().isEmpty()) {
            mergeAppState(appName, split.app());
        }
        if (!split.user().isEmpty()) {
            mergeUserState(appName, userId, split.user());
        }

        return true;
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    /**
     * 首条用户消息自动生成标题。只在 title 为空时写入，不会覆盖用户标题。
     */
    private void applyAutoTitleIfNeeded(AdkSessionPO sessionPO, Event event) {
        if (sessionPO == null || StringUtils.isNotBlank(sessionPO.getTitle())) {
            return;
        }
        // 只取会话的第一条事件，避免旧会话在下一次用户消息时才被误设标题
        if (sessionPO.getNextEventSeq() != null && sessionPO.getNextEventSeq() > 0) {
            return;
        }
        if (!"user".equalsIgnoreCase(event.author())) {
            return;
        }
        String title = titleFromEvent(event);
        if (StringUtils.isBlank(title)) {
            return;
        }
        int updated = sessionMapper.updateTitleIfAbsent(
                sessionPO.getId(), title, TITLE_SOURCE_FIRST_USER_MESSAGE);
        if (updated > 0) {
            sessionPO.setTitle(title);
        }
    }

    private String titleFromEvent(Event event) {
        List<Part> parts = event.content().flatMap(Content::parts).orElse(List.of());

        String text = parts.stream()
                .map(Part::text)
                .flatMap(Optional::stream)
                .filter(StringUtils::isNotBlank)
                .findFirst()
                .orElse(null);

        if (StringUtils.isNotBlank(text)) {
            String normalized = text.replaceAll("\\s+", " ").trim();
            return StringUtils.abbreviate(normalized, TITLE_MAX_LENGTH);
        }

        boolean hasMedia = parts.stream()
                .anyMatch(part -> part.inlineData().isPresent() || part.fileData().isPresent());
        return hasMedia ? "图片/文件会话" : null;
    }

    private List<Event> loadRecentEvents(String appName,
                                         String userId,
                                         String sessionId,
                                         Instant afterTimestamp,
                                         Integer limit) {
        Long afterMs = afterTimestamp == null ? null : afterTimestamp.toEpochMilli();
        List<AdkEventPO> rows;
        if (afterMs == null && limit == null) {
            rows = eventMapper.selectRecent(appName, userId, sessionId);
        } else if (afterMs == null) {
            rows = eventMapper.selectRecentWithLimit(appName, userId, sessionId, limit);
        } else if (limit == null) {
            rows = eventMapper.selectRecentAfter(appName, userId, sessionId, afterMs);
        } else {
            rows = eventMapper.selectRecentAfterWithLimit(appName, userId, sessionId, afterMs, limit);
        }

        List<Event> events = new ArrayList<>(rows.size());
        for (AdkEventPO row : rows) {
            events.add(toEvent(row));
        }
        return events;
    }

    private Event toEvent(AdkEventPO row) {
        Event event = AdkEventJsonCodec.fromStorageJson(row.getEventJson());
        if (event.id() == null) {
            event.setId(row.getEventId());
        }
        if (event.invocationId() == null) {
            event.setInvocationId(row.getInvocationId());
        }
        if (event.timestamp() <= 0 && row.getEventTimestampMs() != null) {
            event.setTimestamp(row.getEventTimestampMs());
        }
        return event;
    }

    private Map<String, Object> mergeAppState(String appName, Map<String, Object> delta) {
        LocalDateTime now = LocalDateTime.now();
        // 先 seed 再 FOR UPDATE：避免对缺失键加 gap lock
        appStateMapper.insertIfAbsent(appName, now);
        AdkAppStatePO statePO = appStateMapper.selectByAppForUpdate(appName);
        if (statePO == null) {
            throw new SessionException("ADK app state row missing after upsert: " + appName);
        }

        Map<String, Object> state = AdkStateJsonCodec.fromJson(statePO.getState());
        if (delta != null && !delta.isEmpty()) {
            StateDeltaSplit.apply(state, delta);
            appStateMapper.updateState(appName, AdkStateJsonCodec.toJson(state), now);
        }
        return state;
    }

    private Map<String, Object> mergeUserState(String appName, String userId, Map<String, Object> delta) {
        LocalDateTime now = LocalDateTime.now();
        userStateMapper.insertIfAbsent(appName, userId, now);
        AdkUserStatePO statePO = userStateMapper.selectByUserForUpdate(appName, userId);
        if (statePO == null) {
            throw new SessionException(
                    "ADK user state row missing after upsert: " + appName + "/" + userId);
        }

        Map<String, Object> state = AdkStateJsonCodec.fromJson(statePO.getState());
        if (delta != null && !delta.isEmpty()) {
            StateDeltaSplit.apply(state, delta);
            userStateMapper.updateState(appName, userId, AdkStateJsonCodec.toJson(state), now);
        }
        return state;
    }

    private Map<String, Object> loadAppState(String appName) {
        AdkAppStatePO statePO = appStateMapper.selectByApp(appName);
        return statePO == null
                ? new LinkedHashMap<>()
                : AdkStateJsonCodec.fromJson(statePO.getState());
    }

    private Map<String, Object> loadUserState(String appName, String userId) {
        AdkUserStatePO statePO = userStateMapper.selectByUser(appName, userId);
        return statePO == null
                ? new LinkedHashMap<>()
                : AdkStateJsonCodec.fromJson(statePO.getState());
    }

    private static Instant toInstant(Long epochMillis) {
        return Instant.ofEpochMilli(epochMillis == null ? 0L : epochMillis);
    }

    private static String normalizeSessionId(String requestedSessionId) {
        String sessionId = requestedSessionId == null ? "" : requestedSessionId.trim();
        if (sessionId.isEmpty()) {
            return UUID.randomUUID().toString();
        }
        checkKeyLength("sessionId", sessionId);
        return sessionId;
    }

    private static void checkKeyLength(String field, String value) {
        if (value != null && value.length() > MAX_KEY_LENGTH) {
            throw new SessionException(field + " length must be <= " + MAX_KEY_LENGTH);
        }
    }
}
