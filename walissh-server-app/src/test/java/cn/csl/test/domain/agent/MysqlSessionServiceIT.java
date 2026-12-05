package cn.csl.test.domain.agent;

import com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration;
import cn.csl.domain.agent.adapter.port.AgentSessionQueryPort;
import cn.csl.domain.agent.model.valobj.AgentSessionDetailVO;
import cn.csl.domain.agent.model.valobj.AgentSessionPageVO;
import cn.csl.infrastructure.adapter.port.agent.AdkSessionServiceConfig;
import cn.csl.infrastructure.adapter.port.agent.MysqlAgentSessionQueryAdapter;
import cn.csl.infrastructure.adapter.port.agent.MysqlSessionStore;
import com.google.adk.events.Event;
import com.google.adk.events.EventActions;
import com.google.adk.sessions.BaseSessionService;
import com.google.adk.sessions.GetSessionConfig;
import com.google.adk.sessions.Session;
import com.google.adk.sessions.SessionException;
import com.google.adk.sessions.State;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * MySQL SessionService 集成测试。
 *
 * <p>直接连 application-dev.yml 里的本地 MySQL，不启动完整应用，不调用 LLM。
 * 类名以 IT 结尾，默认 surefire（只包含 *Test.java）不会自动执行。</p>
 */
@SpringBootTest(classes = MysqlSessionServiceIT.TestConfig.class)
class MysqlSessionServiceIT {

    @Configuration
    @EnableTransactionManagement
    @MapperScan("cn.csl.infrastructure.dao")
    @Import({
            DataSourceAutoConfiguration.class,
            DataSourceTransactionManagerAutoConfiguration.class,
            MybatisPlusAutoConfiguration.class,
            MysqlSessionStore.class,
            AdkSessionServiceConfig.class,
            MysqlAgentSessionQueryAdapter.class
    })
    static class TestConfig {
    }

    @Autowired
    private BaseSessionService sessionService;

    @Autowired
    private AgentSessionQueryPort agentSessionQueryPort;

    @Test
    void shouldPersistSessionEventsAndStateScopes() {
        String appName = "it-app-" + UUID.randomUUID();
        String userId = "it-user";
        String sessionId = "it-session-" + UUID.randomUUID();

        Session created = sessionService.createSession(
                        appName, userId,
                        Map.of("k", "v", "app:shared", "A", "user:pref", "U", "temp:x", "T"),
                        sessionId)
                .blockingGet();

        assertThat(created.id()).isEqualTo(sessionId);
        assertThat(created.state())
                .containsEntry("k", "v")
                .containsEntry("app:shared", "A")
                .containsEntry("user:pref", "U")
                .doesNotContainKey("temp:x");

        // 同一 (app,user,sessionId) 重复创建应被拒绝
        assertThatThrownBy(() -> sessionService.createSession(appName, userId, Map.of(), sessionId)
                .blockingGet())
                .isInstanceOf(SessionException.class)
                .hasMessageContaining(SessionException.SESSION_ALREADY_EXISTS);

        Session loaded = sessionService.getSession(appName, userId, sessionId, Optional.empty())
                .blockingGet();
        assertThat(loaded.state())
                .containsEntry("app:shared", "A")
                .containsEntry("user:pref", "U");

        Event event = Event.builder()
                .id("it-event-" + UUID.randomUUID())
                .invocationId("it-invocation")
                .author("user")
                .content(Content.fromParts(Part.fromText("hello mysql session")))
                .actions(EventActions.builder()
                        .stateDelta(Map.of(
                                "k2", 2,
                                "app:shared", "A2",
                                "user:pref", "U2",
                                "temp:t", "T2",
                                "k", State.REMOVED))
                        .build())
                .build();

        assertThat(sessionService.appendEvent(loaded, event).blockingGet()).isSameAs(event);

        // 首条用户消息自动生成标题
        AgentSessionPageVO page = agentSessionQueryPort.pageSessions(
                appName, userId, null, 1, 10);
        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getRecords()).hasSize(1);
        assertThat(page.getRecords().get(0).getTitle()).isEqualTo("hello mysql session");

