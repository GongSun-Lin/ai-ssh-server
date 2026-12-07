package cn.csl.domain.agent.service.armory.node;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.model.valobj.enums.ThinkingLevel;
import cn.csl.domain.agent.service.armory.AbstractArmorySupport;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.openai.client.OpenAIClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * @Author 陈世流
 * @Date 2026/11/27 13:41
 * @Description: 会话模型节点
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatModelNode extends AbstractArmorySupport {
    private final AgentNode agentNode;

    /**
     * 业务流程受理(模板方法,子类必实现)。
     *
     * <p>节点核心业务:处理自身业务逻辑(可读取 {@link com.csl.wrench3.design.framework.tree.Context} 中异步加载的数据),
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
        log.info("Ai Agent 装配操作 - ChatModelNode");
        // 获取上个节点流转的 OpenAI SDK 客户端
        OpenAIClient openAiClient = dynamicContext.getOpenAiClient();
        // 获取配置信息
        AiAgentConfigTableVO aiAgentConfigTableVO = requestParameter.getAiAgentConfigTableVO();
        // 获取会话模型配置
        AiAgentConfigTableVO.Module.ChatModel chatModelConfig = aiAgentConfigTableVO.getModule().getChatModel();

        // 按会话重建运行时时复用模板 ChatModel
        if (dynamicContext.getChatModel() == null) {
            OpenAiChatOptions.Builder optionsBuilder = OpenAiChatOptions.builder()
                    .model(chatModelConfig.getModelName());

        // 思考强度：未配置时沿用服务端默认
            ThinkingLevel thinkingLevel = chatModelConfig.getThinkingLevel();
            if (thinkingLevel == ThinkingLevel.DISABLED) {
                optionsBuilder.extraBody(Map.of("thinking", Map.of("type", "disabled")));
            } else if (thinkingLevel != null) {
                optionsBuilder.reasoningEffort(thinkingLevel.getReasoningEffort());
            }

            // 创建会话模型
            ChatModel chatModel = OpenAiChatModel.builder()
                    .openAiClient(openAiClient)
                    .openAiClientAsync(openAiClient.async())
                    .options(optionsBuilder.build())
                    .build();
            // 存储到上下文,供后续节点使用
            dynamicContext.setChatModel(chatModel);
        }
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
        return agentNode;
    }
}
