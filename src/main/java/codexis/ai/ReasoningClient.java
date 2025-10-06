package codexis.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ReasoningClient {
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String,String> localEnv = loadDotEnv();
    private java.nio.file.Path dotenvPath; // the .env(.local) file used, if any
    private volatile String lastError;

    public Optional<String> chatReason(String systemPrompt, String userPrompt) {
        try {
            lastError = null;
            String azureEndpoint = getEnv("AZURE_OPENAI_ENDPOINT");
            String azureApiKey = getEnv("AZURE_OPENAI_API_KEY");
            String azureDeployment = getEnv("AZURE_OPENAI_DEPLOYMENT");

            if (azureEndpoint != null && azureApiKey != null && azureDeployment != null) {
                return callAzure(azureEndpoint, azureApiKey, azureDeployment, systemPrompt, userPrompt);
            }

            String openAiKey = getEnv("OPENAI_API_KEY");
            if (openAiKey != null && !openAiKey.isBlank()) {
                return callOpenAI(openAiKey, systemPrompt, userPrompt);
            }
            lastError = "No provider configured (missing OPENAI_API_KEY or AZURE_OPENAI_*).";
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
            if (!content.isMissingNode()) { lastError = null; return Optional.of(content.asText()); }
        }
        lastError = "Azure OpenAI HTTP " + res.statusCode() + ": " + truncate(res.body(), 300);
        return Optional.empty();
    }

    private Optional<String> callOpenAI(String apiKey, String systemPrompt, String userPrompt) throws Exception {
        String url = "https://api.openai.com/v1/chat/completions";
    String model = Optional.ofNullable(getEnv("OPENAI_MODEL")).orElse("gpt-4o");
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
            if (!content.isMissingNode()) { lastError = null; return Optional.of(content.asText()); }
        }
        lastError = "OpenAI HTTP " + res.statusCode() + ": " + truncate(res.body(), 300);
        return Optional.empty();
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + "…";
    }

    public String getLastError() { return lastError; }

    private String getEnv(String name) {
        String v = System.getenv(name);
        if (v != null && !v.isBlank()) return v;
        v = System.getProperty(name);
        if (v != null && !v.isBlank()) return v;
        v = localEnv.get(name);
        if (v != null && !v.isBlank()) return v;
        return null;
    }

    private Map<String,String> loadDotEnv() {
        try {
            // Look for .env or .env.local in working directory
            Path cwd = Path.of("");
            Path envLocal = cwd.resolve(".env.local");
            Path env = cwd.resolve(".env");
            Path chosen = Files.exists(envLocal) ? envLocal : (Files.exists(env) ? env : null);
            if (chosen == null) { this.dotenvPath = null; return Map.of(); }
            this.dotenvPath = chosen.toAbsolutePath();
            var map = new HashMap<String,String>();
            for (String line : readAllLinesAuto(chosen)) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                int eq = s.indexOf('=');
                if (eq <= 0) continue;
                String key = s.substring(0, eq).trim();
                String val = s.substring(eq+1).trim();
                // Strip optional surrounding quotes
                if ((val.startsWith("\"") && val.endsWith("\"")) || (val.startsWith("'") && val.endsWith("'"))) {
                    val = val.substring(1, val.length()-1);
                }
                if (!key.isEmpty()) map.put(key, val);
            }
            return map;
        } catch (Exception e) {
            return Map.of();
        }
    }

    private java.util.List<String> readAllLinesAuto(Path p) throws Exception {
        byte[] bytes = Files.readAllBytes(p);
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
            String txt = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
            return java.util.Arrays.asList(txt.split("\r?\n"));
        }
        if (bytes.length >= 2) {
            int b0 = bytes[0] & 0xFF, b1 = bytes[1] & 0xFF;
            if (b0 == 0xFE && b1 == 0xFF) { // UTF-16 BE BOM
                String txt = new String(bytes, 2, bytes.length - 2, java.nio.charset.StandardCharsets.UTF_16BE);
                return java.util.Arrays.asList(txt.split("\r?\n"));
            }
            if (b0 == 0xFF && b1 == 0xFE) { // UTF-16 LE BOM
                String txt = new String(bytes, 2, bytes.length - 2, java.nio.charset.StandardCharsets.UTF_16LE);
                return java.util.Arrays.asList(txt.split("\r?\n"));
            }
        }
        // default to UTF-8 without BOM
        String txt = new String(bytes, StandardCharsets.UTF_8);
        return java.util.Arrays.asList(txt.split("\r?\n"));
    }

    // Public helpers for health checks and diagnostics
    public boolean isOpenAIConfigured() {
        String k = getEnv("OPENAI_API_KEY");
        return k != null && !k.isBlank();
    }
    public boolean isAzureConfigured() {
        return getEnv("AZURE_OPENAI_ENDPOINT") != null
                && getEnv("AZURE_OPENAI_API_KEY") != null
                && getEnv("AZURE_OPENAI_DEPLOYMENT") != null;
    }
    public String effectiveProvider() {
        if (isAzureConfigured()) return "azure-openai";
        if (isOpenAIConfigured()) return "openai";
        return "none";
    }
    public String effectiveModel() {
        String m = getEnv("OPENAI_MODEL");
        return (m == null || m.isBlank()) ? "gpt-4o (default)" : m;
    }
    public String openAIKeySource() {
        String key = localEnv.get("OPENAI_API_KEY");
        if (key != null && !key.isBlank()) return dotenvPath != null && dotenvPath.endsWith(".env.local") ? ".env.local" : ".env";
        String prop = System.getProperty("OPENAI_API_KEY");
        if (prop != null && !prop.isBlank()) return "jvm-property";
        String env = System.getenv("OPENAI_API_KEY");
        if (env != null && !env.isBlank()) return "env-var";
        return "none";
    }
    public String dotenvPath() { return dotenvPath == null ? null : dotenvPath.toString(); }
}
