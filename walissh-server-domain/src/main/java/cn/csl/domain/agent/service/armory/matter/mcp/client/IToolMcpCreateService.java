package cn.csl.domain.agent.service.armory.matter.mcp.client;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import org.springframework.ai.tool.ToolCallback;

/**
 * @Author 陈世流
 * @Date 2026/11/28 16:49
 * @Description: MCP 服务创建接口
 */
public interface IToolMcpCreateService {
    /**
     * 构建工具回调
     *
     * @param toolMcp
     * @return
     * @throws Exception
     */
    ToolCallback[] buildToolCallback(AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp) throws Exception;
}
