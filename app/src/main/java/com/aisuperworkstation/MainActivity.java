package com.aisuperworkstation;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private EditText taskInput;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(36, 48, 36, 36);
        scroll.addView(page);

        TextView title = new TextView(this);
        title.setText("AI 超级工作台");
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("个人版 · 初始体验");
        subtitle.setTextSize(15);
        subtitle.setPadding(0, 8, 0, 28);
        page.addView(subtitle);

        TextView notice = new TextView(this);
        notice.setText("第一阶段：工作任务规划。当前版本不会自动操作其他软件，也不会在后台执行任务。");
        notice.setTextSize(15);
        notice.setPadding(0, 0, 0, 24);
        page.addView(notice);

        TextView label = new TextView(this);
        label.setText("你想完成什么工作？");
        label.setTextSize(17);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        page.addView(label);

        taskInput = new EditText(this);
        taskInput.setHint("例如：整理一份市场调研报告");
        taskInput.setMinLines(4);
        taskInput.setGravity(Gravity.TOP);
        page.addView(taskInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        Button plan = new Button(this);
        plan.setText("生成任务计划");
        page.addView(plan);

        status = new TextView(this);
        status.setText("准备就绪。AI 服务接入将在后续版本添加。");
        status.setTextSize(14);
        status.setPadding(0, 20, 0, 0);
        page.addView(status);

        plan.setOnClickListener(v -> {
            String task = taskInput.getText().toString().trim();
            if (task.isEmpty()) {
                status.setText("请先输入一项工作任务。");
            } else {
                status.setText("任务已记录：\n" + task
                        + "\n\n当前版本仅提供基础输入界面；AI 任务拆解和自动执行尚未接入。");
            }
        });

        setContentView(scroll);
    }
}
