package cn.csl.domain.agent.service.armory.matter.mcp.client.impl;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.service.armory.matter.mcp.client.IToolMcpCreateService;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.client.transport.StdioClientTransport;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@Slf4j
public class StdioIToolMcpCreateServiceImpl implements IToolMcpCreateService {
    /**
     * 构建工具回调
     *
     * @param toolMcp
     * @return
     */
    @Override
    public ToolCallback[] buildToolCallback(AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp) {

        AiAgentConfigTableVO.Module.ChatModel.ToolMcp.StdioServerParameters stdioConfig = toolMcp.getStdio();
        AiAgentConfigTableVO.Module.ChatModel.ToolMcp.StdioServerParameters.ServerParameters serverParameters = stdioConfig.getServerParameters();

        // 构建 STDIO MCP 参数
        ServerParameters stdioParams = ServerParameters.builder(serverParameters.getCommand())
                .args(serverParameters.getArgs())
                .env(serverParameters.getEnv())
                .build();

        // 创建 STDIO 客户端传输层
        StdioClientTransport stdioClientTransport = new StdioClientTransport(stdioParams, McpJsonDefaults.getMapper());
        // 构建 STDIO MCP 客户端
        McpSyncClient mcpSyncClient = McpClient.sync(stdioClientTransport)
                .requestTimeout(Duration.ofSeconds(stdioConfig.getRequestTimeout()))
                .initializationTimeout(Duration.ofSeconds(60))
                .build();
        // 初始化 MCP 客户端
        McpSchema.InitializeResult initialize = mcpSyncClient.initialize();
        log.info("工具 MCP STDIO 初始化 [{}] {}", stdioConfig.getName(), initialize);
        // 构建 STDIO MCP 客户端
        return SyncMcpToolCallbackProvider.builder()
                .mcpClients(mcpSyncClient).build()
                .getToolCallbacks();
    }
}
