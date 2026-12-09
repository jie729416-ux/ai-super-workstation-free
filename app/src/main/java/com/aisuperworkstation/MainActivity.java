package com.aisuperworkstation;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.content.SharedPreferences;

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
    private EditText apiKeyInput, endpointInput, modelInput, taskInput;
    private TextView status;
    private Button planButton;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("ai_provider_settings", MODE_PRIVATE);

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
        subtitle.setText("DeepSeek 接入版 · 支持自定义兼容接口");
        subtitle.setTextSize(15);
        subtitle.setPadding(0, 8, 0, 22);
        page.addView(subtitle);

        TextView note = new TextView(this);
        note.setText("首次使用请在 DeepSeek 开放平台申请 API Key。密钥可选择保存在本机应用私有设置中，不会写入 GitHub 代码；卸载应用或清除应用数据会清除本地设置。API 调用可能产生费用，请先查看账户余额和价格。");
        note.setTextSize(14);
        note.setPadding(0, 0, 0, 18);
        page.addView(note);

        addLabel(page, "DeepSeek API Key");
        apiKeyInput = new EditText(this);
        apiKeyInput.setHint("粘贴你的 API Key");
        apiKeyInput.setSingleLine(true);
        apiKeyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        apiKeyInput.setText(prefs.getString("api_key", ""));
        page.addView(apiKeyInput);

        addLabel(page, "API 接口地址");
        endpointInput = new EditText(this);
        endpointInput.setSingleLine(true);
        endpointInput.setText(prefs.getString("endpoint", "https://api.deepseek.com/chat/completions"));
        page.addView(endpointInput);

        addLabel(page, "模型名称");
        modelInput = new EditText(this);
        modelInput.setSingleLine(true);
        modelInput.setText(prefs.getString("model", "deepseek-flash"));
        page.addView(modelInput);

        addLabel(page, "你想完成什么工作？");
        taskInput = new EditText(this);
        taskInput.setHint("例如：帮我制定一份市场调研报告计划");
        taskInput.setMinLines(4);
        taskInput.setGravity(Gravity.TOP);
        page.addView(taskInput);

        planButton = new Button(this);
        planButton.setText("保存设置并生成任务计划");
        page.addView(planButton);

        Button clearButton = new Button(this);
        clearButton.setText("清除本机保存的 API Key");
        page.addView(clearButton);

        status = new TextView(this);
        status.setText("已选择 DeepSeek。填写 API Key 和任务后即可开始。");
        status.setTextSize(15);
        status.setPadding(0, 20, 0, 0);
        page.addView(status);

        planButton.setOnClickListener(v -> submitTask());
        clearButton.setOnClickListener(v -> {
            prefs.edit().remove("api_key").apply();
            apiKeyInput.setText("");
            status.setText("已清除本机保存的 API Key。");
        });
        setContentView(scroll);
    }

    private void addLabel(LinearLayout page, String value) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(16);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setPadding(0, 18, 0, 4);
        page.addView(label);
    }

    private void submitTask() {
        final String key = apiKeyInput.getText().toString().trim();
        final String endpoint = endpointInput.getText().toString().trim();
        final String model = modelInput.getText().toString().trim();
        final String task = taskInput.getText().toString().trim();

        if (key.isEmpty()) { status.setText("请先填写 DeepSeek API Key。"); return; }
        if (endpoint.isEmpty() || !endpoint.startsWith("https://")) {
            status.setText("请填写有效的 HTTPS API 接口地址。"); return;
        }
        if (model.isEmpty()) { status.setText("请填写模型名称。"); return; }
        if (task.isEmpty()) { status.setText("请先输入一项工作任务。"); return; }

        prefs.edit().putString("api_key", key).putString("endpoint", endpoint)
                .putString("model", model).apply();

        planButton.setEnabled(false);
        status.setText("正在连接 DeepSeek，请稍候……");

        executor.execute(() -> {
            String result;
            try { result = callProvider(key, endpoint, model, task); }
            catch (Exception e) { result = "请求失败：" + safeMessage(e); }
            final String output = result;
            runOnUiThread(() -> {
                status.setText(output);
                planButton.setEnabled(true);
            });
        });
    }

    private String callProvider(String key, String endpoint, String model, String task) throws Exception {
        String systemPrompt = "你是 AI 超级工作台的任务规划助手。请用简体中文回答。把用户任务拆解为清晰、可执行的步骤，并列出所需材料、优先级和完成检查标准。不要声称已经替用户执行了任何外部操作。";

        JSONArray messages = new JSONArray();
        JSONObject systemMessage = new JSONObject();
        systemMessage.put("role", "system");
        systemMessage.put("content", systemPrompt);
        messages.put(systemMessage);

        JSONObject userMessage = new JSONObject();
        userMessage.put("role", "user");
        userMessage.put("content", task);
        messages.put(userMessage);

        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("messages", messages);
        body.put("stream", false);

        HttpURLConnection connection = null;
        try {
            URL url = new URL(endpoint);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(30000);
            connection.setReadTimeout(120000);
            connection.setUseCaches(false);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Authorization", "Bearer " + key);

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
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
                String detail = responseText.toString();
                if (detail.length() > 2500) detail = detail.substring(0, 2500);
                return "AI 服务返回错误（HTTP " + code + "）：\n" + detail;
            }

            JSONObject response = new JSONObject(responseText.toString());
            JSONArray choices = response.optJSONArray("choices");
            if (choices != null && choices.length() > 0) {
                JSONObject choice = choices.optJSONObject(0);
                JSONObject message = choice == null ? null : choice.optJSONObject("message");
                String answer = message == null ? "" : message.optString("content", "");
                if (!answer.isEmpty()) return "AI 任务计划：\n\n" + answer;
            }
            return "AI 服务已返回响应，但没有可显示的文本：\n" + responseText;
        } finally {
            if (connection != null) connection.disconnect();
        }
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
