package cn.csl.domain.agent.model.valobj.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * RAG 平台级配置。
 *
 * <p>向量库是跨会话、跨智能体复用的重对象，因此不放在 each agent 的 YAML 中，
 * 而是由平台级 {@code ai.rag.*} 配置统一创建为 Spring Bean；
 * 智能体配置只需要通过 {@code chat-model.rag.vector-store-name} 引用 Bean 名称。</p>
 *
 * @Author 陈世流
 */
@Data
@ConfigurationProperties(prefix = "ai.rag")
public class RagProperties {

    /**
     * 是否启用 RAG 平台级装配（创建 EmbeddingModel 与 VectorStore Bean）
     */
    private boolean enable = false;

    /**
     * Embedding 模型配置
     */
    private Embedding embedding = new Embedding();

    /**
     * PgVector 配置
     */
    private PgVector pgvector = new PgVector();

    /**
     * Embedding 模型配置。
     *
     * <p>注意：Chat 模型使用的 DeepSeek 接口不提供 /v1/embeddings，
     * 这里必须配置一个支持 embeddings 的 OpenAI 兼容服务。</p>
     */
    @Data
    public static class Embedding {
        /**
         * OpenAI 兼容接口地址，例如 https://dashscope.aliyuncs.com/compatible-mode/v1
         */
        private String baseUrl;
        /**
         * API Key
         */
        private String apiKey;
        /**
         * Embedding 模型名称，例如 text-embedding-v4、text-embedding-3-small
         */
        private String model = "text-embedding-v4";
        /**
         * 向量维度；必须与 pgvector 表的 vector 维度一致
         */
        private Integer dimensions = 1024;
    }

    /**
     * PgVector 配置
     */
    @Data
    public static class PgVector {
        /**
         * PostgreSQL 连接地址，例如 jdbc:postgresql://localhost:5432/ai_agent_rag
         */
        private String url;
        /**
         * 用户名
         */
        private String username;
        /**
         * 密码
         */
        private String password;
        /**
         * 向量表名
         */
        private String tableName = "ai_agent_knowledge";
        /**
         * schema 名称
         */
        private String schemaName = "public";
        /**
         * 距离算法：EUCLIDEAN_DISTANCE / NEGATIVE_INNER_PRODUCT / COSINE_DISTANCE
         */
        private String distanceType = "COSINE_DISTANCE";
        /**
         * 是否自动建表并创建 pgvector 扩展；生产环境建议由 DBA 预先初始化
         */
        private boolean initializeSchema = true;
        /**
         * 单批写入的最大文档数
         */
        private int maxDocumentBatchSize = 10000;
        /**
         * 向量检索的 JDBC 查询超时时间（秒），小于等于 0 表示不限制
         */
        private int queryTimeout = 3;
    }
}
