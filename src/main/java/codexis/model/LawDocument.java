package codexis.model;

public class LawDocument {
    private String id;
    private String title;
    private String text;
    private String designation; // e.g., "zákon č. 89/2012 Sb., občanský zákoník"
    private String abbr;        // e.g., "OZ", "ZP"
    private java.util.List<Section> sections; // optional structured sections (\u00A7)

    public LawDocument() {}

    public LawDocument(String id, String title, String text) {
        this.id = id;
        this.title = title;
        this.text = text;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }
    public String getAbbr() { return abbr; }
    public void setAbbr(String abbr) { this.abbr = abbr; }
    public java.util.List<Section> getSections() { return sections; }
    public void setSections(java.util.List<Section> sections) { this.sections = sections; }

    public static class Section {
        private String id;      // e.g., "§ 2951 odst. 1"
        private String heading; // optional caption
        private String text;    // full text of the section or excerpt

        public Section() {}
        public Section(String id, String heading, String text) {
            this.id = id; this.heading = heading; this.text = text;
        }
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getHeading() { return heading; }
        public void setHeading(String heading) { this.heading = heading; }
        public String getText() { return text; }
        public void setText(String text) { this.text = text; }
    }
}
