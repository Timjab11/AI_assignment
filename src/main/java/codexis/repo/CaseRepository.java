package codexis.repo;

import codexis.model.CaseDocument;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Repository
public class CaseRepository {
    private final List<CaseDocument> cases = new ArrayList<>();

    public CaseRepository() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            InputStream is = getClass().getResourceAsStream("/cases.json");
            if (is != null) {
                List<CaseDocument> loaded = mapper.readValue(is, new TypeReference<List<CaseDocument>>(){});
                cases.addAll(loaded);
            }
        } catch (Exception e) {
            System.err.println("Failed to load cases.json: " + e.getMessage());
        }
    }

    public List<CaseDocument> findAll() { return cases; }
}
