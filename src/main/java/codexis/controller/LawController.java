package codexis.controller;

import codexis.repo.LawRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LawController {
    private final LawRepository repo;
    public LawController(LawRepository repo) { this.repo = repo; }

    @GetMapping("/laws")
    public String list(@RequestParam(value = "q", required = false) String q, Model model) {
        var all = repo.findAll();
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("laws", all);
        return "laws";
    }

    @GetMapping("/laws/{id}")
    public String detail(@PathVariable("id") String id, Model model) {
        var law = repo.findById(id);
        model.addAttribute("law", law);
        return "law_detail";
    }
}
