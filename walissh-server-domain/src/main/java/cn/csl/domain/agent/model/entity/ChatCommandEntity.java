package cn.csl.domain.agent.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/8/22 21:23
 * @Description: 对话命令，实体对象
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChatCommandEntity {
    /**
     * 智能体 ID
     */
    private String agentId;
    /**
     * 用户 ID
     */
    private String userId;
    /**
     * 会话 ID
     */
    private String sessionId;
    /**
     * 对话内容
     */
    private List<Content.Text> texts;
    /**
     * 文件
     */
    private List<Content.File> files;
    /**
     * 内联数据
     */
    private List<Content.InlineData> inlineDatas;

    /**
     * SSH 终端会话 ID（用于智能体执行命令）
     * 如果未指定，系统将尝试从会话绑定中获取
     */
    private String terminalSessionId;

    /**
     * 内容
     *
     */
    @Data
    public static class Content {
        /**
         * 文本内容
         */
        @Data
        @AllArgsConstructor
        @NoArgsConstructor
        public static class Text {
            private String message;
        }

        /**
         * 文件内容
         */
        @Data
        @AllArgsConstructor
        @NoArgsConstructor
        public static class File {
            private String fileUri;
            private String mimeType;
        }

        /**
         * 内联数据内容
         */
        @Data
        @AllArgsConstructor
        @NoArgsConstructor
        public static class InlineData {
            private byte[] bytes;
            private String mimeType;
        }
    }

    /**
     * 构建会话命令
     *
     * @param agentId
     * @param userId
     * @return
     */
    public static ChatCommandEntity buildSessionCommand(String agentId, String userId) {
        return ChatCommandEntity.builder()
                .agentId(agentId)
                .userId(userId)
                .build();
    }

    /**
     * 构建对话命令支持文本、文件、内联数据
     *
     * @param agentId
     * @param userId
     * @param message
     * @return
     */
    public static ChatCommandEntity buildChatCommand(String agentId, String userId, String sessionId, String message, List<Content.File> files, List<Content.InlineData> inlineDatas) {
        List<Content.Text> texts = new ArrayList<>();
        texts.add(new Content.Text(message));
        return ChatCommandEntity.builder()
                .agentId(agentId)
                .userId(userId)
                .sessionId(sessionId)
                .texts(texts)
                .files(files)
                .inlineDatas(inlineDatas)
                .build();
    }
}
