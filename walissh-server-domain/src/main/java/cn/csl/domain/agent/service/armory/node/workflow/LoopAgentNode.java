package cn.csl.domain.agent.service.armory.node.workflow;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.model.valobj.enums.AgentTypeEnum;
import cn.csl.domain.agent.service.armory.AbstractArmorySupport;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.types.exception.AgentException;
import com.csl.wrench3.design.framework.tree.Context;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.google.adk.agents.BaseAgent;
import com.google.adk.agents.LoopAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/27 16:49
 * @Description: 循环智能体节点
 */
@Service("loopAgentNode")
@Slf4j
@RequiredArgsConstructor
public class LoopAgentNode extends AbstractArmorySupport {

    /**
     * 业务流程受理(模板方法,子类必实现)。
     *
     * <p>节点核心业务:处理自身业务逻辑(可读取 {@link Context} 中异步加载的数据),
     * 若存在下层分支,通过调用 {@link #router} 将流程递归转交给子节点,
     * 并将子节点结果作为本节点结果向上返回;叶子节点直接返回业务结果,不再递归。</p>
     *
     * @param requestParameter 入参
     * @param dynamicContext   上下文
     * @return 本节点(或其子树)业务处理结果
     * @throws Exception 业务处理异常
     */
    @Override
    protected AiAgentRegisterVO doApply(ArmoryCommandEntity requestParameter, DefaultArmoryFactory.DynamicContext dynamicContext) throws Exception {
        log.info("Ai Agent 装配操作 - LoopAgentNode");

        AiAgentConfigTableVO.Module.AgentWorkflow agentWorkflow = dynamicContext.getCurrentAgentWorkflow();
        // 获取子代理名称列表
        List<String> subAgentNames = agentWorkflow.getSubAgents();
        // 根据名称列表查询子代理列表
        List<BaseAgent> subAgents = dynamicContext.queryAgentList(subAgentNames);
        // 创建循环智能体
        LoopAgent loopAgent =
                LoopAgent.builder()
                        .name(agentWorkflow.getName())
                        .description(agentWorkflow.getDescription())
                        .subAgents(subAgents) // 聚合子代理
                        .maxIterations(agentWorkflow.getMaxIterations())
                        .build();

        // 将循环智能体添加到代理组
        dynamicContext.getAgentGroups().put(agentWorkflow.getName(), loopAgent);
        return router(requestParameter, dynamicContext);
    }

    /**
     * 获取待执行策略(下一跳节点处理器)。
     *
     * <p>典型实现:读取 {@code dynamicContext} 中共享的数据(如异步加载的账户标签、
     * 授信状态、用户等级),结合入参做规则判断,返回对应的子节点
     * {@link StrategyHandler};若当前节点是叶子节点(无后续分支),返回
     * {@code defaultStrategyHandler} 或 {@code null} 表示链路终止。</p>
     *
     * @param requestParameter 入参
     * @param dynamicContext   上下文(节点间传递、共享的数据)
     * @return 下一跳策略处理器;返回 null 时由路由器的默认处理器兜底
     * @throws Exception 选路过程中可能抛出的异常(如依赖数据缺失)
     */
    @Override
    public StrategyHandler<ArmoryCommandEntity, DefaultArmoryFactory.DynamicContext, AiAgentRegisterVO> get(ArmoryCommandEntity requestParameter, DefaultArmoryFactory.DynamicContext dynamicContext) throws Exception {
        // 返回智能体工作流节点处理器
       return getBean("agentWorkflowNode");
    }
}
