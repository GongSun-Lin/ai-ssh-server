package cn.csl.test.api.agent;

import com.google.adk.agents.LlmAgent;
import com.google.adk.agents.ParallelAgent;
import com.google.adk.agents.SequentialAgent;
import com.google.adk.events.Event;
import com.google.adk.models.springai.SpringAI;
import com.google.adk.runner.InMemoryRunner;
import com.google.adk.sessions.Session;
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


public class ParallelAgentTest {

    private static final String APP_NAME = "parallel_research_app";
    private static final String USER_ID = "research_user_01";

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


        // --- 1. 定义研究员子代理（并行运行）——
        // 研究员1：可再生能源
        LlmAgent researcherAgent1 = LlmAgent.builder()
                .name("RenewableEnergyResearcher")
                .model(new SpringAI(chatModel))
                .instruction("""
                        You are an AI Research Assistant specializing in energy.
                        Research the latest advancements in 'renewable energy sources'.
                        Use the Google Search tool provided.
                        Summarize your key findings concisely (1-2 sentences).
                        Output *only* the summary.
                        """)
                .description("Researches renewable energy sources.")
                .outputKey("renewable_energy_result") // Store result in state
                .build();

        LlmAgent researcherAgent2 = LlmAgent.builder()
                .name("EVResearcher")
                .model(new SpringAI(chatModel))
                .instruction("""
                        You are an AI Research Assistant specializing in transportation.
                        Research the latest developments in 'electric vehicle technology'.
                        Use the Google Search tool provided.
                        Summarize your key findings concisely (1-2 sentences).
                        Output *only* the summary.
                        """)
                .description("Researches electric vehicle technology.")
                .outputKey("ev_technology_result") // Store result in state
                .build();

        LlmAgent researcherAgent3 = LlmAgent.builder()
                .name("CarbonCaptureResearcher")
                .model(new SpringAI(chatModel))
                .instruction("""
                        You are an AI Research Assistant specializing in climate solutions.
                        Research the current state of 'carbon capture methods'.
                        Use the Google Search tool provided.
                        Summarize your key findings concisely (1-2 sentences).
                        Output *only* the summary.
                        """)
                .description("Researches carbon capture methods.")
                .outputKey("carbon_capture_result") // Store result in state
                .build();

        ParallelAgent parallelResearchAgent =
                ParallelAgent.builder()
                        .name("ParallelWebResearchAgent")
                        .subAgents(researcherAgent1, researcherAgent2, researcherAgent3)
                        .description("Runs multiple research agents in parallel to gather information.")
                        .build();

        LlmAgent mergerAgent =
                LlmAgent.builder()
                        .name("SynthesisAgent")
                        .model(new SpringAI(chatModel))
                        .instruction(
                                """
                                        You are an AI Assistant responsible for combining research findings into a structured report.
                                        Your primary task is to synthesize the following research summaries, clearly attributing findings to their source areas. Structure your response using headings for each topic. Ensure the report is coherent and integrates the key points smoothly.
                                        **Crucially: Your entire response MUST be grounded *exclusively* on the information provided in the 'Input Summaries' below. Do NOT add any external knowledge, facts, or details not present in these specific summaries.**
                                        **Input Summaries:**
                                        
                                        *   **Renewable Energy:**
                                            {renewable_energy_result}
                                        
                                        *   **Electric Vehicles:**
                                            {ev_technology_result}
                                        
                                        *   **Carbon Capture:**
                                            {carbon_capture_result}
                                        
                                        **Output Format:**
                                        
                                        ## Summary of Recent Sustainable Technology Advancements
                                        
                                        ### Renewable Energy Findings
                                        (Based on RenewableEnergyResearcher's findings)
                                        [Synthesize and elaborate *only* on the renewable energy input summary provided above.]
                                        
                                        ### Electric Vehicle Findings
                                        (Based on EVResearcher's findings)
                                        [Synthesize and elaborate *only* on the EV input summary provided above.]
                                        
                                        ### Carbon Capture Findings
                                        (Based on CarbonCaptureResearcher's findings)
                                        [Synthesize and elaborate *only* on the carbon capture input summary provided above.]
                                        
                                        ### Overall Conclusion
                                        [Provide a brief (1-2 sentence) concluding statement that connects *only* the findings presented above.]
                                        
                                        Output *only* the structured report following this format. Do not include introductory or concluding phrases outside this structure, and strictly adhere to using only the provided input summary content.
                                        """)
                        .description(
                                "Combines research findings from parallel agents into a structured, cited report, strictly grounded on provided inputs.")
                        // No tools needed for merging
                        // No output_key needed here, as its direct response is the final output of the sequence
                        .build();

        SequentialAgent sequentialPipelineAgent =
                SequentialAgent.builder()
                        .name("ResearchAndSynthesisPipeline")
                        // Run parallel research first, then merge
                        .subAgents(parallelResearchAgent, mergerAgent)
                        .description("Coordinates parallel research and synthesizes the results.")
                        .build();
        InMemoryRunner runner = new InMemoryRunner(sequentialPipelineAgent, APP_NAME);
        Session session = runner.sessionService().createSession(APP_NAME, USER_ID).blockingGet();

        Content userMessage = Content.fromParts(Part.fromText("Research the latest advancements in sustainable technology and compile the report."));

        Flowable<Event> eventFlowable = runner.runAsync(USER_ID, session.id(), userMessage);
        eventFlowable.blockingForEach(event -> {
            // 打印所有事件，方便观察并行子代理的执行过程
            System.out.println("[Event] type=" + event.invocationId()
                    + ", agent=" + event.id()
                    + ", final=" + event.finalResponse());
            if (event.finalResponse()) {
                System.out.println("===== 最终汇总报告 =====");
                System.out.println(event.stringifyContent());
            }
        });


        // 并行子代理的结果在 state 里，可以从会话中读取确认
        Session updatedSession =
                runner.sessionService().getSession(APP_NAME, USER_ID, session.id(), java.util.Optional.empty()).blockingGet();
        Map<String, Object> state = updatedSession.state();
        System.out.println("===== Session State =====");
        System.out.println("renewable_energy_result = " + state.get("renewable_energy_result"));
        System.out.println("ev_technology_result     = " + state.get("ev_technology_result"));
        System.out.println("carbon_capture_result    = " + state.get("carbon_capture_result"));

    }
}
