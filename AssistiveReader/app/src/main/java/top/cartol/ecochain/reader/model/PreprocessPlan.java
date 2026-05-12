package top.cartol.ecochain.reader.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PreprocessPlan {
    private final SceneType sceneType;
    private final List<String> operations;
    private final int verticalBlocks;
    private final String accessibilityHint;

    public PreprocessPlan(SceneType sceneType, List<String> operations, int verticalBlocks, String accessibilityHint) {
        this.sceneType = sceneType;
        this.operations = new ArrayList<>(operations);
        this.verticalBlocks = verticalBlocks;
        this.accessibilityHint = accessibilityHint;
    }

    public SceneType getSceneType() {
        return sceneType;
    }

    public List<String> getOperations() {
        return Collections.unmodifiableList(operations);
    }

    public int getVerticalBlocks() {
        return verticalBlocks;
    }

    public String getAccessibilityHint() {
        return accessibilityHint;
    }
}
