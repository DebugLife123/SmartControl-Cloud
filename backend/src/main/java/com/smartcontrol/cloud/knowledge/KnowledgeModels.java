package com.smartcontrol.cloud.knowledge;

import java.time.Duration;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.openai.*;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.retry.support.RetryTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
class KnowledgeModels {
    static final String EMBEDDING = "bge-small-zh-v1.5-q8";
    private final OpenAiEmbeddingModel encoder;
    private final OpenAiChatModel chat;

    KnowledgeModels(@Value("${knowledge.embedding-url:http://127.0.0.1:18119}") String embeddingUrl,
                    @Value("${AI_BASE_URL:}") String chatUrl, @Value("${AI_API_KEY:}") String key,
                    @Value("${AI_MODEL:}") String chatModel) {
        var once = RetryTemplate.builder().maxAttempts(1).build();
        encoder = new OpenAiEmbeddingModel(api(embeddingUrl, "local"), MetadataMode.NONE,
                OpenAiEmbeddingOptions.builder().model(EMBEDDING).encodingFormat("float").build(), once);
        chat = key.isBlank() || chatUrl.isBlank() || chatModel.isBlank() ? null : OpenAiChatModel.builder()
                .openAiApi(api(chatUrl,key)).defaultOptions(OpenAiChatOptions.builder().model(chatModel).build())
                .retryTemplate(once).build();
    }
    private OpenAiApi api(String url,String key) {
        var http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofSeconds(2));
        http.setReadTimeout(Duration.ofSeconds(15));
        return OpenAiApi.builder().baseUrl(url.replaceFirst("/v1/?$", "")).apiKey(key)
                .restClientBuilder(RestClient.builder().requestFactory(http)).build();
    }
    float[] embed(String text) { return encoder.embed(text); }
    String select(String prompt) {
        if(chat==null) throw new IllegalStateException("Chat endpoint unavailable");
        return chat.call(prompt).trim();
    }
}
