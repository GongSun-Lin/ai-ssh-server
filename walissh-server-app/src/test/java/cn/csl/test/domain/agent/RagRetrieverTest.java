package cn.csl.test.domain.agent;

import cn.csl.domain.agent.service.armory.matter.rag.RagRetriever;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证 RAG 检索结果格式化的基本行为。
 *
 * @Author 陈世流
 */
class RagRetrieverTest {

    private final RagRetriever ragRetriever = new RagRetriever();

    @Test
    @DisplayName("命中文档：格式化结果应包含正文与来源")
    void shouldFormatDocumentWithSource() {
        Document document = new Document("报销流程如下：先提交申请，再由主管审批。",
                Map.of("source", "hr/expense.md"));

        String result = ragRetriever.format(List.of(document), 4000);

        assertThat(result)
                .contains("报销流程如下")
                .contains("source=hr/expense.md");
    }

    @Test
    @DisplayName("未命中：返回空串，由调用方决定是否提示模型")
    void shouldReturnEmptyWhenNoDocuments() {
        assertThat(ragRetriever.format(List.of(), 4000)).isEmpty();
        assertThat(ragRetriever.format(null, 4000)).isEmpty();
    }

    @Test
    @DisplayName("超过 maxContentLength：应截断并追加提示")
    void shouldTruncateWhenExceedMaxContentLength() {
        Document document = new Document("0123456789", Map.of());

        String result = ragRetriever.format(List.of(document), 10);

        assertThat(result).contains("已截断");
    }
}
