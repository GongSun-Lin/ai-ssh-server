package cn.csl.domain.agent.service.armory.node;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.model.valobj.enums.AgentTypeEnum;
import cn.csl.domain.agent.service.armory.AbstractArmorySupport;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import cn.csl.domain.agent.service.armory.node.workflow.LoopAgentNode;
import cn.csl.domain.agent.service.armory.node.workflow.ParallelAgentNode;
import cn.csl.domain.agent.service.armory.node.workflow.SequentialAgentNode;
import cn.csl.types.exception.AgentException;
import com.csl.wrench3.design.framework.tree.Context;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/11/27 16:40
 * @Description: 智能体工作流节点
 */
@Service("agentWorkflowNode")
@Slf4j
@RequiredArgsConstructor
public class AgentWorkflowNode extends AbstractArmorySupport {
    private final LoopAgentNode loopAgentNode;
    private final SequentialAgentNode sequentialAgentNode;
    private final ParallelAgentNode parallelAgentNode;
    private final RunnerNode runnerNode;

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
        log.info("Ai Agent 装配操作 - AgentWorkflowNode");

        AiAgentConfigTableVO aiAgentConfigTableVO = requestParameter.getAiAgentConfigTableVO();
        List<AiAgentConfigTableVO.Module.AgentWorkflow> agentWorkflows = aiAgentConfigTableVO.getModule().getAgentWorkflows();

        // 如果没有配置智能体工作流，或者当前步骤索引大于等于工作流列表大小，则流转到执行节点
        if (CollectionUtils.isEmpty(agentWorkflows) || dynamicContext.getCurrentStepIndex() >= agentWorkflows.size()) {
            dynamicContext.setCurrentAgentWorkflow(null);
            return router(requestParameter, dynamicContext);
        }

        // 设置当前智能体工作流
        dynamicContext.setCurrentAgentWorkflow(agentWorkflows.get(dynamicContext.getCurrentStepIndex()));
        // 步骤值增加用于切换到下一个工作流
        dynamicContext.addStepIndex();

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
        // 根据工作流类型返回对应的策略处理器
        AiAgentConfigTableVO.Module.AgentWorkflow currentAgentWorkflow = dynamicContext.getCurrentAgentWorkflow();

        // 如果没有配置工作流说明只配置了一个或多个智能体但是没有使用工作流模式，直接使用配置里的 runner 指定的智能体
        if (null == currentAgentWorkflow) {
            return runnerNode;
        }
        // 根据工作流类型返回对应的策略处理器
        AgentTypeEnum agentTypeEnum = AgentTypeEnum.getType(currentAgentWorkflow.getType());
        if (null == agentTypeEnum) {
            throw new AgentException("智能体工作流类型不存在!");
        }
        // 根据节点类型返回对应的策略处理器
        return switch (agentTypeEnum.getNode()) {
            case "loopAgentNode" -> loopAgentNode;
            case "parallelAgentNode" -> parallelAgentNode;
            case "sequentialAgentNode" -> sequentialAgentNode;
            default -> runnerNode;
        };
    }
}
