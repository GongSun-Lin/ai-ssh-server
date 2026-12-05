package cn.csl.test.domain.agent;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.domain.agent.service.armory.node.AgentNode;
import com.google.adk.tools.BaseTool;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 OtherTool 配置装配出的本地工具（Glob / FileSystem / Grep / Shell）
 * 能通过 {@code ToolCallbacks.from -> SpringAiTool -> ADK BaseTool} 整条链路真实执行。
 *
 * <p>说明：{@link AgentNode#constructToolCallbacks} 只有在配置了 MCP / skills 时才会使用
 * 其构造依赖，这里只测 otherTool，因此工厂与 skills 服务传 null 即可。</p>
 *
 * @Author 陈世流
 */
class AgentNodeOtherToolTest {

    @TempDir
    Path workspace;

    private AgentNode agentNode;

    @BeforeEach
    void setUp() {
        agentNode = new AgentNode(null, null, null, null, null, null);
    }

    // ==================== 装配测试 ====================

    @Test
    @DisplayName("全部开启：应装配出 Read/Write/Edit/Glob/Grep/Bash/BashOutput/KillShell 8 个工具")
    void shouldRegisterAllEnabledTools() throws Exception {
        List<BaseTool> tools = buildTools(true, true, true, true);

        assertThat(toolNames(tools)).containsExactlyInAnyOrder(
                "Read", "Write", "Edit", "Glob", "Grep", "Bash", "BashOutput", "KillShell");

        // 每个工具都必须能转换为 ADK FunctionDeclaration，否则模型看不到该工具
        tools.forEach(tool -> {
            assertThat(tool.declaration())
                    .as("工具 %s 必须有 ADK 声明", tool.name())
                    .isPresent();
            assertThat(tool.declaration().get().parameters())
                    .as("工具 %s 必须有参数 schema", tool.name())
                    .isPresent();
        });
    }

    @Test
    @DisplayName("只开启 Glob：只注册 Glob，不混入其它工具")
    void shouldRegisterOnlyGlob() throws Exception {
        assertThat(toolNames(buildTools(true, false, false, false)))
                .containsExactly("Glob");
    }

    @Test
    @DisplayName("未配置 otherTool：不注册任何本地工具")
    void shouldRegisterNothingWhenOtherToolIsNull() throws Exception {
        AiAgentConfigTableVO.Module.ChatModel config = new AiAgentConfigTableVO.Module.ChatModel();

        assertThat(agentNode.constructToolCallbacks(config)).isEmpty();
    }

    @Test
    @DisplayName("workspace 为 null：不应抛 NPE，且不限制目录（可按绝对路径读取外部文件）")
    void nullWorkspaceShouldBeUnrestricted() throws Exception {
        assertUnrestrictedWhenNoWorkspace(null);
    }

    @Test
    @DisplayName("workspace 为空串：不应抛 NPE，且不限制目录")
    void blankWorkspaceShouldBeUnrestricted() throws Exception {
        assertUnrestrictedWhenNoWorkspace("");
    }

    // ==================== 真实执行测试（走 ADK BaseTool.runAsync） ====================

    @Test
    @DisplayName("Glob：能按 pattern 在工作目录下找到文件")
    void globShouldFindFilesInWorkspace() throws Exception {
        Files.createDirectories(workspace.resolve("src/main/java"));
        Files.writeString(workspace.resolve("src/main/java/DemoService.java"), "class DemoService {}");

        BaseTool glob = tool(buildTools(true, false, false, false), "Glob");
        String output = text(invoke(glob, Map.of("pattern", "**/*.java", "path", ".")));

        assertThat(output).contains("DemoService.java");
    }

    @Test
    @DisplayName("FileSystem：Write -> Read -> Edit 整条链路可用")
    void fileSystemToolsShouldWork() throws Exception {
        List<BaseTool> tools = buildTools(false, true, false, false);
        BaseTool write = tool(tools, "Write");
        BaseTool read = tool(tools, "Read");
        BaseTool edit = tool(tools, "Edit");

        String writeResult = text(invoke(write, Map.of(
                "filePath", "notes/hello.txt",
                "content", "hello spring-ai-agent-utils")));
        assertThat(writeResult).contains("Successfully created file");

        String readResult = text(invoke(read, Map.of("filePath", "notes/hello.txt")));
        assertThat(readResult).contains("hello spring-ai-agent-utils");

        String editResult = text(invoke(edit, Map.of(
                "filePath", "notes/hello.txt",
                "old_string", "hello",
                "new_string", "hi")));
        assertThat(editResult).contains("has been updated");

        // 断言磁盘上的最终内容
        assertThat(Files.readString(workspace.resolve("notes/hello.txt")))
                .isEqualTo("hi spring-ai-agent-utils");
    }

    @Test
    @DisplayName("Grep：能搜索到文件内容中的关键字")
    void grepShouldFindContent() throws Exception {
        Files.writeString(workspace.resolve("demo.txt"), "alpha\nbeta\nTODO: fix me\n");

        BaseTool grep = tool(buildTools(false, false, true, false), "Grep");
        String output = text(invoke(grep, Map.of("pattern", "TODO", "path", ".")));

        assertThat(output).contains("demo.txt");
    }

    @Test
    @DisplayName("Shell：能执行命令并返回输出")
    void shellShouldExecuteCommand() throws Exception {
        BaseTool bash = tool(buildTools(false, false, false, true), "Bash");
        String output = text(invoke(bash, Map.of("command", "echo hello-from-agent-utils")));

        assertThat(output).contains("hello-from-agent-utils");
    }

    @Test
    @DisplayName("FileSystem：工作目录之外的文件应被拒绝访问")
    void fileSystemShouldRejectPathOutsideWorkspace() throws Exception {
        Path outside = Files.createTempFile("outside-workspace", ".txt");
        try {
            Files.writeString(outside, "secret");

            BaseTool read = tool(buildTools(false, true, false, false), "Read");
            String output = text(invoke(read, Map.of("filePath", outside.toAbsolutePath().toString())));

            assertThat(output).contains("Access denied");
        } finally {
            Files.deleteIfExists(outside);
        }
    }

    @Test
    @DisplayName("ListDirectory + TodoWrite：能装配出对应的两个工具")
    void shouldRegisterListDirectoryAndTodoWrite() throws Exception {
        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool =
                new AiAgentConfigTableVO.Module.ChatModel.OtherTool();
        otherTool.setWorkspace(workspace.toAbsolutePath().toString());
        otherTool.setListDirectoryTool(true);
        otherTool.setTodoWriteTool(true);

        assertThat(toolNames(buildTools(otherTool)))
                .containsExactlyInAnyOrder("ListDirectory", "TodoWrite");
    }

    @Test
    @DisplayName("ListDirectory：能列出工作目录下的文件")
    void listDirectoryShouldListFiles() throws Exception {
        Files.writeString(workspace.resolve("a.txt"), "a");

        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool =
                new AiAgentConfigTableVO.Module.ChatModel.OtherTool();
        otherTool.setWorkspace(workspace.toAbsolutePath().toString());
        otherTool.setListDirectoryTool(true);

        BaseTool listDirectory = tool(buildTools(otherTool), "ListDirectory");
        String output = text(invoke(listDirectory, Map.of("path", ".")));

        assertThat(output).contains("a.txt");
    }

    @Test
    @DisplayName("按会话装配：工作区落在 workspaceRoot/agentId/userId/sessionId，记忆落在 memoriesRoot/agentId/userId")
    void sessionScopedToolsShouldIsolateWorkspaceAndMemory() throws Exception {
        Path workspaceRoot = workspace.resolve("workspaces");
        Path memoriesRoot = workspace.resolve("memories");

        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool =
                new AiAgentConfigTableVO.Module.ChatModel.OtherTool();
        otherTool.setWorkspaceRoot(workspaceRoot.toString());
        otherTool.setMemoriesRoot(memoriesRoot.toString());
        otherTool.setFileSystemTools(true);
        otherTool.setAutoMemoryTool(true);

        AiAgentConfigTableVO.Module.ChatModel config = new AiAgentConfigTableVO.Module.ChatModel();
        config.setOtherTool(otherTool);

        DefaultArmoryFactory.DynamicContext dynamicContext = new DefaultArmoryFactory.DynamicContext();
        dynamicContext.setUserId("user-1");
        dynamicContext.setSessionId("session-1");
        dynamicContext.setSessionScoped(true);

        List<BaseTool> tools = agentNode.constructToolCallbacks(config, dynamicContext, "agent-1");
        assertThat(toolNames(tools)).contains(
                "Read", "Write", "Edit",
                "MemoryView", "MemoryCreate", "MemoryStrReplace",
                "MemoryInsert", "MemoryDelete", "MemoryRename");

        // 文件工具：相对路径落在会话工作区
        text(invoke(tool(tools, "Write"), Map.of(
                "filePath", "note.txt",
                "content", "session-file")));
        Path expectedFile = workspaceRoot.resolve("agent-1").resolve("user-1")
                .resolve("session-1").resolve("note.txt");
        assertThat(Files.readString(expectedFile)).isEqualTo("session-file");

        // AutoMemory：相对路径落在用户记忆目录（跨会话共享、按用户隔离）
        text(invoke(tool(tools, "MemoryCreate"), Map.of(
                "path", "user_note.md",
                "fileText", "---\nname: user_note\ndescription: test\n---\nhello memory")));
        Path expectedMemory = memoriesRoot.resolve("agent-1").resolve("user-1").resolve("user_note.md");
        assertThat(Files.readString(expectedMemory)).contains("hello memory");
    }

    @Test
    @DisplayName("ToolCallListeners：包装后不改变工具列表，且工具仍能正常执行")
    void toolCallListenerShouldNotBreakToolExecution() throws Exception {
        Files.writeString(workspace.resolve("hello.txt"), "hello-listener");

        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool =
                new AiAgentConfigTableVO.Module.ChatModel.OtherTool();
        otherTool.setWorkspace(workspace.toAbsolutePath().toString());
        otherTool.setFileSystemTools(true);
        otherTool.setToolCallListeners(true);

        List<BaseTool> tools = buildTools(otherTool);
        assertThat(toolNames(tools)).containsExactlyInAnyOrder("Read", "Write", "Edit");

        String output = text(invoke(tool(tools, "Read"), Map.of("filePath", "hello.txt")));
        assertThat(output).contains("hello-listener");
    }

    // ==================== disabled-tools 测试 ====================

    @Test
    @DisplayName("disabled-tools：只剔除当前智能体配置的工具，其它工具保留")
    void disabledToolsShouldRemoveOnlyConfiguredTools() throws Exception {
        AiAgentConfigTableVO.Module.ChatModel config = configWithLocalTools();

        List<BaseTool> tools = agentNode.constructToolCallbacks(
                config, new DefaultArmoryFactory.DynamicContext(), "agent-1",
                "SynthesisAgent", List.of("Bash", "BashOutput", "KillShell"));

        assertThat(toolNames(tools)).containsExactlyInAnyOrder("Glob", "Grep");
    }

    @Test
    @DisplayName("disabled-tools：未命中的工具名只告警，不影响装配")
    void unknownDisabledToolNameShouldNotBreakAssembly() throws Exception {
        AiAgentConfigTableVO.Module.ChatModel config = configWithLocalTools();

        List<BaseTool> tools = agentNode.constructToolCallbacks(
                config, new DefaultArmoryFactory.DynamicContext(), "agent-1",
                "SynthesisAgent", List.of("NotExistsTool"));

        assertThat(toolNames(tools))
                .containsExactlyInAnyOrder("Glob", "Grep", "Bash", "BashOutput", "KillShell");
    }

    // ==================== 辅助方法 ====================

    /**
     * Glob + Grep + Bash 三个本地工具；用于验证 disabled-tools 的过滤效果。
     */
    private AiAgentConfigTableVO.Module.ChatModel configWithLocalTools() {
        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool =
                new AiAgentConfigTableVO.Module.ChatModel.OtherTool();
        otherTool.setWorkspace(workspace.toAbsolutePath().toString());
        otherTool.setGlobTool(true);
        otherTool.setGrepTool(true);
        otherTool.setShellTool(true);

        AiAgentConfigTableVO.Module.ChatModel config = new AiAgentConfigTableVO.Module.ChatModel();
        config.setOtherTool(otherTool);
        return config;
    }

    private List<BaseTool> buildTools(boolean glob, boolean fileSystem, boolean grep, boolean shell)
            throws Exception {
        return buildTools(workspace.toAbsolutePath().toString(), glob, fileSystem, grep, shell);
    }

    private List<BaseTool> buildTools(String workspacePath, boolean glob, boolean fileSystem,
                                      boolean grep, boolean shell) throws Exception {
        AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool =
                new AiAgentConfigTableVO.Module.ChatModel.OtherTool();
        otherTool.setWorkspace(workspacePath);
        otherTool.setGlobTool(glob);
        otherTool.setFileSystemTools(fileSystem);
        otherTool.setGrepTool(grep);
        otherTool.setShellTool(shell);
        return buildTools(otherTool);
    }

    private List<BaseTool> buildTools(AiAgentConfigTableVO.Module.ChatModel.OtherTool otherTool)
            throws Exception {
        AiAgentConfigTableVO.Module.ChatModel config = new AiAgentConfigTableVO.Module.ChatModel();
        config.setOtherTool(otherTool);
        return agentNode.constructToolCallbacks(config);
    }

    /**
     * workspace 为空时按 OtherTool#workspace 的约定表示不限制目录：
     * 装配不应失败，且能按绝对路径读取工作区外的文件。
     */
    private void assertUnrestrictedWhenNoWorkspace(String workspacePath) throws Exception {
        Path outside = Files.createTempFile("outside-workspace", ".txt");
        try {
            Files.writeString(outside, "outside-content");

            BaseTool read = tool(buildTools(workspacePath, false, true, false, false), "Read");
            String output = text(invoke(read, Map.of("filePath", outside.toAbsolutePath().toString())));

            assertThat(output).contains("outside-content");
        } finally {
            Files.deleteIfExists(outside);
        }
    }

    private static Set<String> toolNames(List<BaseTool> tools) {
        Set<String> names = new LinkedHashSet<>();
        tools.stream().map(BaseTool::name).forEach(names::add);
        return names;
    }

    private static BaseTool tool(List<BaseTool> tools, String name) {
        return tools.stream()
                .filter(tool -> name.equals(tool.name()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未装配出工具: " + name));
    }

    private static Map<String, Object> invoke(BaseTool tool, Map<String, Object> args) {
        return tool.runAsync(args, null).blockingGet();
    }

    /**
     * SpringAiTool 会把普通文本结果包成 {"result": "..."}；JSON 结果则原样返回 Map。
     */
    private static String text(Map<String, Object> response) {
        Object result = response.get("result");
        return result == null ? String.valueOf(response) : String.valueOf(result);
    }

}
