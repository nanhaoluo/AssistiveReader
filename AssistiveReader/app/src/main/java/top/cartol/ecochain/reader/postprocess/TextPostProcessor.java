package top.cartol.ecochain.reader.postprocess;

import java.util.ArrayList;
import java.util.List;

import top.cartol.ecochain.reader.model.OcrResult;
import top.cartol.ecochain.reader.model.StructuredReading;

public class TextPostProcessor {
    public StructuredReading process(OcrResult ocrResult) {
        String cleanText = clean(ocrResult.getText());
        List<String> keyValueLines = extractKeyValueLines(cleanText);
        List<String> warnings = new ArrayList<>(ocrResult.getWarnings());
        appendRiskWarnings(cleanText, warnings);

        String spokenSummary;
        if (cleanText.isEmpty()) {
            spokenSummary = "";
        } else if (!keyValueLines.isEmpty()) {
            spokenSummary = "\u8BC6\u522B\u5B8C\u6210\u3002\u91CD\u70B9\u5185\u5BB9\uFF1A" + joinForSpeech(keyValueLines);
        } else {
            spokenSummary = "\u8BC6\u522B\u5B8C\u6210\u3002" + cleanText;
        }

        return new StructuredReading(cleanText, keyValueLines, spokenSummary, warnings);
    }

    private String clean(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace('\u3000', ' ')
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    private List<String> extractKeyValueLines(String text) {
        List<String> lines = new ArrayList<>();
        if (text.isEmpty()) {
            return lines;
        }
        String[] split = text.split("\\n|\\u3002|\\uff1b|;");
        for (String line : split) {
            String value = line.trim();
            if (value.length() < 2) {
                continue;
            }
            if (value.contains(":") || value.contains("\uFF1A") ||
                    value.contains("\u6709\u6548\u671F") || value.contains("\u751F\u4EA7\u65E5\u671F") ||
                    value.contains("\u4FDD\u8D28\u671F") || value.contains("\u7528\u6CD5") ||
                    value.contains("\u7528\u91CF") || value.contains("\u5242\u91CF") ||
                    value.contains("\u6BCF\u65E5") || value.contains("\u6BCF\u6B21") ||
                    value.contains("\u6B21") || value.contains("\u6BEB\u514B") ||
                    value.contains("mg") || value.contains("ml") ||
                    value.contains("\u4EF7\u683C") || value.contains("\u5143") ||
                    value.contains("\u623F\u95F4") || value.contains("\u5BA4") ||
                    value.contains("\u95E8\u724C") || value.contains("\u6CE8\u610F")) {
                lines.add(value);
            }
            if (lines.size() >= 5) {
                break;
            }
        }
        return lines;
    }

    private String joinForSpeech(List<String> lines) {
        StringBuilder builder = new StringBuilder();
        for (String line : lines) {
            if (builder.length() > 0) {
                builder.append("\u3002");
            }
            builder.append(line);
        }
        return builder.toString();
    }

    private void appendRiskWarnings(String text, List<String> warnings) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (text.contains("\u7528\u6CD5") || text.contains("\u7528\u91CF") ||
                text.contains("\u5242\u91CF") || text.contains("mg") || text.contains("ml")) {
            warnings.add("\u836F\u54C1\u7528\u91CF\u7C7B\u4FE1\u606F\u5B58\u5728\u5B89\u5168\u98CE\u9669\uFF0C\u8BF7\u4E0E\u836F\u54C1\u8BF4\u660E\u6216\u533B\u5631\u590D\u6838\u3002");
        }
    }
}
