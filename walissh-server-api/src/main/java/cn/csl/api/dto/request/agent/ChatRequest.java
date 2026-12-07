package cn.csl.api.dto.request.agent;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 创建对话请求
 */
@Data
@Schema(description = "创建对话请求")
public class ChatRequest {
    /**
     * 智能体 ID
     */
    @Schema(description = "智能体 ID")
    private String agentId;
    /**
     * 会话 ID
     */
    @Schema(description = "会话 ID")
    private String sessionId;
    /**
     * 消息
     */
    @Schema(description = "消息")
    private String message;

    /**
     * SSH 终端会话 ID（用于智能体执行命令）
     * 如果未指定，系统将尝试从会话绑定中获取
     */
    private String terminalSessionId;

    /**
     * 文件列表（先调用 /file/upload 上传，再携带返回地址发起对话）
     */
    @Size(max = 5, message = "一次最多上传 5 个文件")
    @Schema(description = "文件列表，先调用 /file/upload 上传后传入返回地址")
    private List<@Valid FileInput> files;

    /**
     * 文件输入
     */
    @Data
    @Schema(description = "文件输入")
    public static class FileInput {
        /**
         * 文件地址
         */
        @NotBlank(message = "文件地址不能为空")
        @Schema(description = "文件地址")
        private String fileUri;
        /**
         * MIME 类型
         */
        @NotBlank(message = "MIME 类型不能为空")
        @Schema(description = "MIME 类型，如 image/png、application/pdf")
        private String mimeType;
    }
}
