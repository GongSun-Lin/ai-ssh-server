package cn.csl.test.api.agent;

import com.google.adk.agents.LlmAgent;
import com.google.adk.agents.LoopAgent;
import com.google.adk.agents.SequentialAgent;
import com.google.adk.events.Event;
import com.google.adk.models.springai.SpringAI;
import com.google.adk.runner.InMemoryRunner;
import com.google.adk.sessions.Session;
import com.google.adk.tools.Annotations;
import com.google.adk.tools.FunctionTool;
import com.google.genai.types.Content;
import com.google.genai.types.Part;
import io.reactivex.rxjava3.core.Flowable;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;

import java.util.Map;


public class LoopAgentTest {
    private static final String APP_NAME = "IterativeWritingPipeline";
    private static final String USER_ID = "test_user_456";
    private static final String STATE_CURRENT_DOC = "current_document";
    private static final String STATE_CRITICISM = "criticism";

    @Annotations.Schema(description = "Call this function ONLY when the critique indicates no further changes are needed signaling the iterative process should end.")
    public static Map<String, Object> exitLoop() {
//        System.out.printf("[Tool Call] exitLoop triggered by %s \n", toolContext.agentName());
//        toolContext.actions().setEscalate(true);
        return Map.of("exit_loop", true);
    }


    public static void main(String[] args) {
        OpenAIClient openAiClient = new OpenAIClientImpl(ClientOptions.builder()
                .baseUrl("https://api.deepseek.com/v1")
                .apiKey("your-deepseek-api-key")
                .httpClient(SpringAiOpenAiHttpClient.builder().build())
                .build());

        ChatModel chatModel = OpenAiChatModel.builder()
                .openAiClient(openAiClient)
                .openAiClientAsync(openAiClient.async())
                .options(OpenAiChatOptions.builder()
                        .model("deepseek-flash")
                        .build())
                .build();

        // STEP 1: 初始写入代理（在开始时运行一次）
        LlmAgent initialWriterAgent = LlmAgent.builder()
                .model(new SpringAI(chatModel))
                .name("InitialWriterAgent")
                .description("Writes the initial document draft based on the topic, aiming for some initial substance.")
                .instruction("""
                            You are a Creative Writing Assistant tasked with starting a story.
                            Write the *first draft* of a short story (aim for 2-4 sentences).
                            Base the content *only* on the topic provided below. Try to introduce a specific element (like a character, a setting detail, or a starting action) to make it engaging.
                        
                            Output *only* the story/document text. Do not add introductions or explanations.
                        """)
                .outputKey(STATE_CURRENT_DOC)
                .includeContents(LlmAgent.IncludeContents.NONE)
                .build();

        // STEP 2a: 评论家代理（在改进循环内部）
        LlmAgent criticAgentInLoop = LlmAgent.builder()
                .model(new SpringAI(chatModel))
                .name("CriticAgent")
                .description("Refines the document based on critique, or calls exitLoop if critique indicates completion.")
                .instruction("""
                            You are a Creative Writing Assistant tasked with starting a story.
                             Write the *first draft* of a short story (aim for 2-4 sentences).
                             Base the content *only* on the topic provided below. Try to introduce a specific element (like a character, a setting detail, or a starting action) to make it engaging.
                        
                             Output *only* the story/document text. Do not add introductions or explanations.
                        """)
                .outputKey(STATE_CURRENT_DOC)
                .includeContents(LlmAgent.IncludeContents.NONE)
                .tools(FunctionTool.create(LoopAgentTest.class, "exitLoop"))
                .build();

        // STEP 2b: 精炼/退出代理（精炼循环内部）
        LlmAgent refinerAgentInLoop = LlmAgent.builder()
                .model(new SpringAI(chatModel))
                .name("RefinerAgent")
                .description("Writes the initial document draft based on the topic, aiming for some initial substance.")
                .instruction("""
                            You are a Creative Writing Assistant tasked with starting a story.
                            Write the *first draft* of a short story (aim for 2-4 sentences).
                            Base the content *only* on the topic provided below. Try to introduce a specific element (like a character, a setting detail, or a starting action) to make it engaging.
                        
                            Output *only* the story/document text. Do not add introductions or explanations.
                        """)
                .outputKey(STATE_CRITICISM)
                .includeContents(LlmAgent.IncludeContents.NONE)
                .build();

        // STEP 2: 精炼循环
        LoopAgent refinementLoop =
                LoopAgent.builder()
                        .name("RefinementLoop")
                        .description("Repeatedly refines the document with critique and then exits.")
                        .subAgents(criticAgentInLoop, refinerAgentInLoop) // 聚合子代理
                        .maxIterations(5)
                        .build();

        // STEP 3: Overall Sequential Pipeline
        SequentialAgent iterativeWriterAgent =
                SequentialAgent.builder()
                        .name(APP_NAME)
                        .description("Writes an initial document and then iteratively refines it with critique using an exit patch.")
                        .subAgents(initialWriterAgent, refinementLoop)
                        .build();

        // 创建一个 InMemoryRunner 来运行代理
        InMemoryRunner runner = new InMemoryRunner(iterativeWriterAgent, APP_NAME);
        //InMemoryRunner 自动创建会话服务。使用该服务创建会话
        Session session = runner.sessionService().createSession(APP_NAME, USER_ID).blockingGet();
        Content userMessage = Content.fromParts(Part.fromText("Write a document about a cat"));

        Flowable<Event> eventFlowable = runner.runAsync(USER_ID, session.id(), userMessage);
        eventFlowable.blockingForEach(event -> {
            if (event.finalResponse()) {

                System.out.println(event.stringifyContent());
            }
        });

    }
}
