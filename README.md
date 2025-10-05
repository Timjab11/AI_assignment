# CODEXIS AI Search (Java)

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