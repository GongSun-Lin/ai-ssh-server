package cn.csl.domain.agent.service.armory.factory;

import cn.csl.domain.agent.model.entity.ArmoryCommandEntity;
import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.AiAgentRegisterVO;
import cn.csl.domain.agent.service.armory.node.RootNode;
import cn.csl.types.utils.SpringContextUtils;
import com.csl.wrench3.design.framework.tree.Context;
import com.csl.wrench3.design.framework.tree.StrategyHandler;
import com.google.adk.agents.BaseAgent;
import com.openai.client.OpenAIClient;
import lombok.*;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.MapUtils;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @Description: 默认工厂
 * @Author: 陈世流
 * @Date: 2026/11/26 16:14
 */
@Service
@RequiredArgsConstructor
public class DefaultArmoryFactory {

    private final RootNode rootNode;

    /**
     * @Description: 策略处理器
     * @Author: 陈世流
     * @Date: 2026/11/26 16:15
     */
    public StrategyHandler<ArmoryCommandEntity, DynamicContext, AiAgentRegisterVO> armoryStrategyHandler() {
        return rootNode;
    }

    /**
     * @param agentId
     * @return cn.csl.domain.agent.model.valobj.AiAgentRegisterVO
     * @Description: 获取智能体注册信息
     * @Author: 陈世流
     * @Date: 2026/11/30 11:27
     */
    public AiAgentRegisterVO getAiAgentRegisterVO(String agentId) {
        return SpringContextUtils.getBean(agentId, AiAgentRegisterVO.class);
    }

    /**
     * @Description: 动态上下文
     * @Author: 陈世流
     * @Date: 2026/11/26 16:15
     */
    @Data
    @NoArgsConstructor
    @Builder
    @AllArgsConstructor
    public static class DynamicContext implements Context {
        /**
         * OpenAI 官方 SDK 客户端（Spring AI 2.x 起替代 OpenAiApi）
         */
        private OpenAIClient openAiClient;
        /**
         * OpenAiChatModel
         */
        private ChatModel chatModel;
        /**
         * 智能体集合
         * key：智能体名称
         * value：智能体实例 详情请看 {@link BaseAgent} 的子类
         */
        private final Map<String, BaseAgent> agentGroups = new HashMap<>();
        /**
         * 当前执行的智能体工作流
         */
        private AiAgentConfigTableVO.Module.AgentWorkflow currentAgentWorkflow;
        /**
         * 当前执行的智能体工作流的步骤索引
         */
        private AtomicInteger currentStepIndex = new AtomicInteger(0);
        /**
         * 共享数据
         */
        private final Map<String, Object> data = new HashMap<>();

        /**
         * Agent 级共享工具（MCP / skills）；按会话重建时由模板传入，避免重复建连
         */
        private List<ToolCallback> sharedToolCallbacks;

        /**
         * 当前用户 ID（按会话装配时使用）
         */
        private String userId;

        /**
         * 当前会话 ID（按会话装配时使用）
         */
        private String sessionId;

        /**
         * 是否为按会话重建运行时；true 时 RunnerNode 不注册全局 Spring Bean
         */
        private boolean sessionScoped;

        /**
         * 装配过程中创建、需要随会话运行时一起关闭的资源（如 TaskRepository）。
         *
         * <p>模板装配阶段不会创建会话级资源；按会话重建时由 RunnerNode 转移到
         * AiAgentRegisterVO，最终由 AgentRunnerService 的 RunnerHolder 关闭。</p>
         */
        @Builder.Default
        private List<AutoCloseable> closeables = new ArrayList<>();

        /**
         * 登记一个需要随运行时关闭的资源。
         */
        public void addCloseable(AutoCloseable closeable) {
            if (closeable != null) {
                this.closeables.add(closeable);
            }
        }

        /**
         * 写入共享数据。
         *
         * @param key   数据标识(约定全局唯一,避免节点间覆盖冲突)
         * @param value 数据值(可为任意类型)
         */
        @Override
        public <T> void setValue(String key, T value) {
            data.put(key, value);
        }

        /**
         * 读取共享数据。
         *
         * @param key 数据标识
         * @return key 对应的数据;不存在时返回 null
         */
        @Override
        @SuppressWarnings("unchecked")
        public <T> T getValue(String key) {
            return (T) data.get(key);
        }

        /**
         * 根据智能体名称列表查询智能体列表。
         *
         * @param agentNames
         * @return
         */
        public List<BaseAgent> queryAgentList(List<String> agentNames) {
            if (CollectionUtils.isEmpty(agentNames) || MapUtils.isEmpty(agentGroups)) {
                return Collections.emptyList();
            }
            return agentNames.stream()
                    .map(agentGroups::get)
                    .filter(Objects::nonNull)
                    .toList();
        }
        /**
         * 增加步骤索引
         */
        public void addStepIndex() {
            currentStepIndex.incrementAndGet();
        }
        /**
         * 获取步骤索引
         */
        public int getCurrentStepIndex() {
            return currentStepIndex.get();
        }

    }
}
