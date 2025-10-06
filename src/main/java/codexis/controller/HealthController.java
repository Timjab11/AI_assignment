package codexis.controller;

import codexis.ai.ReasoningClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class HealthController {
    private final ReasoningClient reasoning = new ReasoningClient();

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "ok",
                "reasoningProvider", reasoning.effectiveProvider(),
                "model", reasoning.effectiveModel(),
                "hasApiKey", reasoning.isOpenAIConfigured() || reasoning.isAzureConfigured(),
        "lastError", reasoning.getLastError(),
        "openAIKeySource", reasoning.openAIKeySource(),
        "dotenvPath", reasoning.dotenvPath()
        );
    }
}
