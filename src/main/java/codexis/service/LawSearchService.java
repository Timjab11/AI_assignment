package codexis.service;

import codexis.model.LawDocument;
import codexis.repo.LawRepository;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class LawSearchService {
    private final LawRepository repo;
    public LawSearchService(LawRepository repo) { this.repo = repo; }

    public List<Result> search(String query) { return search(query, 10); }

    public List<Result> search(String query, int limit) {
        int safeLimit = Math.max(1, Math.min(100, limit));
        String q = normalize(query);
        List<String> tokens = Arrays.stream(q.split("\\s+")).filter(t -> t.length() > 2).toList();
        List<Result> list = new ArrayList<>();
        for (LawDocument d : repo.findAll()) {
            String title = normalize(d.getTitle());
            String text = normalize(Optional.ofNullable(d.getText()).orElse(""));
            String designation = normalize(Optional.ofNullable(d.getDesignation()).orElse(""));
            String abbr = normalize(Optional.ofNullable(d.getAbbr()).orElse(""));
            String sections = normalize(joinSections(d));
            int score = 0;
            for (String tok : tokens) {
                if (text.contains(tok)) score += 2;
                if (title.contains(tok)) score += 4;
                if (designation.contains(tok) || abbr.contains(tok)) score += 5;
                if (sections.contains(tok)) score += 3;
            }
            if (!q.isBlank()) {
                if (text.contains(q)) score += 5;
                if (title.contains(q)) score += 7;
                if (designation.contains(q) || abbr.contains(q)) score += 8;
                if (sections.contains(q)) score += 6;
            }
            if (score > 0) list.add(new Result(d, score));
        }
        return list.stream().sorted(Comparator.comparingInt(Result::score).reversed())
                .limit(safeLimit).collect(Collectors.toList());
    }

    private String joinSections(LawDocument d) {
        if (d.getSections() == null) return "";
        StringBuilder sb = new StringBuilder();
        for (LawDocument.Section s : d.getSections()) {
            if (s == null) continue;
            if (s.getId() != null) sb.append(' ').append(s.getId());
            if (s.getHeading() != null) sb.append(' ').append(s.getHeading());
            if (s.getText() != null) sb.append(' ').append(s.getText());
        }
        return sb.toString();
    }

    private String normalize(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .toLowerCase();
    }

    public record Result(LawDocument law, int score) {}

    // Section-level search across laws for precise citations
    public record SectionHit(LawDocument law, LawDocument.Section section, int score) {}

    public List<SectionHit> searchSections(String query, int maxLaws, int maxSectionsPerLaw, int maxTotal) {
        int safeMaxLaws = Math.max(1, Math.min(50, maxLaws));
        int safeMaxSectionsPerLaw = Math.max(1, Math.min(10, maxSectionsPerLaw));
        int safeMaxTotal = Math.max(1, Math.min(100, maxTotal));

        String q = normalize(query);
        List<String> tokens = Arrays.stream(q.split("\\s+")).filter(t -> t.length() > 2).toList();
        // First, get top laws to narrow the search space
        List<Result> topLaws = search(query, safeMaxLaws);
        List<SectionHit> hits = new ArrayList<>();
        for (Result lr : topLaws) {
            LawDocument d = lr.law();
            if (d.getSections() == null || d.getSections().isEmpty()) continue;
            List<SectionHit> perLaw = new ArrayList<>();
            for (LawDocument.Section s : d.getSections()) {
                if (s == null) continue;
                String id = normalize(Optional.ofNullable(s.getId()).orElse(""));
                String heading = normalize(Optional.ofNullable(s.getHeading()).orElse(""));
                String text = normalize(Optional.ofNullable(s.getText()).orElse(""));
                int score = 0;
                for (String tok : tokens) {
                    if (text.contains(tok)) score += 3; // section body weight
                    if (heading.contains(tok)) score += 2;
                    if (id.contains(tok)) score += 4;    // direct § matches get a boost
                }
                if (!q.isBlank()) {
                    if (text.contains(q)) score += 6;
                    if (heading.contains(q)) score += 4;
                    if (id.contains(q)) score += 8;
                }
                if (score > 0) perLaw.add(new SectionHit(d, s, score + lr.score())); // include law score as tie-breaker
            }
            perLaw.sort(Comparator.comparingInt(SectionHit::score).reversed());
            hits.addAll(perLaw.stream().limit(safeMaxSectionsPerLaw).toList());
        }
        return hits.stream()
                .sorted(Comparator.comparingInt(SectionHit::score).reversed())
                .limit(safeMaxTotal)
                .collect(Collectors.toList());
    }
}
