package cn.csl.api.dto.request.terminal;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.deser.jdk.StringDeserializer;

/**
 * 终端写入请求（原始输入，逐字节发送到 Shell）
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TerminalWriteRequestDTO {

    /** 终端会话ID */
    private String sessionId;

    /**
     * 输入内容（原始按键数据）。
     * <p>全局字符串反序列化会 trim 首尾空白，这里恢复默认 String 反序列化，
     * 否则 Enter 的 CR/LF 会被去掉，Shell 收不到换行。</p>
     */
    @JsonDeserialize(using = StringDeserializer.class)
    private String input;

}
