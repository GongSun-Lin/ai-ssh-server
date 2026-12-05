package cn.csl.test.domain.agent;

import cn.csl.domain.agent.model.valobj.properties.RagProperties;
import cn.csl.domain.agent.service.armory.matter.rag.RagVectorStoreResolver;
import cn.csl.domain.common.model.valobj.FileUploadCmd;
import cn.csl.domain.common.service.FileService;
import cn.csl.domain.rag.model.entity.RagIngestCommand;
import cn.csl.domain.rag.model.entity.RagPreviewCommand;
import cn.csl.domain.rag.model.valobj.RagChunkPreviewVO;
import cn.csl.domain.rag.model.valobj.RagIngestJobVO;
import cn.csl.domain.rag.model.valobj.RagIngestResultVO;
import cn.csl.domain.rag.service.RagIngestJobRegistry;
import cn.csl.domain.rag.service.impl.RagIngestionServiceImpl;
import cn.csl.types.enums.rag.RagIngestJobStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证文档切块预览与异步入库。
 *
 * @Author 陈世流
 */
class RagIngestionServiceTest {

    private static final String TEXT = ("差旅报销流程：员工需在费用发生后 30 天内提交报销单，"
            + "并上传发票和行程单。直属主管审批后，财务复核并打款。"
            + "年假制度：入职满一年享有五天年假，需提前三个工作日申请。"
            + "远程办公需要使用公司 VPN，账号为工号，首次登录需绑定 MFA。").repeat(8);

    @Test
    @DisplayName("preview：解析文本并返回切块预览")
    void previewShouldSplitText() {
        RagProperties properties = ragProperties();
        RagIngestionServiceImpl service = new RagIngestionServiceImpl(
                null, properties, new RagIngestJobRegistry(), null, null);

        RagChunkPreviewVO preview = service.preview(RagPreviewCommand.builder()
                .originalFilename("handbook.txt")
                .contentType("text/plain")
                .bytes(TEXT.getBytes(StandardCharsets.UTF_8))
                .chunkSize(80)
                .chunkOverlap(10)
                .minChunkSizeChars(10)
                .build());

        assertThat(preview.getFileName()).isEqualTo("handbook.txt");
        assertThat(preview.getTotalChunks()).isGreaterThan(1);
        assertThat(preview.getChunks()).isNotEmpty();
        assertThat(preview.getChunks().get(0).getContent()).contains("差旅报销流程");
        assertThat(preview.getChunks().size()).isLessThanOrEqualTo(properties.getIngestion().getPreviewMaxChunks());
    }

    @Test
    @DisplayName("ingest：异步解析、切块、批量写入并记录任务状态")
    void ingestShouldRunAsyncAndWriteVectors() throws Exception {
        RagProperties properties = ragProperties();
        VectorStore vectorStore = mock(VectorStore.class);
        RagVectorStoreResolver resolver = mock(RagVectorStoreResolver.class);
        when(resolver.resolve(anyString())).thenReturn(vectorStore);

        FileService fileService = mock(FileService.class);
        when(fileService.uploadFile(any(FileUploadCmd.class))).thenReturn("https://cos.example.com/rag/handbook.txt");

        RagIngestJobRegistry registry = new RagIngestJobRegistry();
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                1, 1, 0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>());
        RagIngestionServiceImpl service = new RagIngestionServiceImpl(
                resolver, properties, registry, fileService, executor);

        try {
            RagIngestResultVO result = service.ingest(RagIngestCommand.builder()
                    .kbId("kb-test")
                    .docId("doc-test-1")
                    .userId(1L)
                    .originalFilename("handbook.txt")
                    .contentType("text/plain")
                    .bytes(TEXT.getBytes(StandardCharsets.UTF_8))
                    .chunkSize(80)
                    .chunkOverlap(10)
                    .minChunkSizeChars(10)
                    .embedBatchSize(2)
                    .build());

            RagIngestJobVO job = awaitJob(registry, result.getJobId());
            assertThat(job.getStatus()).isEqualTo(RagIngestJobStatus.SUCCESS);
            assertThat(job.getTotalChunks()).isGreaterThan(0);
            assertThat(job.getProcessedChunks()).isEqualTo(job.getTotalChunks());

            verify(vectorStore).delete(any(Filter.Expression.class));
            ArgumentCaptor<List<Document>> captor = ArgumentCaptor.forClass(List.class);
            verify(vectorStore, timeout(3000).atLeastOnce()).add(captor.capture());

            Document first = captor.getAllValues().stream()
                    .flatMap(List::stream)
                    .findFirst()
                    .orElseThrow();
            assertThat(first.getMetadata())
                    .containsEntry("kb_id", "kb-test")
                    .containsEntry("doc_id", "doc-test-1")
                    .containsEntry("source", "https://cos.example.com/rag/handbook.txt");
            assertThat(String.valueOf(first.getMetadata().get("content_hash"))).hasSize(64);
        } finally {
            executor.shutdownNow();
        }
    }

    private RagIngestJobVO awaitJob(RagIngestJobRegistry registry, String jobId) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < deadline) {
            RagIngestJobVO job = registry.status(jobId);
            if (job.getStatus() != RagIngestJobStatus.PENDING
                    && job.getStatus() != RagIngestJobStatus.RUNNING) {
                return job;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("入库任务未在 5 秒内完成: " + registry.status(jobId));
    }

    private RagProperties ragProperties() {
        RagProperties properties = new RagProperties();
        properties.getIngestion().setChunkSize(80);
        properties.getIngestion().setChunkOverlap(10);
        properties.getIngestion().setMinChunkSizeChars(10);
        properties.getIngestion().setEmbedBatchSize(2);
        properties.getIngestion().setMaxChunks(1000);
        properties.getIngestion().setPreviewMaxChunks(5);
        properties.getIngestion().setAllowedExtensions(List.of("txt", "md", "pdf"));
        return properties;
    }
}
