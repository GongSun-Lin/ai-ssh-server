package cn.csl.domain.agent.model.valobj;

import com.google.adk.runner.Runner;
import com.openai.client.OpenAIClient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;

/**
 * @Description: Agent 注册参数对象
 * @Author: 陈世流
 * @Date: 2026/11/26 16:16
 */
@Getter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AiAgentRegisterVO {
    /**
     * 应用名称
     */
    private String appName;

    /**
     * 智能体ID
     */
    private String agentId;

    /**
     * 智能体名称
     */
    private String agentName;

    /**
     * 智能体描述
     */
    private String agentDesc;

    /**
     * 智能体执行对象
     */
    private Runner runner;

    /**
     * 智能体原始配置，用于按会话重建运行时
     */
    private AiAgentConfigTableVO config;

    /**
     * 会话模型（按会话重建时复用）
     */
    private ChatModel chatModel;

    /**
     * OpenAI SDK 客户端（按会话重建时复用）
     */
    private OpenAIClient openAiClient;

    /**
     * Agent 级共享工具（MCP / skills），按会话重建时复用
     */
    private List<ToolCallback> sharedToolCallbacks;

    /**
     * 随会话运行时创建、需要在 Runner 淘汰/删除/关闭时释放的资源
     * （如子代理的 TaskRepository 线程池）。
     */
    private List<AutoCloseable> closeables;
}
