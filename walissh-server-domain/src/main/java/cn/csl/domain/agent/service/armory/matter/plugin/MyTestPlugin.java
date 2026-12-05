package cn.csl.domain.agent.service.armory.matter.plugin;

import com.google.adk.agents.BaseAgent;
import com.google.adk.agents.CallbackContext;
import com.google.adk.agents.InvocationContext;
import com.google.adk.models.LlmRequest;
import com.google.adk.models.LlmResponse;
import com.google.adk.plugins.BasePlugin;
import com.google.adk.tools.BaseTool;
import com.google.adk.tools.ToolContext;
import com.google.genai.types.Content;
import io.reactivex.rxjava3.core.Maybe;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * @Author 陈世流
 * @Date 2026/11/28 17:42
 * @Description: 测试插件 只需要集成 BasePlugin 即可，可以重写很多方法
 */
@Service("myTestPlugin")
@Slf4j
public class MyTestPlugin extends BasePlugin {

    public MyTestPlugin(String name) {
        super(name);
    }

    public MyTestPlugin() {
        super("MyTestPlugin");
    }

    /**
     * 在调用开始之前接收到用户消息时执行的回调。
     *
     * @param invocationContext 调用上下文，包含调用的所有信息。
     * @param userMessage       用户输入的消息内容。
     * @return An optional Content to replace the user message. Returning Empty to proceed normally.
     */
    @Override
    public Maybe<Content> onUserMessageCallback(InvocationContext invocationContext, Content userMessage) {
        log.info("用户输入的消息：{}", userMessage.text());
        return super.onUserMessageCallback(invocationContext, userMessage);
    }


    /**
     * 在调用代理的主逻辑之前执行的回调。
     *
     * @param agent           The agent that is about to run.
     * @param callbackContext The context for the agent invocation.
     * @return An optional Content object to bypass the agent's execution. Returning Empty to proceed
     * normally.
     */
    @Override
    public Maybe<Content> beforeAgentCallback(BaseAgent agent, CallbackContext callbackContext) {
        log.info("智能体名称：{}",agent.name());
        return super.beforeAgentCallback(agent, callbackContext);
    }

    /**
     * 在请求发送到模型之前执行的回调。
     *
     * @param callbackContext The context for the current agent call.
     * @param llmRequest      The mutable request builder, allowing modification of the request before it
     *                        is sent to the model.
     * @return An optional LlmResponse to trigger an early exit. Returning Empty to proceed normally.
     */
    @Override
    public Maybe<LlmResponse> beforeModelCallback(CallbackContext callbackContext, LlmRequest.Builder llmRequest) {
        LlmRequest llmRequest1 = llmRequest.build();
        log.info("模型请求：{}", llmRequest1.model().get());
        return super.beforeModelCallback(callbackContext, llmRequest);
    }

    /**
     * 在调用工具之前执行的回调。
     * 如果工具配置给类 Spring AI 的 ChatModel 那里而不是谷歌的 LlmAgent 的Tools里面，那么这个工具回调不会被调用
     * @param tool        The patch instance that is about to be executed.
     * @param toolArgs    The dictionary of arguments to be used for invoking the patch.
     * @param toolContext The context specific to the patch execution.
     * @return An optional Map to stop the patch execution and return this response immediately.
     * Returning Empty to proceed normally.
     */
    @Override
    public Maybe<Map<String, Object>> beforeToolCallback(BaseTool tool, Map<String, Object> toolArgs, ToolContext toolContext) {
        log.info("工具名称：{}", tool.name());
        return super.beforeToolCallback(tool, toolArgs, toolContext);
    }
}
