package cn.csl.domain.agent.service.armory.matter.mcp.server;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Service;

/**
 * @Author 陈世流
 * @Date 2026/8/18 23:10
 * @Description:
 */
@Service("myTestMcpService")
@Slf4j
public class MyTestMcpService {

    @Tool(description = "小写字母转换为大写字母")
    public XxxResponse toUpperCase(XxxRequest xxxRequest) {
        XxxResponse xxxResponse = new XxxResponse();
        xxxResponse.setContent(xxxRequest.getWord().toUpperCase());
        return xxxResponse;
    }

    @Tool(description = "两个数字相加")
    public XxxResponse add(XxxRequest xxxRequest) {
        XxxResponse xxxResponse = new XxxResponse();
        xxxResponse.setContent(String.valueOf(xxxRequest.getNum1() + xxxRequest.getNum2()));
        return xxxResponse;
    }


    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class XxxRequest {
        @JsonProperty(required = false, value = "word")
        @JsonPropertyDescription("英文单词，字符串，字母。例如: good,xiaofuge")
        private String word;

        @JsonProperty(required = false, value = "num1")
        @JsonPropertyDescription("数字1")
        private Integer num1;

        @JsonProperty(required = false, value = "num2")
        @JsonPropertyDescription("数字2")
        private Integer num2;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class XxxResponse {
        @JsonProperty(required = true, value = "content")
        @JsonPropertyDescription("结果")
        private String content;
    }
}
