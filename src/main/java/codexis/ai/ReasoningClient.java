package codexis.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

public class ReasoningClient {
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    public Optional<String> chatReason(String systemPrompt, String userPrompt) {
        try {
            String azureEndpoint = System.getenv("AZURE_OPENAI_ENDPOINT");
            String azureApiKey = System.getenv("AZURE_OPENAI_API_KEY");
            String azureDeployment = System.getenv("AZURE_OPENAI_DEPLOYMENT");

            if (azureEndpoint != null && azureApiKey != null && azureDeployment != null) {
                return callAzure(azureEndpoint, azureApiKey, azureDeployment, systemPrompt, userPrompt);
            }

            String openAiKey = System.getenv("OPENAI_API_KEY");
            if (openAiKey != null && !openAiKey.isBlank()) {
                return callOpenAI(openAiKey, systemPrompt, userPrompt);
            }
        } catch (Exception ignored) { }
        return Optional.empty();
    }

    private Optional<String> callAzure(String endpoint, String apiKey, String deployment, String systemPrompt, String userPrompt) throws Exception {
        String apiVersion = Optional.ofNullable(System.getenv("AZURE_OPENAI_API_VERSION")).orElse("2024-06-01");
        String url = endpoint.replaceAll("/+$", "") + "/openai/deployments/" + deployment + "/chat/completions?api-version=" + apiVersion;
        String body = mapper.writeValueAsString(Map.of(
                "messages", new Object[]{
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                },
                "temperature", 0.2,
                "max_tokens", 400
        ));
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 200 && res.statusCode() < 300) {
            JsonNode root = mapper.readTree(res.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (!content.isMissingNode()) return Optional.of(content.asText());
        }
        return Optional.empty();
    }

    private Optional<String> callOpenAI(String apiKey, String systemPrompt, String userPrompt) throws Exception {
        String url = "https://api.openai.com/v1/chat/completions";
    String model = Optional.ofNullable(System.getenv("OPENAI_MODEL")).orElse("gpt-4o");
        String body = mapper.writeValueAsString(Map.of(
                "model", model,
                "messages", new Object[]{
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                },
                "temperature", 0.2,
                "max_tokens", 400
        ));
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 200 && res.statusCode() < 300) {
            JsonNode root = mapper.readTree(res.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (!content.isMissingNode()) return Optional.of(content.asText());
        }
        return Optional.empty();
    }
}
