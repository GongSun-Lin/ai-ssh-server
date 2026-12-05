package cn.csl.config;

import cn.csl.domain.agent.model.valobj.properties.RagProperties;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.Locale;

/**
 * RAG 平台级装配：Embedding 模型 + PgVector 向量库。
 *
 * <p>只有 {@code ai.rag.enable=true} 时才创建 Bean。向量库是单例重对象，
 * 所有会话和智能体通过 Bean 名称复用，禁止按会话重建。</p>
 *
 * <p>注意：这里使用独立的 PostgreSQL 连接，不复用业务 MySQL 的 DataSource。
 * 第一版使用 {@link DriverManagerDataSource}（无连接池），生产环境建议替换为
 * HikariCP/Druid 等连接池。</p>
 *
 * @Author 陈世流
 */
@Slf4j
@Configuration
@ConditionalOnProperty(prefix = "ai.rag", name = "enable", havingValue = "true")
public class RagVectorStoreConfig {

    /**
     * 默认向量库 Bean 名称；智能体 YAML 中的 {@code rag.vector-store-name} 与之对应
     */
    public static final String VECTOR_STORE_BEAN_NAME = "agentKnowledgeVectorStore";

    private static final int DEFAULT_EMBEDDING_DIMENSIONS = 1024;

    /**
     * OpenAI 兼容的 Embedding 模型。
     */
    @Bean
    public OpenAiEmbeddingModel ragEmbeddingModel(RagProperties properties) {
        RagProperties.Embedding embedding = properties.getEmbedding();
        if (StringUtils.isAnyBlank(embedding.getBaseUrl(), embedding.getApiKey(), embedding.getModel())) {
            throw new IllegalStateException(
                    "RAG 已启用，但 ai.rag.embedding.base-url/api-key/model 配置不完整");
        }

        ClientOptions clientOptions = ClientOptions.builder()
                .baseUrl(StringUtils.removeEnd(embedding.getBaseUrl(), "/"))
                .apiKey(embedding.getApiKey())
                .httpClient(SpringAiOpenAiHttpClient.builder().build())
                .build();
        OpenAIClient openAiClient = new OpenAIClientImpl(clientOptions);

        OpenAiEmbeddingModel embeddingModel = OpenAiEmbeddingModel.builder()
                .openAiClient(openAiClient)
                .options(OpenAiEmbeddingOptions.builder()
                        .model(embedding.getModel())
                        .dimensions(resolveDimensions(embedding))
                        .build())
                .build();

        log.info("RAG Embedding 模型初始化: baseUrl={}, model={}, dimensions={}",
                embedding.getBaseUrl(), embedding.getModel(), resolveDimensions(embedding));
        return embeddingModel;
    }

    /**
     * PgVector 向量库。
     *
     * <p>首次启动时 {@code initialize-schema=true} 会自动创建 vector 扩展和向量表，
     * 需要数据库账号具备相应权限。</p>
     */
    @Bean(VECTOR_STORE_BEAN_NAME)
    public VectorStore agentKnowledgeVectorStore(RagProperties properties,
                                                 OpenAiEmbeddingModel ragEmbeddingModel) {
        RagProperties.PgVector pgvector = properties.getPgvector();
        if (StringUtils.isBlank(pgvector.getUrl())) {
            throw new IllegalStateException("RAG 已启用，但 ai.rag.pgvector.url 未配置");
        }

        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(pgvector.getUrl());
        dataSource.setUsername(pgvector.getUsername());
        dataSource.setPassword(pgvector.getPassword());

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        if (pgvector.getQueryTimeout() > 0) {
            jdbcTemplate.setQueryTimeout(pgvector.getQueryTimeout());
        }

        PgVectorStore vectorStore = PgVectorStore.builder(jdbcTemplate, ragEmbeddingModel)
                .schemaName(pgvector.getSchemaName())
                .vectorTableName(pgvector.getTableName())
                .dimensions(resolveDimensions(properties.getEmbedding()))
                .distanceType(PgVectorStore.PgDistanceType.valueOf(
                        StringUtils.defaultIfBlank(pgvector.getDistanceType(), "COSINE_DISTANCE")
                                .toUpperCase(Locale.ROOT)))
                .initializeSchema(pgvector.isInitializeSchema())
                .maxDocumentBatchSize(pgvector.getMaxDocumentBatchSize())
                .build();

        log.info("RAG PgVector 初始化: url={}, schema={}, table={}, dimensions={}, initializeSchema={}",
                pgvector.getUrl(), pgvector.getSchemaName(), pgvector.getTableName(),
                resolveDimensions(properties.getEmbedding()), pgvector.isInitializeSchema());
        return vectorStore;
    }

    private static int resolveDimensions(RagProperties.Embedding embedding) {
        Integer dimensions = embedding.getDimensions();
        return dimensions == null || dimensions <= 0 ? DEFAULT_EMBEDDING_DIMENSIONS : dimensions;
    }
}
