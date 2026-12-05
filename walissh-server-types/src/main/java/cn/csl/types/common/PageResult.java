package cn.csl.types.common;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 分页结果对象。
 */
@Data
@Builder
public class PageResult<T> {

    /**
     * 记录列表
     */
    private List<T> records;

    /**
     * 总记录数
     */
    private long total;

    /**
     * 每页大小
     */
    private long size;

    /**
     * 当前页码
     */
    private long current;

    /**
     * 总页数
     */
    private long pages;
}
