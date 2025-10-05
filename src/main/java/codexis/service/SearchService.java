package codexis.service;

import codexis.model.CaseDocument;
import codexis.repo.CaseRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class SearchService {
    private final CaseRepository repo;

    public SearchService(CaseRepository repo) { this.repo = repo; }

    public List<Result> search(String query) {
        return search(query, 10);
    }

    public List<Result> search(String query, int limit) {
        int safeLimit = Math.max(1, Math.min(100, limit));
        String q = normalize(query);
        List<String> tokens = Arrays.stream(q.split("\\s+")).filter(t -> t.length() > 2).toList();
        List<Result> list = new ArrayList<>();
        for (CaseDocument d : repo.findAll()) {
            String t = normalize(d.getText());
            String title = normalize(d.getTitle());
            int score = 0;
            for (String tok : tokens) {
                if (t.contains(tok)) score += 2;
                if (title.contains(tok)) score += 3;
            }
            if (t.contains(q)) score += 5;
            if (title.contains(q)) score += 7;
            if (score > 0) list.add(new Result(d, score));
        }
        return list.stream().sorted(Comparator.comparingInt(Result::score).reversed()).limit(safeLimit).collect(Collectors.toList());
    }

    private String normalize(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase();
    }

    public record Result(CaseDocument doc, int score) {}
}
