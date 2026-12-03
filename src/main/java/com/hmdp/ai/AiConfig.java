package com.hmdp.ai;

import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class AiConfig {

    public interface SmartCustomerService {
        @SystemMessage("你是本地生活服务平台的智能客服助手。你可以帮用户查询店铺信息，也可以帮用户预约到店。当用户要预约但缺少时间或电话时，请礼貌向用户确认。")
        String chat(@MemoryId String sessionId, @UserMessage String userMessage);
    }

    @Bean
    public ChatLanguageModel chatLanguageModel(
            @Value("${langchain4j.open-ai.chat-model.api-key:}") String apiKey,
            @Value("${langchain4j.open-ai.chat-model.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${langchain4j.open-ai.chat-model.model-name:gpt-4o-mini}") String modelName,
            @Value("${langchain4j.open-ai.chat-model.temperature:0.7}") Double temperature
    ) {
        String effectiveApiKey = apiKey;
        if (effectiveApiKey == null || effectiveApiKey.trim().isEmpty()) {
            log.warn("未配置 langchain4j.open-ai.chat-model.api-key（环境变量 LANGCHAIN4J_API_KEY），AI 对话接口调用时将无法鉴权");
            effectiveApiKey = "not-configured";
        }
        return OpenAiChatModel.builder()
                .apiKey(effectiveApiKey)
                .baseUrl(baseUrl)
                .modelName(modelName)
                .temperature(temperature)
                .build();
    }

    @Bean
    public SmartCustomerService smartCustomerService(
            ChatLanguageModel chatLanguageModel,
            RedisChatMemoryStore redisChatMemoryStore,
            ShopAgentTools shopAgentTools
    ) {
        return AiServices.builder(SmartCustomerService.class)
                .chatLanguageModel(chatLanguageModel)
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(10)
                        .chatMemoryStore(redisChatMemoryStore)
                        .build())
                .tools(shopAgentTools)
                .build();
    }
}