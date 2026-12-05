package cn.csl.domain.agent.service.armory.matter.rag;

import cn.csl.domain.agent.model.valobj.AiAgentConfigTableVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * RAG 检索执行器：负责向量检索与结果格式化。
 *
 * <p>工具模式与预检索模式共用同一套检索逻辑，保证两种模式召回结果一致。</p>
 *
 * @Author 陈世流
 */
@Slf4j
@Service
public class RagRetriever {

    private static final int DEFAULT_TOP_K = 5;
    private static final int DEFAULT_MAX_CONTENT_LENGTH = 4000;

    /**
     * 使用主配置执行相似度检索（TOOL / ALWAYS / HYBRID 的预检索）。
     *
     * @param vectorStore 向量库
     * @param rag         RAG 配置
     * @param query       检索问题
     * @return 命中的文档；未命中返回空列表
     */
    public List<Document> search(VectorStore vectorStore,
                                 AiAgentConfigTableVO.Module.ChatModel.Rag rag,
                                 String query) {
        return search(vectorStore, rag.getVectorStoreName(), query,
                rag.getTopK(), rag.getSimilarityThreshold());
    }

    /**
     * 使用指定的 topK 与阈值执行相似度检索（HYBRID 的补充检索使用）。
     *
     * @param vectorStore        向量库
     * @param storeName          向量库名称（仅用于日志）
     * @param query              检索问题
     * @param topK               返回条数，小于等于 0 时使用默认值
     * @param similarityThreshold 相似度阈值
     * @return 命中的文档；未命中返回空列表
     */
    public List<Document> search(VectorStore vectorStore,
                                 String storeName,
                                 String query,
                                 int topK,
                                 double similarityThreshold) {
        if (StringUtils.isBlank(query)) {
            return List.of();
        }
        int effectiveTopK = topK > 0 ? topK : DEFAULT_TOP_K;
        SearchRequest request = SearchRequest.builder()
                .query(query)
                .topK(effectiveTopK)
                .similarityThreshold(similarityThreshold)
                .build();

        List<Document> documents = vectorStore.similaritySearch(request);
        if (CollectionUtils.isEmpty(documents)) {
            return List.of();
        }
        log.debug("RAG 检索完成: store={}, topK={}, threshold={}, hits={}",
                storeName, effectiveTopK, similarityThreshold, documents.size());
        return documents;
    }

    /**
     * 把检索结果格式化为模型可读的文本。
     *
     * @param documents        命中的文档
     * @param maxContentLength 最大字符数，小于等于 0 时使用默认值
     * @return 格式化文本；未命中返回空串
     */
    public String format(List<Document> documents, int maxContentLength) {
        if (documents == null || documents.isEmpty()) {
            return "";
        }
        int limit = maxContentLength > 0 ? maxContentLength : DEFAULT_MAX_CONTENT_LENGTH;

        StringBuilder result = new StringBuilder();
        for (int i = 0; i < documents.size(); i++) {
            Document document = documents.get(i);
            result.append("【片段 ").append(i + 1).append("】");

            String source = resolveSource(document);
            if (StringUtils.isNotBlank(source)) {
                result.append(" source=").append(source);
            }
            Double score = document.getScore();
            if (score != null) {
                result.append(" score=").append(String.format(Locale.ROOT, "%.4f", score));
            }

            result.append('\n')
                    .append(StringUtils.defaultString(document.getText()))
                    .append("\n\n");

            if (result.length() >= limit) {
                break;
            }
        }

        if (result.length() > limit) {
            return result.substring(0, limit) + "\n...(知识库内容已截断)";
        }
        return result.toString();
    }

    /**
     * 从元数据中挑选一个可展示的来源字段。
     */
    private String resolveSource(Document document) {
        Map<String, Object> metadata = document.getMetadata();
        if (MapUtils.isEmpty(metadata)) {
            return "";
        }
        for (String key : List.of("source", "file_name", "filename", "title", "url")) {
            Object value = metadata.get(key);
            if (value != null && StringUtils.isNotBlank(String.valueOf(value))) {
                return String.valueOf(value);
            }
        }
        return "";
    }
}
