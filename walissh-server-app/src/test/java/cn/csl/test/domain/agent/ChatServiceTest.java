package cn.csl.test.domain.agent;

import cn.csl.domain.agent.model.entity.ChatCommandEntity;
import cn.csl.domain.agent.service.IChatService;
import cn.csl.types.utils.GsonUtils;
import com.google.adk.events.Event;
import io.reactivex.rxjava3.core.Flowable;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.util.MimeTypeUtils;

import jakarta.annotation.Resource;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;

/**
 * @Author 陈世流
 * @Date 2026/8/22 22:09
 * @Description:
 */
@SpringBootTest
@Slf4j
public class ChatServiceTest {

    @Resource
    private IChatService chatService;

    @Value("classpath:file/dog.png")
    private org.springframework.core.io.Resource imageResource;


    @Test
    public void test_handleMessage_01() {
        String agentId = "100003";
        String userId = "chenshiliu";
        String sessionId = chatService.createSession(agentId, userId);

        ChatCommandEntity chatCommandEntity = ChatCommandEntity.builder()
                .agentId(agentId)
                .userId(userId)
                .sessionId(sessionId)
                .texts(List.of(new ChatCommandEntity.Content.Text("你具备哪些能力？")))
                .files(List.of())
                .inlineDatas(List.of())
                .build();
        List<String> message = chatService.handleMessage(chatCommandEntity);
        log.info("测试结果:{}", GsonUtils.toJson(message));
    }

    @Test
    public void test_handleMessage_04_withImage() throws IOException {
        String agentId = "100003";
        String userId = "chenshiliu";

        String sessionId = chatService.createSession(agentId, userId);

        ChatCommandEntity chatCommandEntity = ChatCommandEntity.builder()
                .agentId(agentId)
                .userId(userId)
                .sessionId(sessionId)
                .texts(List.of(new ChatCommandEntity.Content.Text("请识别这个图片。告诉我它是什么动物，并用一句话描述。")))
                .files(List.of())
                .inlineDatas(List.of(new ChatCommandEntity.Content.InlineData(imageResource.getContentAsByteArray(), MimeTypeUtils.IMAGE_PNG_VALUE)))
                .build();

        List<String> message = chatService.handleMessage(chatCommandEntity);
        log.info("测试结果:{}", GsonUtils.toJson(message));
    }

    @Test
    public void test_handleStreamMessage_05() throws IOException {
        String agentId = "100003";
        String userId = "chenshiliu";

        String sessionId = chatService.createSession(agentId, userId);

        ChatCommandEntity chatCommandEntity = ChatCommandEntity.builder()
                .agentId(agentId)
                .userId(userId)
                .sessionId(sessionId)
                .texts(List.of(new ChatCommandEntity.Content.Text("请识别这个图片。告诉我它是什么动物，并用一句话描述。")))
                .files(List.of())
                .inlineDatas(List.of(new ChatCommandEntity.Content.InlineData(imageResource.getContentAsByteArray(), MimeTypeUtils.IMAGE_PNG_VALUE)))
                .build();

        SseEmitter emitter = new SseEmitter(3 * 60 * 1000L);
       chatService.handleMessageStream(chatCommandEntity);
//        eventFlowable.subscribe(event -> log.info("测试结果:{}", GsonUtils.toJson(event.stringifyContent())));
    }
}
