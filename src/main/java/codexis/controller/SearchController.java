package codexis.controller;

import codexis.ai.ReasoningClient;
import codexis.service.SearchService;
import codexis.service.LawSearchService;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class SearchController {
    private final SearchService service;
    private final LawSearchService lawService;
    private final ReasoningClient reasoning = new ReasoningClient();

    public SearchController(SearchService service, LawSearchService lawService) { this.service = service; this.lawService = lawService; }

    @GetMapping("/")
    public String index(@RequestParam(value = "q", required = false) String q,
                        @RequestParam(value = "limit", required = false, defaultValue = "10") int limit,
                        Model model) {
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("limit", limit);
        boolean empty = (q == null || q.isBlank());
    var caseResults = empty ? java.util.List.<codexis.service.SearchService.Result>of() : service.search(q, limit);
    var lawResults = empty ? java.util.List.<codexis.service.LawSearchService.Result>of() : lawService.search(q, limit);
    var sectionHits = empty ? java.util.List.<codexis.service.LawSearchService.SectionHit>of() : lawService.searchSections(q, Math.min(10, limit), 3, 10);
        model.addAttribute("results", caseResults);
        model.addAttribute("lawResults", lawResults);
    model.addAttribute("sectionHits", sectionHits);

        // If a query is present, invoke the reasoning model with top evidence
        if (!empty) {
            StringBuilder sb = new StringBuilder();
            // Prefer precise section citations from Czech laws
            sectionHits.stream().limit(5).forEach(h -> {
                sb.append("- ").append(h.law().getAbbr() != null ? h.law().getAbbr() : h.law().getTitle())
                  .append(", ")
                  .append(h.section().getId() != null ? h.section().getId() : "§ (neznámý)")
                  .append(" — ")
                  .append(trim(h.section().getText(), 500))
                  .append("\n");
            });
            if (sb.length() == 0) {
                // Fallback to full law texts or first sections if no specific section hits
                lawResults.stream().limit(3).forEach(r -> {
                    String law = r.law().getAbbr() != null ? r.law().getAbbr() : r.law().getTitle();
                    String text = r.law().getText();
                    if ((text == null || text.isBlank()) && r.law().getSections() != null && !r.law().getSections().isEmpty()) {
                        var s = r.law().getSections().get(0);
                        text = (s.getId() != null ? s.getId() + ": " : "") + (s.getText() != null ? s.getText() : "");
                    }
                    if (text != null && !text.isBlank()) {
                        sb.append("- ").append(law).append(" — ").append(trim(text, 500)).append("\n");
                    }
                });
            }

            String sys = "Jsi právní AI asistent. Odpovídej česky, přesně a srozumitelně. Odpovídej výhradně na základě citovaných paragrafů a textů českých zákonů. Pokud informace není v citovaných pasážích, výslovně to uveď. Odpověď zakonči krátkým seznamem citovaných paragrafů.";
            String user = "Dotaz: " + q + "\nCitované pasáže zákonů:\n" + sb + "\nOdpověz v 3–6 větách a uveď citované paragrafy v bodech.";
            String answer = reasoning.chatReason(sys, user)
                    .orElse("(Reasoning model není nastaven – nastav OPENAI_API_KEY nebo Azure OpenAI proměnné a obnov vyhledávání.)");
            model.addAttribute("answer", answer);
        }
        return "index";
    }

    // Helper to trim long snippets for prompts
    private static String trim(String s, int max) {
        if (s == null) return "";
        String t = s.strip();
        return t.length() <= max ? t : t.substring(0, Math.max(0, max - 1)) + "…";
    }

    @GetMapping(value = "/api/search", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Object api(@RequestParam("q") String q,
                      @RequestParam(value = "limit", required = false, defaultValue = "10") int limit) {
        return service.search(q, limit);
    }

    @GetMapping(value = "/api/search-laws", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Object apiLaws(@RequestParam("q") String q,
                          @RequestParam(value = "limit", required = false, defaultValue = "10") int limit) {
        return lawService.search(q, limit);
    }

    @GetMapping(value = "/api/answer", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Object answer(@RequestParam("q") String q,
             @RequestParam(value = "limit", required = false, defaultValue = "3") int limit) {
    java.util.List<codexis.service.SearchService.Result> results = service.search(q, Math.max(1, Math.min(10, limit)));
        String evidence = results.stream()
                .limit(3)
        .map(r -> "- " + r.doc().getTitle() + ": " + r.doc().getText())
                .reduce("", (a,b) -> a + "\n" + b);
        String sys = "Jsi právní AI asistent. Odpovídej česky. Stručně vysvětli a cituj zdroje v bodech.";
        String user = "Dotaz: " + q + "\nRelevantní dokumenty:\n" + evidence + "\n\nNapiš odpověď a uveď citace zdrojů.";
        String answer = reasoning.chatReason(sys, user).orElse("(Reasoning model není nastaven – nastav OPENAI_API_KEY nebo Azure OpenAI, endpoint: /api/answer?q=...)");
        return java.util.Map.of(
                "query", q,
                "answer", answer,
                "sources", results.stream().limit(3).toList()
        );
    }

    @GetMapping(value = "/api/answer-laws", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public Object answerFromLaws(@RequestParam("q") String q,
                 @RequestParam(value = "limit", required = false, defaultValue = "5") int limit) {
    int safe = Math.max(1, Math.min(10, limit));
    var hits = lawService.searchSections(q, Math.max(5, safe), 3, safe);
    String evidence = hits.stream().limit(safe)
        .map(h -> {
            String law = (h.law().getAbbr() != null && !h.law().getAbbr().isBlank()) ? h.law().getAbbr() : h.law().getTitle();
            String sid = (h.section().getId() != null) ? h.section().getId() : "§";
            String text = h.section().getText() != null ? h.section().getText() : "";
            return "- " + law + ", " + sid + ": " + trim(text, 600);
        })
        .reduce("", (a,b) -> a + (a.isEmpty()?"":"\n") + b);
    String sys = "Jsi právní AI asistent. Odpovídej výhradně na základě citovaných paragrafů českých zákonů. Odpověď napiš česky, věcně a uveď citované paragrafy v bodech. Pokud informace není v citovaných paragrafech, výslovně to uveď.";
    String user = "Dotaz: " + q + "\nCitované paragrafy:\n" + evidence + "\n\nShrň odpověď do 3–6 vět a přidej výčet citovaných paragrafů.";
    String answer = reasoning.chatReason(sys, user)
        .orElse("(Reasoning model není nastaven – nastav OPENAI_API_KEY nebo Azure OpenAI a zavolej znovu /api/answer-laws.)");
    return java.util.Map.of(
        "query", q,
        "answer", answer,
        "sections", hits.stream().limit(safe).toList()
    );
    }
}
