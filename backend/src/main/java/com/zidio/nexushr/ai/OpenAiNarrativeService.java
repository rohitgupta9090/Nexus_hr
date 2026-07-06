package com.zidio.nexushr.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Optional LLM layer: when an OpenAI API key is configured, workforce summaries
 * are narrated by the model; otherwise a deterministic template is used so the
 * demo runs with zero paid dependencies.
 */
@Slf4j
@Service
public class OpenAiNarrativeService {

    private final String apiKey;
    private final String model;
    private final RestClient restClient;

    public OpenAiNarrativeService(@Value("${app.ai.openai-api-key}") String apiKey,
                                  @Value("${app.ai.model}") String model) {
        this.apiKey = apiKey;
        this.model = model;
        this.restClient = RestClient.builder().baseUrl("https://api.openai.com/v1").build();
    }

    public boolean isEnabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    @SuppressWarnings("unchecked")
    public String narrate(String factsSummary) {
        if (!isEnabled()) return null;
        try {
            Map<String, Object> response = restClient.post()
                    .uri("/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .body(Map.of(
                            "model", model,
                            "max_tokens", 400,
                            "messages", List.of(
                                    Map.of("role", "system", "content",
                                            "You are an HR analytics advisor. Write a crisp executive summary "
                                                    + "(max 150 words) of the workforce data provided. Focus on risks and actions."),
                                    Map.of("role", "user", "content", factsSummary))))
                    .retrieve()
                    .body(Map.class);
            List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            return (String) message.get("content");
        } catch (Exception e) {
            log.warn("OpenAI narrative failed, falling back to template: {}", e.getMessage());
            return null;
        }
    }
}
