package top.cartol.ecochain.reader.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class StructuredReading {
    private final String cleanText;
    private final List<String> keyValueLines;
    private final String spokenSummary;
    private final List<String> warnings;

    public StructuredReading(String cleanText, List<String> keyValueLines, String spokenSummary, List<String> warnings) {
        this.cleanText = cleanText;
        this.keyValueLines = keyValueLines == null ? new ArrayList<>() : new ArrayList<>(keyValueLines);
        this.spokenSummary = spokenSummary;
        this.warnings = warnings == null ? new ArrayList<>() : new ArrayList<>(warnings);
    }

    public String getCleanText() {
        return cleanText;
    }

    public List<String> getKeyValueLines() {
        return Collections.unmodifiableList(keyValueLines);
    }

    public String getSpokenSummary() {
        return spokenSummary;
    }

    public List<String> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }
}
