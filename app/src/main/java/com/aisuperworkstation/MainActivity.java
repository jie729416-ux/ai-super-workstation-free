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

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.IOException;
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
        String prompt = "你是 AI 超级工作台的任务规划助手。请用简体中文回答。把用户任务拆解为清晰、可执行的步骤，并列出所需材料、优先级和完成检查标准。不要声称已经替用户执行了任何外部操作。\n\n用户任务：" + task;

        JSONObject part = new JSONObject();
        part.put("text", prompt);
        JSONArray parts = new JSONArray();
        parts.put(part);

        JSONObject content = new JSONObject();
        content.put("role", "user");
        content.put("parts", parts);
        JSONArray contents = new JSONArray();
        contents.put(content);

        JSONObject body = new JSONObject();
        body.put("contents", contents);

        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        IOException lastIo = null;

        // A single fresh-connection retry handles transient socket interruption.
        for (int attempt = 0; attempt < 2; attempt++) {
            HttpURLConnection connection = null;
            try {
                URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.8-flash:generateContent");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(30000);
                connection.setReadTimeout(120000);
                connection.setUseCaches(false);
                connection.setDoOutput(true);
                connection.setRequestProperty("Connection", "close");
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("x-goog-api-key", key);

                try (OutputStream os = connection.getOutputStream()) {
                    os.write(payload);
                    os.flush();
                }

                int code = connection.getResponseCode();
                InputStream stream = (code >= 200 && code < 300)
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder responseText = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) responseText.append(line);
                    }
                }

                if (code < 200 || code >= 300) {
                    return "Gemini 返回错误（HTTP " + code + "）：\n" + responseText;
                }

                JSONObject response = new JSONObject(responseText.toString());
                JSONArray candidates = response.optJSONArray("candidates");
                if (candidates != null && candidates.length() > 0) {
                    JSONObject candidate = candidates.optJSONObject(0);
                    JSONObject candidateContent = candidate == null ? null : candidate.optJSONObject("content");
                    JSONArray responseParts = candidateContent == null ? null : candidateContent.optJSONArray("parts");
                    StringBuilder answer = new StringBuilder();
                    if (responseParts != null) {
                        for (int i = 0; i < responseParts.length(); i++) {
                            JSONObject responsePart = responseParts.optJSONObject(i);
                            if (responsePart != null) {
                                String text = responsePart.optString("text", "");
                                if (!text.isEmpty()) {
                                    if (answer.length() > 0) answer.append("\n");
                                    answer.append(text);
                                }
                            }
                        }
                    }
                    if (answer.length() > 0) return "AI 任务计划：\n\n" + answer;
                }

                return "Gemini 已返回响应，但没有可显示的文本：\n" + responseText;
            } catch (IOException e) {
                lastIo = e;
                if (attempt == 0) {
                    try {
                        Thread.sleep(1200);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IOException("请求已中断，请重新尝试。", interrupted);
                    }
                }
            } finally {
                if (connection != null) connection.disconnect();
            }
        }

        throw lastIo == null ? new IOException("网络连接中断，请稍后重试。") : lastIo;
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