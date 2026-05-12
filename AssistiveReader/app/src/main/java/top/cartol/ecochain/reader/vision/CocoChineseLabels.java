package top.cartol.ecochain.reader.vision;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class CocoChineseLabels {
    private static final Map<String, String> LABELS = new HashMap<>();

    static {
        put("person", "\u4eba");
        put("bicycle", "\u81ea\u884c\u8f66");
        put("car", "\u6c7d\u8f66");
        put("motorcycle", "\u6469\u6258\u8f66");
        put("airplane", "\u98de\u673a");
        put("bus", "\u516c\u4ea4\u8f66");
        put("train", "\u706b\u8f66");
        put("truck", "\u5361\u8f66");
        put("boat", "\u8239");
        put("traffic light", "\u4ea4\u901a\u706f");
        put("fire hydrant", "\u6d88\u9632\u6813");
        put("stop sign", "\u505c\u6b62\u6807\u5fd7");
        put("parking meter", "\u505c\u8f66\u8ba1\u65f6\u5668");
        put("bench", "\u957f\u6905");
        put("bird", "\u9e1f");
        put("cat", "\u732b");
        put("dog", "\u72d7");
        put("horse", "\u9a6c");
        put("sheep", "\u7f8a");
        put("cow", "\u725b");
        put("elephant", "\u5927\u8c61");
        put("bear", "\u718a");
        put("zebra", "\u6591\u9a6c");
        put("giraffe", "\u957f\u9888\u9e7f");
        put("backpack", "\u80cc\u5305");
        put("umbrella", "\u96e8\u4f1e");
        put("handbag", "\u624b\u63d0\u5305");
        put("tie", "\u9886\u5e26");
        put("suitcase", "\u884c\u674e\u7bb1");
        put("frisbee", "\u98de\u76d8");
        put("skis", "\u6ed1\u96ea\u677f");
        put("snowboard", "\u5355\u677f\u6ed1\u96ea\u677f");
        put("sports ball", "\u7403");
        put("kite", "\u98ce\u7b5d");
        put("baseball bat", "\u68d2\u7403\u68d2");
        put("baseball glove", "\u68d2\u7403\u624b\u5957");
        put("skateboard", "\u6ed1\u677f");
        put("surfboard", "\u51b2\u6d6a\u677f");
        put("tennis racket", "\u7f51\u7403\u62cd");
        put("bottle", "\u74f6\u5b50");
        put("wine glass", "\u9152\u676f");
        put("cup", "\u676f\u5b50");
        put("fork", "\u53c9\u5b50");
        put("knife", "\u5200");
        put("spoon", "\u52fa\u5b50");
        put("bowl", "\u7897");
        put("banana", "\u9999\u8549");
        put("apple", "\u82f9\u679c");
        put("sandwich", "\u4e09\u660e\u6cbb");
        put("orange", "\u6a59\u5b50");
        put("broccoli", "\u897f\u5170\u82b1");
        put("carrot", "\u80e1\u841d\u535c");
        put("hot dog", "\u70ed\u72d7");
        put("pizza", "\u62ab\u8428");
        put("donut", "\u751c\u751c\u5708");
        put("cake", "\u86cb\u7cd5");
        put("chair", "\u6905\u5b50");
        put("couch", "\u6c99\u53d1");
        put("potted plant", "\u76c6\u683d");
        put("bed", "\u5e8a");
        put("dining table", "\u9910\u684c");
        put("toilet", "\u9a6c\u6876");
        put("tv", "\u7535\u89c6");
        put("laptop", "\u7b14\u8bb0\u672c\u7535\u8111");
        put("mouse", "\u9f20\u6807");
        put("remote", "\u9065\u63a7\u5668");
        put("keyboard", "\u952e\u76d8");
        put("cell phone", "\u624b\u673a");
        put("microwave", "\u5fae\u6ce2\u7089");
        put("oven", "\u70e4\u7bb1");
        put("toaster", "\u70e4\u9762\u5305\u673a");
        put("sink", "\u6c34\u69fd");
        put("refrigerator", "\u51b0\u7bb1");
        put("book", "\u4e66");
        put("clock", "\u65f6\u949f");
        put("vase", "\u82b1\u74f6");
        put("scissors", "\u526a\u5200");
        put("teddy bear", "\u73a9\u5177\u718a");
        put("hair drier", "\u5439\u98ce\u673a");
        put("toothbrush", "\u7259\u5237");
    }

    private CocoChineseLabels() {
    }

    public static String toChinese(String label) {
        if (label == null) {
            return "\u7269\u4f53";
        }
        String normalized = label.trim().toLowerCase(Locale.US).replace('_', ' ');
        if (normalized.isEmpty()) {
            return "\u7269\u4f53";
        }
        String mapped = LABELS.get(normalized);
        return mapped == null ? label.trim() : mapped;
    }

    private static void put(String english, String chinese) {
        LABELS.put(english, chinese);
    }
}
