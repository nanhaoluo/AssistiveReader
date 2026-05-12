package top.cartol.ecochain.reader.vision;

import top.cartol.ecochain.reader.model.RelativeBox;

public class LiveObjectTarget {
    private final RelativeBox box;
    private final String label;

    public LiveObjectTarget(RelativeBox box, String label) {
        this.box = box == null ? RelativeBox.empty() : box;
        this.label = label == null ? "" : label;
    }

    public static LiveObjectTarget empty() {
        return new LiveObjectTarget(RelativeBox.empty(), "");
    }

    public RelativeBox getBox() {
        return box;
    }

    public String getLabel() {
        return label;
    }
}
