# Codexis Law Search (Java / Spring Boot)

AI‑assisted search over Czech laws with optional GPT‑4o reasoning.

## Build

- Java 17+
- Maven

```powershell
mvn clean package
```

## Run

```powershell
# optional: enable AI reasoning (OpenAI)
$env:OPENAI_API_KEY = "<your-openai-api-key>"
# default model is gpt-4o, override only if needed:
# $env:OPENAI_MODEL = "gpt-4o"

mvn spring-boot:run
```

Open http://localhost:8080

## Endpoints
- UI: `GET /`
- Cases API: `GET /api/search?q=...&limit=10`
- Laws API: `GET /api/search-laws?q=...&limit=10`
- Reasoning over laws: `GET /api/answer-laws?q=...&limit=3`

## Data
- Laws are loaded from `src/main/resources/laws.json` and optional additional files as configured by the app.

## Notes
- Reasoning requires an API key. Default provider: OpenAI GPT‑4o.
- To switch to Azure OpenAI, set `AZURE_OPENAI_*` environment variables (endpoint, api key, deployment).# CODEXIS AI Search (Java)

Mini‑hackathon PoC: AI‑asistované vyhledávání v judikatuře.

## Funkce
- Web UI a REST `/api/search?q=...`
- Jednoduché skórování (název > text), normalizace diakritiky
- Datový zdroj: `cases.json` (ukázková data)

## Jak spustit
1. JDK 17+
2. Maven build + run:
```powershell
mvn clean package
mvn spring-boot:run
```
3. Otevřete http://localhost:8080

## Další kroky
- Vektorové vyhledávání (embeddings), reranking
- Doplňování citací paragrafů a judikátů
- Dlouhé odpovědi s vysvětlením (reasoning)