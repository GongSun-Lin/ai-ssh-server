package cn.csl.domain.agent.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 历史会话列表项。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentSessionSummaryVO {
    private String sessionId;
    private String title;
    private LocalDateTime createTime;
    private LocalDateTime lastUpdateTime;
    private long eventCount;
    private String firstUserMessage;
    private String lastMessage;
}
