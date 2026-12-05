package cn.csl.domain.agent.service.armory.node;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.service.armory.AbstractArmorySupport;
import cn.csl.domain.agent.service.armory.factory.DefaultArmoryFactory;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.stereotype.Service;

/**
 * @Author 陈世流
 * @Date 2026/11/26 16:23
 * @Description: 大模型 API 接口节点
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ApiNode extends AbstractArmorySupport {
    private final ChatModelNode chatModelNode;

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
        log.info("Ai Agent 装配操作 - AiApiNode");
        AiAgentConfigTableVO configTableVO = requestParameter.getAiAgentConfigTableVO();
        AiAgentConfigTableVO.Module.AiApi aiApi = configTableVO.getModule().getAiApi();

        // 按会话重建运行时时复用模板客户端，避免每次新建连接
        if (dynamicContext.getOpenAiClient() == null) {
            // 构建 OpenAI 官方 SDK 客户端（Spring AI 2.x 已移除 OpenAiApi）
            String baseUrl = resolveSdkBaseUrl(aiApi);
            ClientOptions options = ClientOptions.builder()
                    .baseUrl(baseUrl)
                    .apiKey(aiApi.getApiKey())
                    .httpClient(SpringAiOpenAiHttpClient.builder().build())
                    .build();

            OpenAIClient openAiClient = new OpenAIClientImpl(options);
            // 设置到动态上下文里面 供后续节点使用
            dynamicContext.setOpenAiClient(openAiClient);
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
        return chatModelNode;
    }

    private String resolveSdkBaseUrl(AiAgentConfigTableVO.Module.AiApi aiApi) {
        String baseUrl = StringUtils.removeEnd(aiApi.getBaseUrl(), "/");
        String completionsPath = aiApi.getCompletionsPath();
        if (StringUtils.isNotBlank(completionsPath) && completionsPath.endsWith("/chat/completions")) {
            String prefix = completionsPath.substring(0, completionsPath.length() - "/chat/completions".length());
            if (StringUtils.isNotBlank(prefix)) {
                return baseUrl + prefix;
            }
        }
        if (StringUtils.isNotBlank(completionsPath)) {
            log.warn("自定义 completionsPath={} 无法映射到 OpenAI SDK 的固定端点，将使用 baseUrl={}",
                    completionsPath, baseUrl);
        }
        return baseUrl;
    }
}
