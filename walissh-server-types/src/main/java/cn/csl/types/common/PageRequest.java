package cn.csl.types.common;


import cn.csl.types.constant.CommonConstant;
import cn.csl.types.enums.common.ResponseCode;
import cn.csl.types.exception.ThrowUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 分页请求
 *
 */
@Data
@Schema(description = "分页请求")
public class PageRequest {

    /**
     * 当前页号
     */
    @Schema(description = "当前页号")
    private int current = 1;

    /**
     * 页面大小
     */
    @Schema(description = "页面大小")
    private int pageSize = 10;

    /**
     * 排序字段
     */
    @Schema(description = "排序字段")
    private String sortField;

    /**
     * 排序顺序（默认升序）
     */
    @Schema(description = "排序顺序（默认升序）")
    private String sortOrder = CommonConstant.SORT_ORDER_ASC;

    /**
     * 检查是否为爬虫检测
     */
    public void checkCrawlerDetect() {
        checkCrawlerDetect(10);
    }

    /**
     * 检查是否为爬虫检测
     *
     * @param crawlerDetectSize 爬虫检测阈值
     */
    public void checkCrawlerDetect(int crawlerDetectSize) {
        checkCrawlerDetect(crawlerDetectSize, ResponseCode.CRAWLER_DETECT_ERROR);
    }

    /**
     * 检查是否为爬虫检测
     *
     * @param crawlerDetectSize 爬虫检测阈值
     * @param responseCode         错误码
     */
    public void checkCrawlerDetect(int crawlerDetectSize, ResponseCode responseCode) {
        checkCrawlerDetect(crawlerDetectSize, responseCode.getCode(), responseCode.getMessage());
    }

    /**
     * 检查是否为爬虫检测
     *
     * @param crawlerDetectSize 爬虫检测阈值
     * @param message           提示信息
     */
    public void checkCrawlerDetect(int crawlerDetectSize, String message) {
        checkCrawlerDetect(crawlerDetectSize, ResponseCode.CRAWLER_DETECT_ERROR.getCode(), message);
    }

    /**
     * 检查是否为爬虫检测
     *
     * @param message 提示信息
     */
    public void checkCrawlerDetect(String message) {
        checkCrawlerDetect(10, message);
    }

    /**
     * 检查是否为爬虫检测
     *
     * @param crawlerDetectSize 爬虫检测阈值
     * @param code              错误码
     * @param message           提示信息
     */
    public void checkCrawlerDetect(int crawlerDetectSize, int code, String message) {
        ThrowUtils.throwIf(pageSize > crawlerDetectSize, code, message);
    }
}
