package codexis.repo;

import codexis.model.LawDocument;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

import java.io.InputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.nio.file.*;

@Repository
public class LawRepository {
    private final List<LawDocument> laws = new ArrayList<>();
    private final ObjectMapper mapper = new ObjectMapper();

    public LawRepository() {
        init();
    }

    private void init() {
        try {
            // Load default array resource
            loadArrayResource("/laws.json");
            // Optional extra array resource
            loadArrayResource("/laws_extra.json");
            // Optional NDJSON resource
            loadNdjsonResource("/laws.ndjson");

            // Optional external path (file or directory) for large datasets
            String externalPath = System.getenv("LAW_DATA_PATH");
            if (externalPath != null && !externalPath.isBlank()) {
                Path p = Paths.get(externalPath);
                if (Files.isDirectory(p)) {
                    try (DirectoryStream<Path> ds = Files.newDirectoryStream(p, path -> {
                        String name = path.getFileName().toString().toLowerCase();
                        return name.endsWith(".json") || name.endsWith(".ndjson");
                    })) {
                        for (Path f : ds) {
                            if (f.getFileName().toString().toLowerCase().endsWith(".ndjson")) {
                                loadNdjsonFile(f);
                            } else {
                                loadArrayFile(f);
                            }
                        }
                    }
                } else if (Files.isRegularFile(p)) {
                    String name = p.getFileName().toString().toLowerCase();
                    if (name.endsWith(".ndjson")) {
                        loadNdjsonFile(p);
                    } else if (name.endsWith(".json")) {
                        loadArrayFile(p);
                    }
                }
            }
        } catch (Exception ex) {
            System.err.println("Failed to load laws.json: " + ex.getMessage());
        }
    }

    private void loadArrayResource(String resourcePath) {
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is == null) return;
            List<LawDocument> loaded = mapper.readValue(is, new TypeReference<List<LawDocument>>() {});
            laws.addAll(loaded);
        } catch (Exception e) {
            // log and continue
            System.err.println("Failed to load resource " + resourcePath + ": " + e.getMessage());
        }
    }

    private void loadNdjsonResource(String resourcePath) {
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is == null) return;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
                List<LawDocument> loaded = br.lines()
                        .map(line -> line.trim())
                        .filter(line -> !line.isEmpty())
                        .map(line -> {
                            try { return mapper.readValue(line, LawDocument.class); }
                            catch (Exception e) { return null; }
                        })
                        .filter(d -> d != null)
                        .collect(Collectors.toList());
                laws.addAll(loaded);
            }
        } catch (Exception e) {
            System.err.println("Failed to load NDJSON resource " + resourcePath + ": " + e.getMessage());
        }
    }

    private void loadArrayFile(Path file) {
        try {
            byte[] bytes = Files.readAllBytes(file);
            List<LawDocument> loaded = mapper.readValue(bytes, new TypeReference<List<LawDocument>>() {});
            laws.addAll(loaded);
        } catch (Exception e) {
            System.err.println("Failed to load file " + file + ": " + e.getMessage());
        }
    }

    private void loadNdjsonFile(Path file) {
        try (BufferedReader br = Files.newBufferedReader(file)) {
            List<LawDocument> loaded = br.lines()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(line -> {
                        try { return mapper.readValue(line, LawDocument.class); }
                        catch (Exception e) { return null; }
                    })
                    .filter(d -> d != null)
                    .collect(Collectors.toList());
            laws.addAll(loaded);
        } catch (Exception e) {
            System.err.println("Failed to load NDJSON file " + file + ": " + e.getMessage());
        }
    }

    public List<LawDocument> findAll() {
        return laws;
    }

    public LawDocument findById(String id) {
        if (id == null) return null;
        for (LawDocument d : laws) {
            if (id.equals(d.getId())) return d;
        }
        return null;
    }
}
