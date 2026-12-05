package cn.csl.test.domain.agent;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import cn.csl.domain.agent.model.valobj.enums.RagMode;
import cn.csl.domain.agent.service.armory.matter.rag.RagRetrievalContext;
import cn.csl.domain.agent.service.armory.matter.rag.RagRetriever;
import cn.csl.domain.agent.service.armory.matter.rag.RagSupplementTool;
import com.google.adk.tools.ToolContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 验证 HYBRID 补充检索工具的缓存复用、额度限制与检索参数。
 *
 * @Author 陈世流
 */
class RagSupplementToolTest {

    private RagSupplementTool tool;
    private VectorStore vectorStore;
    private RagRetrievalContext retrievalContext;

    @BeforeEach
    void setUp() {
        AiAgentConfigTableVO.Module.ChatModel.Rag rag = new AiAgentConfigTableVO.Module.ChatModel.Rag();
        rag.setMode(RagMode.HYBRID);
        rag.setVectorStoreName("agentKnowledgeVectorStore");
        rag.setSimilarityThreshold(0.6);
        rag.setSupplementTopK(8);
        rag.setSupplementSimilarityThreshold(-1);
        rag.setMaxSupplementCalls(1);
        rag.setMaxContentLength(4000);

        vectorStore = mock(VectorStore.class);
        retrievalContext = new RagRetrievalContext();
        tool = new RagSupplementTool(rag, vectorStore, new RagRetriever(), retrievalContext);
    }

    @Test
    @DisplayName("工具声明应存在，并使用独立的补充检索工具名")
    void shouldExposeDeclaration() {
        assertThat(tool.name()).isEqualTo("search_knowledge_base_more");
        assertThat(tool.declaration()).isPresent();
        assertThat(tool.declaration().get().name()).contains("search_knowledge_base_more");
    }

    @Test
    @DisplayName("与预检索相同的 query：不再查库，直接提示使用已有上下文")
    void shouldReusePreRetrievalForSameQuery() {
        retrievalContext.state("inv-1").putPreRetrieval("onlyAgent", "怎么报销", "预检索内容");

        Map<String, Object> result = tool.runAsync(
                Map.of("query", "怎么报销"), toolContext("inv-1", "onlyAgent")).blockingGet();

        assertThat(result.get("result").toString()).contains("与预检索内容相同");
        verifyNoInteractions(vectorStore);
    }

    @Test
    @DisplayName("超过补充检索次数：拒绝继续检索")
    void shouldRejectWhenBudgetExhausted() {
        tool.runAsync(Map.of("query", "第一个补充问题"), toolContext("inv-1", "onlyAgent")).blockingGet();

        Map<String, Object> result = tool.runAsync(
                Map.of("query", "第二个补充问题"), toolContext("inv-1", "onlyAgent")).blockingGet();

        assertThat(result.get("result").toString()).contains("补充检索次数已用完");
    }

    @Test
    @DisplayName("正常补充检索：使用 supplementTopK，并复用主阈值")
    void shouldSearchWithSupplementTopKAndMainThreshold() {
        Document document = new Document("报销流程：先提交申请，再由主管审批。",
                Map.of("source", "hr/expense.md"));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(document));

        Map<String, Object> result = tool.runAsync(
                Map.of("query", "报销怎么走"), toolContext("inv-1", "onlyAgent")).blockingGet();

        assertThat(result.get("result").toString())
                .contains("报销流程")
                .contains("source=hr/expense.md");

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(captor.capture());
        assertThat(captor.getValue().getTopK()).isEqualTo(8);
        assertThat(captor.getValue().getSimilarityThreshold()).isEqualTo(0.6);
    }

    private static ToolContext toolContext(String invocationId, String agentName) {
        ToolContext context = mock(ToolContext.class);
        when(context.invocationId()).thenReturn(invocationId);
        when(context.agentName()).thenReturn(agentName);
        return context;
    }
}
