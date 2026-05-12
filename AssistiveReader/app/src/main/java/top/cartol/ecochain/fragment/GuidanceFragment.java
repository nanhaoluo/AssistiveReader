package top.cartol.ecochain.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import top.cartol.ecochain.R;

public class GuidanceFragment extends Fragment {
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_guidance, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView title = view.findViewById(R.id.section_title);
        TextView docRule = view.findViewById(R.id.rule_document);
        TextView bottleRule = view.findViewById(R.id.rule_bottle);
        TextView lightRule = view.findViewById(R.id.rule_light);
        TextView glareRule = view.findViewById(R.id.rule_glare);

        title.setText("\u5904\u7406\u6D41\u7A0B");
        docRule.setText("\u6697\u5149\u89E6\u53D1\uFF1A\u73AF\u5883\u5149\u4F4E\u4E8E\u9608\u503C\u65F6\u542F\u52A8\u6444\u50CF\u5934\uFF0C\u6717\u8BFB\u671F\u95F4\u6682\u505C\u65B0\u7684\u8BC6\u522B\u3002");
        bottleRule.setText("\u56FE\u50CF\u91C7\u96C6\uFF1ACameraX \u62CD\u6444\u5355\u5E27\u56FE\u50CF\u540E\u8FDB\u5165\u5206\u6790\uFF0C\u8BC6\u522B\u7ED3\u675F\u7ACB\u5373\u91CA\u653E\u76F8\u673A\u3002");
        lightRule.setText("\u573A\u666F\u5904\u7406\uFF1A\u5E73\u9762\u6587\u6863\u8FDB\u884C\u900F\u89C6\u6821\u6B63\uFF0C\u66F2\u9762\u6807\u7B7E\u6309\u7AD6\u76F4\u5206\u5757\u8BFB\u53D6\uFF0C\u6697\u5149\u65F6\u5F00\u542F\u8865\u5149\u91CD\u62CD\u3002");
        glareRule.setText("OCR \u4E0E\u6717\u8BFB\uFF1A\u672C\u5730 ML Kit \u4F18\u5148\u8BC6\u522B\uFF0C\u7ED3\u679C\u6E05\u6D17\u540E\u8C03\u7528\u624B\u673A TTS \u6717\u8BFB\u5E76\u4FDD\u5B58\u5386\u53F2\u3002");
    }
}
