package cn.csl.test.domain.agent;

import cn.csl.domain.agent.service.armory.matter.rag.RagVectorStoreResolver;
import cn.csl.domain.rag.model.valobj.RagSearchQueryVO;
import cn.csl.domain.rag.model.valobj.RagSearchResultVO;
import cn.csl.domain.rag.model.valobj.RagVectorDocumentVO;
import cn.csl.domain.rag.service.impl.RagVectorServiceImpl;
import cn.csl.types.exception.AgentException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证 RAG 向量读写服务。
 *
 * @Author 陈世流
 */
class RagVectorServiceImplTest {

    private VectorStore vectorStore;
    private RagVectorServiceImpl service;

    @BeforeEach
    void setUp() {
        vectorStore = mock(VectorStore.class);
        RagVectorStoreResolver resolver = mock(RagVectorStoreResolver.class);
        when(resolver.resolve(anyString())).thenReturn(vectorStore);
        service = new RagVectorServiceImpl(resolver);
    }

    @Test
    @DisplayName("upsert：未传 ID 时生成 UUID，并补齐 kb_id/doc_id/content_hash 元数据")
    void upsertShouldGenerateIdAndMetadata() {
        RagVectorDocumentVO document = RagVectorDocumentVO.builder()
                .content("差旅报销流程：先提交申请。")
                .kbId("kb-1")
                .docId("doc-1")
                .build();

        RagVectorDocumentVO result = service.upsert("agentKnowledgeVectorStore", document);

        assertThat(UUID.fromString(result.getId())).isNotNull();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Document>> captor = ArgumentCaptor.forClass(List.class);
        verify(vectorStore).add(captor.capture());
        Document saved = captor.getValue().get(0);
        assertThat(saved.getId()).isEqualTo(result.getId());
        assertThat(saved.getMetadata())
                .containsEntry("kb_id", "kb-1")
                .containsEntry("doc_id", "doc-1");
        assertThat(String.valueOf(saved.getMetadata().get("content_hash"))).hasSize(64);
    }

    @Test
    @DisplayName("upsert：非法 UUID 直接报错")
    void upsertShouldRejectInvalidId() {
        RagVectorDocumentVO document = RagVectorDocumentVO.builder()
                .id("not-a-uuid")
                .content("hello")
                .build();

        assertThatThrownBy(() -> service.upsert(null, document))
                .isInstanceOf(AgentException.class)
                .hasMessageContaining("UUID");
    }

    @Test
    @DisplayName("search：映射分数与元数据，并传递 topK/阈值/过滤条件")
    void searchShouldMapResultAndFilters() {
        Document document = Document.builder()
                .id(UUID.randomUUID().toString())
                .text("报销流程")
                .metadata(Map.of("source", "hr/expense.md"))
                .score(0.82)
                .build();
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of(document));

        List<RagSearchResultVO> results = service.search(null, RagSearchQueryVO.builder()
                .query("怎么报销")
                .topK(3)
                .similarityThreshold(0.6)
                .docId("doc-1")
                .build());

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getScore()).isEqualTo(0.82);
        assertThat(results.get(0).getMetadata()).containsEntry("source", "hr/expense.md");

        ArgumentCaptor<SearchRequest> captor = ArgumentCaptor.forClass(SearchRequest.class);
        verify(vectorStore).similaritySearch(captor.capture());
        assertThat(captor.getValue().getTopK()).isEqualTo(3);
        assertThat(captor.getValue().getSimilarityThreshold()).isEqualTo(0.6);
        assertThat(captor.getValue().getFilterExpression()).isNotNull();
        assertThat(captor.getValue().getFilterExpression().toString()).contains("doc_id");
    }

    @Test
    @DisplayName("delete_by_filter：构建元数据过滤并执行删除")
    void deleteByFilterShouldDeleteWithFilter() {
        service.deleteByFilter(null, "kb-1", "doc-1", null, null);

        ArgumentCaptor<Filter.Expression> captor = ArgumentCaptor.forClass(Filter.Expression.class);
        verify(vectorStore).delete(captor.capture());
        assertThat(captor.getValue().toString()).contains("kb_id").contains("doc_id");
    }

    @Test
    @DisplayName("delete_by_filter：没有任何条件时拒绝执行，避免误删全表")
    void deleteByFilterShouldRequireCondition() {
        assertThatThrownBy(() -> service.deleteByFilter(null, null, null, null, null))
                .isInstanceOf(AgentException.class)
                .hasMessageContaining("至少");
    }

    @Test
    @DisplayName("batch_upsert：超过单次上限直接报错")
    void batchUpsertShouldLimitBatchSize() {
        List<RagVectorDocumentVO> documents = java.util.stream.IntStream.range(0, 201)
                .mapToObj(i -> RagVectorDocumentVO.builder().content("text " + i).build())
                .toList();

        assertThatThrownBy(() -> service.batchUpsert(null, documents))
                .isInstanceOf(AgentException.class)
                .hasMessageContaining("200");
    }
}
