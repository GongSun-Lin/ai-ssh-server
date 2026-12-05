package cn.csl.domain.agent.service.armory.matter.mcp.client.factory;


import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.service.armory.matter.mcp.client.IToolMcpCreateService;
import cn.csl.domain.agent.service.armory.matter.mcp.client.impl.LocalIToolMcpCreateServiceImpl;
import cn.csl.domain.agent.service.armory.matter.mcp.client.impl.SSEIToolMcpCreateServiceImpl;
import cn.csl.domain.agent.service.armory.matter.mcp.client.impl.StdioIToolMcpCreateServiceImpl;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.AgentException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * @Author 陈世流
 * @Date 2026/11/28 16:56
 * @Description: MCP服务默认工厂
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DefaultMcpClientFactory {
    private final SSEIToolMcpCreateServiceImpl sseToolMcpCreateService;
    private final LocalIToolMcpCreateServiceImpl localToolMcpCreateService;
    private final StdioIToolMcpCreateServiceImpl stdioToolMcpCreateService;

    /**
     * @param toolMcp
     * @return cn.csl.domain.agent.service.armory.matter.client.mcp.IToolMcpCreateService
     * @Description: 根据toolMcp类型返回对应的MCP服务
     * @Author: 陈世流
     * @Date: 2026/11/28 16:59
     */
    public IToolMcpCreateService getToolMcpCreateService(AiAgentConfigTableVO.Module.ChatModel.ToolMcp toolMcp) {
        if (null != toolMcp.getSse()) {
            return sseToolMcpCreateService;
        }
        if (null != toolMcp.getLocal()) {
            return localToolMcpCreateService;
        }
        if (null != toolMcp.getStdio()) {
            return stdioToolMcpCreateService;
        }
        throw new AgentException(ResponseCode.NOT_FOUND_ERROR.getCode(), "未找到对应的MCP服务！");
    }
}
