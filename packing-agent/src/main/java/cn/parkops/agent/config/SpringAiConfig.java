package cn.parkops.agent.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class SpringAiConfig {
    @Bean("routeChatClient")
    public ChatClient routeChatClient(ChatModel model) {
        return ChatClient.builder(model).build();
    }

    @Bean("agentChatClient")
    @Primary
    public ChatClient agentChatClient(ChatModel model) {
        return ChatClient.builder(model).build();
    }
}
