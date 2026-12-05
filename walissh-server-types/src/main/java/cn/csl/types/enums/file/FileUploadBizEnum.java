package cn.csl.types.enums.file;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonValue;
import cn.csl.types.common.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 文件上传业务类型枚举
 *
 */
@Getter
@RequiredArgsConstructor
public enum FileUploadBizEnum implements BaseEnum<String> {

    USER_AVATAR("用户头像", "user_avatar"),
    AGENT_CHAT("智能体对话文件", "agent_chat");

    private final String text;
    @JsonValue // 返回json时使用
    @EnumValue
    private final String value;
}
