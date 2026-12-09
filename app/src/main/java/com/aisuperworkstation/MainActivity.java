package com.aisuperworkstation;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private EditText apiKeyInput;
    private EditText taskInput;
    private TextView status;
    private Button planButton;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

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
        subtitle.setText("个人版 · Gemini AI 测试版");
        subtitle.setTextSize(15);
        subtitle.setPadding(0, 8, 0, 22);
        page.addView(subtitle);

        TextView securityNote = new TextView(this);
        securityNote.setText("先粘贴你的 Gemini API Key。密钥只在本次运行期间保留在输入框内，不会保存到 GitHub 或应用设置；关闭应用后需要重新输入。请勿分享安装包或密钥。");
        securityNote.setTextSize(14);
        securityNote.setPadding(0, 0, 0, 18);
        page.addView(securityNote);

        TextView keyLabel = new TextView(this);
        keyLabel.setText("Gemini API Key");
        keyLabel.setTextSize(16);
        keyLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        page.addView(keyLabel);

        apiKeyInput = new EditText(this);
        apiKeyInput.setHint("在这里粘贴 API Key");
        apiKeyInput.setSingleLine(true);
        apiKeyInput.setInputType(129);
        page.addView(apiKeyInput);

        TextView label = new TextView(this);
        label.setText("你想完成什么工作？");
        label.setTextSize(17);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setPadding(0, 22, 0, 0);
        page.addView(label);

        taskInput = new EditText(this);
        taskInput.setHint("例如：帮我制定一份市场调研报告计划");
        taskInput.setMinLines(4);
        taskInput.setGravity(Gravity.TOP);
        page.addView(taskInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        planButton = new Button(this);
        planButton.setText("连接 Gemini 并生成任务计划");
        page.addView(planButton);

        status = new TextView(this);
        status.setText("准备就绪。输入密钥和任务后即可测试 AI。");
        status.setTextSize(15);
        status.setPadding(0, 20, 0, 0);
        page.addView(status);

        planButton.setOnClickListener(v -> submitTask());
        setContentView(scroll);
    }

    private void submitTask() {
        final String key = apiKeyInput.getText().toString().trim();
        final String task = taskInput.getText().toString().trim();

        if (key.isEmpty()) {
            status.setText("请先粘贴 Gemini API Key。");
            return;
        }
        if (task.isEmpty()) {
            status.setText("请先输入一项工作任务。");
            return;
        }

        planButton.setEnabled(false);
        status.setText("正在连接 Gemini，请稍候……");

        executor.execute(() -> {
            String result;
            try {
                result = callGemini(key, task);
            } catch (Exception e) {
                result = "请求失败：" + safeMessage(e);
            }
            final String output = result;
            runOnUiThread(() -> {
                status.setText(output);
                planButton.setEnabled(true);
            });
        });
    }

    private String callGemini(String key, String task) throws Exception {
        URL url = new URL("https://generativelanguage.googleapis.com/v1beta/interactions");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(60000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestProperty("x-goog-api-key", key);

        JSONObject body = new JSONObject();
        body.put("model", "gemini-3.8-flash");
        body.put("input", "你是 AI 超级工作台的任务规划助手。请用简体中文回答。把用户任务拆解为清晰、可执行的步骤，并列出所需材料、优先级和完成检查标准。不要声称已经替用户执行了任何外部操作。\n\n用户任务：" + task);

        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = connection.getOutputStream()) {
            os.write(payload);
        }

        int code = connection.getResponseCode();
        InputStream stream = (code >= 200 && code < 300)
                ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder responseText = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) responseText.append(line);
        } finally {
            connection.disconnect();
        }

        if (code < 200 || code >= 300) {
            return "Gemini 返回错误（HTTP " + code + "）：\n" + responseText;
        }

        JSONObject response = new JSONObject(responseText.toString());
        JSONArray steps = response.optJSONArray("steps");
        StringBuilder answer = new StringBuilder();
        if (steps != null) {
            for (int i = 0; i < steps.length(); i++) {
                JSONObject step = steps.optJSONObject(i);
                if (step == null || !"model_output".equals(step.optString("type"))) continue;
                JSONArray content = step.optJSONArray("content");
                if (content == null) continue;
                for (int j = 0; j < content.length(); j++) {
                    JSONObject item = content.optJSONObject(j);
                    if (item != null && "text".equals(item.optString("type"))) {
                        if (answer.length() > 0) answer.append("\n");
                        answer.append(item.optString("text"));
                    }
                }
            }
        }
        if (answer.length() == 0) {
            answer.append("已收到 Gemini 响应，但没有找到文本内容。\n").append(responseText);
        }
        return "AI 任务计划：\n\n" + answer;
    }

    private String safeMessage(Exception e) {
        String message = e.getMessage();
        if (message == null || message.trim().isEmpty()) return e.getClass().getSimpleName();
        return message;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdownNow();
    }
}
