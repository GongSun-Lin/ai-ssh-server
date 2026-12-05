package cn.csl.infrastructure.dao.po;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话列表查询投影（不是表实体）。
 */
@Data
public class AdkSessionSummaryPO {
    private String sessionId;
    private String title;
    private Long lastUpdateTimeMs;
    private LocalDateTime createTime;
    private Long eventCount;
    private String firstUserMessage;
    private String lastMessage;
}
