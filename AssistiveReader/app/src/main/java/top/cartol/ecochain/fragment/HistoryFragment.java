package top.cartol.ecochain.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.List;

import top.cartol.ecochain.R;
import top.cartol.ecochain.reader.history.ReadingHistoryStore;

public class HistoryFragment extends Fragment {
    private TextView historyOne;
    private TextView historyTwo;
    private TextView historyThree;
    private ReadingHistoryStore historyStore;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView title = view.findViewById(R.id.section_title);
        TextView summary = view.findViewById(R.id.section_summary);
        historyOne = view.findViewById(R.id.history_one);
        historyTwo = view.findViewById(R.id.history_two);
        historyThree = view.findViewById(R.id.history_three);
        Button refresh = view.findViewById(R.id.btn_refresh_history);
        historyStore = new ReadingHistoryStore(requireContext());

        title.setText("\u6700\u8FD1\u6717\u8BFB\u8BB0\u5F55");
        summary.setText("\u8FD9\u91CC\u4FDD\u7559\u6700\u8FD1\u4E09\u6B21\u8BC6\u522B\u7ED3\u679C\u6458\u8981\uFF0C\u4FBF\u4E8E\u89C6\u969C\u7528\u6237\u56DE\u542C\u3001\u5BF9\u7167\u548C\u590D\u6838\u3002");
        refreshHistory();
        refresh.setOnClickListener(v -> {
            refreshHistory();
            Toast.makeText(requireContext(), "\u8BB0\u5F55\u5DF2\u5237\u65B0", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (historyStore != null) {
            refreshHistory();
        }
    }

    private void refreshHistory() {
        List<String> lines = historyStore.getRecentDisplayLines(3);
        String empty = "\u6682\u65E0\u8BC6\u522B\u5386\u53F2\u3002\u8BF7\u56DE\u5230\u9605\u8BFB\u9875\u5BF9\u6587\u5B57\u8FDB\u884C\u626B\u63CF\u3002";
        historyOne.setText(lines.size() > 0 ? lines.get(0) : empty);
        historyTwo.setText(lines.size() > 1 ? lines.get(1) : "\u7B2C\u4E8C\u6761\u5386\u53F2\u4F1A\u5728\u4E0B\u6B21\u8BC6\u522B\u540E\u663E\u793A\u3002");
        historyThree.setText(lines.size() > 2 ? lines.get(2) : "\u7B2C\u4E09\u6761\u5386\u53F2\u4F1A\u5728\u66F4\u591A\u8BC6\u522B\u540E\u663E\u793A\u3002");
    }
}
