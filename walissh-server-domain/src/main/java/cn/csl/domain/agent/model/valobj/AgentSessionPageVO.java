package cn.csl.domain.agent.model.valobj;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 历史会话分页结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentSessionPageVO {
    private long total;
    private int page;
    private int pageSize;
    private List<AgentSessionSummaryVO> records;
}
