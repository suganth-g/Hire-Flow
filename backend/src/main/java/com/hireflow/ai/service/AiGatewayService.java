package com.hireflow.ai.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class AiGatewayService {

    private final String apiKey;
    private final String model;
    private final RestClient restClient;

    public AiGatewayService(
            @Value("${AI_API_KEY:}") String apiKey,
            @Value("${app.ai.model:gpt-4o-mini}") String model,
            @Value("${app.ai.endpoint:https://api.openai.com/v1/chat/completions}") String endpoint) {
        this.apiKey = apiKey;
        this.model = model;
        this.restClient = RestClient.builder().baseUrl(endpoint).build();
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    @SuppressWarnings("unchecked")
    public String complete(String systemPrompt, String userPrompt, String fallbackResponse) {
        if (!isConfigured()) {
            return fallbackResponse;
        }
        try {
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt),
                            Map.of("role", "user", "content", userPrompt)
                    ),
                    "temperature", 0.3
            );
            Map<String, Object> response = restClient.post()
                    .header("Authorization", "Bearer " + apiKey)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (response != null && response.get("choices") instanceof List<?> choices && !choices.isEmpty()) {
                Map<String, Object> first = (Map<String, Object>) choices.get(0);
                Map<String, Object> msg = (Map<String, Object>) first.get("message");
                if (msg != null && msg.get("content") != null) {
                    return msg.get("content").toString();
                }
            }
        } catch (Exception ignored) {
            // Fall back gracefully if external provider is unreachable
        }
        return fallbackResponse;
    }
}
