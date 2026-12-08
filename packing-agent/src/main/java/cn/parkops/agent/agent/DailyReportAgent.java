package cn.parkops.agent.agent;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Turns Core-provided facts into a readable report; it never calculates source counts. */
@Component
public class DailyReportAgent {
    private final ChatClient chatClient;
    private final String prompt;

    public DailyReportAgent(@Qualifier("agentChatClient") ChatClient chatClient,
                            @Value("classpath:prompts/daily-report-system.st") Resource prompt) throws IOException {
        this.chatClient = chatClient;
        this.prompt = prompt.getContentAsString(StandardCharsets.UTF_8);
    }

    public String generate(JsonNode facts, String focus) {
        String user = "请根据以下已经由业务系统统计的事实生成车库运营日报。只能引用事实中的数值，不能自行计算或补造数据。"
                + "\n统计事实(JSON)：\n" + facts + "\n补充关注点：" + (focus == null ? "无" : focus);
        String content = chatClient.prompt().system(prompt).user(user).call().content();
        return content == null || content.isBlank() ? "当前无法生成日报，请查看结构化统计数据。" : content.strip();
    }
}
