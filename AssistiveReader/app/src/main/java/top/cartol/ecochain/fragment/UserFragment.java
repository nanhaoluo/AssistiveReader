package top.cartol.ecochain.fragment;

import android.os.Bundle;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import top.cartol.ecochain.R;

public class UserFragment extends Fragment {
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_user, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView name = view.findViewById(R.id.tv_username);
        TextView info = view.findViewById(R.id.tv_user_info);
        TextView settingOne = view.findViewById(R.id.setting_one);
        TextView settingTwo = view.findViewById(R.id.setting_two);
        TextView settingThree = view.findViewById(R.id.setting_three);
        Button primary = view.findViewById(R.id.btn_primary_action);
        Button secondary = view.findViewById(R.id.btn_secondary_action);
        SharedPreferences preferences = requireContext().getSharedPreferences("reader_settings", Context.MODE_PRIVATE);
        float speechRate = preferences.getFloat("speech_rate", 0.92f);

        name.setText("\u89C6\u969C\u8F85\u52A9\u6A21\u5F0F");
        info.setText("\u8BED\u97F3\u64AD\u62A5\u3001\u9707\u52A8\u53CD\u9988\u548C\u672C\u5730 OCR \u9ED8\u8BA4\u5F00\u542F\u3002");
        settingOne.setText(String.format("\u6717\u8BFB\u901F\u5EA6\uFF1A%.2fx", speechRate));
        settingTwo.setText("\u8BC6\u522B\u7B56\u7565\uFF1AML Kit \u672C\u5730\u4F18\u5148");
        settingThree.setText("\u81EA\u52A8\u89E6\u53D1\uFF1A\u6697\u5149\u73AF\u5883\u542F\u52A8\u8BC6\u522B\uFF0C\u6717\u8BFB\u5B8C\u6210\u540E\u91CD\u65B0\u76D1\u542C");

        primary.setText("\u5207\u6362\u6717\u8BFB\u901F\u5EA6");
        secondary.setText("\u9690\u79C1\u8BF4\u660E");

        primary.setOnClickListener(v -> {
            float current = preferences.getFloat("speech_rate", 0.92f);
            float next = current < 1.05f ? 1.15f : current < 1.25f ? 0.78f : 0.92f;
            preferences.edit().putFloat("speech_rate", next).apply();
            settingOne.setText(String.format("\u6717\u8BFB\u901F\u5EA6\uFF1A%.2fx", next));
            Toast.makeText(requireContext(), "\u6717\u8BFB\u901F\u5EA6\u5DF2\u66F4\u65B0", Toast.LENGTH_SHORT).show();
        });
        secondary.setOnClickListener(v ->
                Toast.makeText(requireContext(), "\u9ED8\u8BA4\u4EC5\u5728\u672C\u5730\u6267\u884C OCR\uFF0C\u4E91\u7AEF\u589E\u5F3A\u9700\u624B\u52A8\u5F00\u542F", Toast.LENGTH_LONG).show());
    }
}
