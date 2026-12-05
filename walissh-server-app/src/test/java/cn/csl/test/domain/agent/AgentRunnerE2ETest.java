package cn.csl.test.domain.agent;

import cn.csl.domain.agent.model.entity.ChatCommandEntity;
import cn.csl.domain.agent.service.IChatService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 会话级运行时的端到端验证：
 * createSession -> 按会话构建 runner（含本地工具） -> 模型调用 ListDirectory -> ADK 执行工具。
 *
 * @Author 陈世流
 */
@SpringBootTest
class AgentRunnerE2ETest {

    private static final String AGENT_ID = "100003";

    @Resource
    private IChatService chatService;

    @Test
    @DisplayName("会话级工具：模型能调用 ListDirectory，且工作区按 agentId/userId/sessionId 创建")
    void shouldExecuteListDirectoryInSessionWorkspace() {
        String userId = "e2e-user-" + System.currentTimeMillis();
        String sessionId = chatService.createSession(AGENT_ID, userId);

        ChatCommandEntity command = ChatCommandEntity.builder()
                .agentId(AGENT_ID)
                .userId(userId)
                .sessionId(sessionId)
                .texts(List.of(new ChatCommandEntity.Content.Text(
                        "请使用 ListDirectory 工具列出当前工作目录（path=\".\"，depth=1），只回复目录内容。")))
                .files(List.of())
                .inlineDatas(List.of())
                .build();

        List<String> outputs = chatService.handleMessage(command);

        assertThat(outputs).isNotEmpty();
        Path workspace = Path.of("data", "agent-workspaces", AGENT_ID, userId, sessionId);
        assertThat(Files.isDirectory(workspace))
                .as("会话工作区应存在: %s", workspace.toAbsolutePath())
                .isTrue();
    }
}