        AgentSessionDetailVO detail = agentSessionQueryPort.getSessionDetail(
                appName, userId, sessionId);
        assertThat(detail).isNotNull();
        assertThat(detail.getTitle()).isEqualTo("hello mysql session");
        assertThat(detail.getMessages())
                .anyMatch(message -> "hello mysql session".equals(message.getText()));

        // 用户修改标题
        assertThat(agentSessionQueryPort.updateTitle(appName, userId, sessionId, "新的会话标题"))
                .isTrue();
        assertThat(agentSessionQueryPort.getSessionDetail(appName, userId, sessionId).getTitle())
                .isEqualTo("新的会话标题");

        Session afterAppend = sessionService.getSession(appName, userId, sessionId, Optional.empty())
                .blockingGet();
        assertThat(afterAppend.events()).hasSize(1);
        assertThat(afterAppend.state())
                .doesNotContainKey("k")
                .containsEntry("k2", 2)
                .containsEntry("app:shared", "A2")
                .containsEntry("user:pref", "U2")
                .doesNotContainKey("temp:t");

        // 幂等：同一 eventId + 同一内容不应重复落库
        assertThat(sessionService.appendEvent(afterAppend, event).blockingGet()).isSameAs(event);
        assertThat(sessionService.getSession(appName, userId, sessionId, Optional.empty())
                .blockingGet().events()).hasSize(1);

        // 第二条事件：验证 numRecentEvents / afterTimestamp / 排序
        Event secondEvent = Event.builder()
                .id("it-event-" + UUID.randomUUID())
                .invocationId("it-invocation-2")
                .author("model")
                .content(Content.fromParts(Part.fromText("second event")))
                .timestamp(event.timestamp() + 1000)
                .build();
        assertThat(sessionService.appendEvent(afterAppend, secondEvent).blockingGet())
                .isSameAs(secondEvent);

        Session latestOne = sessionService.getSession(
                        appName, userId, sessionId,
                        Optional.of(GetSessionConfig.builder().numRecentEvents(1).build()))
                .blockingGet();
        assertThat(latestOne.events()).hasSize(1);
        assertThat(latestOne.events().get(0).id()).isEqualTo(secondEvent.id());

        Session afterFirst = sessionService.getSession(
                        appName, userId, sessionId,
                        Optional.of(GetSessionConfig.builder()
                                .afterTimestamp(Instant.ofEpochMilli(event.timestamp() + 1))
                                .build()))
                .blockingGet();
        assertThat(afterFirst.events()).hasSize(1);
        assertThat(afterFirst.events().get(0).id()).isEqualTo(secondEvent.id());

        // app/user 状态跨会话共享
        String otherSessionId = "it-session-" + UUID.randomUUID();
        sessionService.createSession(appName, userId, Map.of(), otherSessionId).blockingGet();
        Session otherSession = sessionService.getSession(appName, userId, otherSessionId, Optional.empty())
                .blockingGet();
        assertThat(otherSession.state())
                .containsEntry("app:shared", "A2")
                .containsEntry("user:pref", "U2");

        // numRecentEvents = 0：只取会话元数据，不加载事件
        Session noEvents = sessionService.getSession(
                        appName, userId, sessionId,
                        Optional.of(GetSessionConfig.builder().numRecentEvents(0).build()))
                .blockingGet();
        assertThat(noEvents.events()).isEmpty();

        assertThat(sessionService.listEvents(appName, userId, sessionId).blockingGet().events())
                .hasSize(2);

        // 物理删除会话及其事件（走会话查询端口）
        assertThat(agentSessionQueryPort.deleteSession(appName, userId, sessionId)).isTrue();
        assertThat(sessionService.getSession(appName, userId, sessionId, Optional.empty())
                .isEmpty().blockingGet()).isTrue();

        // 清理：其他会话也删除，app/user 状态保留是预期行为
        sessionService.deleteSession(appName, userId, otherSessionId).blockingAwait();
    }
}
