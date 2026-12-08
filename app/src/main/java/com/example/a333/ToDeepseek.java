package com.example.a333;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

import okhttp3.Protocol;

public class ToDeepseek {
    private static final String API_URL = "https://api.deepseek.com/v1/chat/completions";
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    private static Context appContext;

    public static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    /**
     * 从设置中读取 API Key。不要在这里写死 Key：源码和 APK 都可能被分享出去。
     * 未配置时返回空串，由调用方提示用户去设置页填写。
     */
    private static String getApiKey() {
        SharedPreferences sp = appContext.getSharedPreferences("DailyDate", Context.MODE_PRIVATE);
        String apiKey = sp.getString("deepseekapi", "");
        return apiKey == null ? "" : apiKey.trim();
    }

    /**
     * 安全读取字符串字段：字段缺失或值为 JSON null 时返回空串。
     * 注意 org.json 的 optString 在字段值为 null 时会返回字符串 "null"，必须规避。
     */
    private static String optText(JSONObject obj, String key) {
        if (obj == null || obj.isNull(key)) {
            return "";
        }
        String value = obj.optString(key, "");
        return "null".equals(value) ? "" : value;
    }
    /**
     * 调用 DeepSeek 聊天接口（必须在子线程中调用）
     * @param userMsg   用户输入的问题
     * @return          模型的回复文本
     * @throws IOException   网络或 API 返回错误
     * @throws JSONException 解析响应JSON失败
     */
    public static String callDeepSeek(String userMsg) throws IOException, JSONException {
        SharedPreferences sp = appContext.getSharedPreferences("DailyDate", Context.MODE_PRIVATE);
        String apiKey = getApiKey();
        if (apiKey.isEmpty()) {
            throw new IOException("请先在设置中填写 DeepSeek API Key");
        }
        OkHttpClient client = new OkHttpClient.Builder()
                .protocols(Collections.singletonList(Protocol.HTTP_1_1))//强制HTTP/1.1，避免HTTP/2在部分模拟器上卡死
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS)
                .build();// 构造请求体
        JSONObject body = new JSONObject();
        body.put("model", "deepseek-v4-flash");          // 推荐使用 deepseek-chat 模型
        body.put("stream", false);

        JSONArray messages = new JSONArray();
        JSONObject msg = new JSONObject();
        msg.put("role", "user");
        msg.put("content", userMsg);
        messages.put(msg);
        body.put("messages", messages);

        Request request = new Request.Builder()
                .url(API_URL)
                .header("Authorization", "Bearer " + apiKey)
                .post(RequestBody.create(body.toString(), JSON))
                .build();

        // 发送请求并获取响应
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                String errorBody = response.body() != null ? response.body().string() : "无详情";
                throw new IOException("请求失败: " + response.code() + ", " + errorBody);
            }

            String json = response.body().string();
            JSONObject resObj = new JSONObject(json);
            JSONObject message = resObj.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message");//获取消息对象
            String content = optText(message, "content");//答案，字段缺失或为 null 时返回空串
            String reasoning = optText(message, "reasoning_content");//思考过程，普通模型没有此字段，需兜底
            boolean showReasoning = sp.getBoolean("showreasoning", false);//是否展示思考过程
            if (showReasoning && !reasoning.isEmpty()) {
                return "【思考过程】\n" + reasoning + "\n\n【回答】\n" + content;
            }
            return content;
        }
    }

    public interface StreamCallback {
        void onNewSegment(String segment);

        void onFinished(String fullText);

        void onError(Exception e);
    }

    /**
     * 流式调用 DeepSeek 聊天接口（必须在子线程中调用）
     * 每收到一段文本回调一次 onNewSegment，全部完成后回调 onFinished
     */
    public static void callDeepSeekStream(String userMsg, final StreamCallback callback) {
        try {
            SharedPreferences sp = appContext.getSharedPreferences("DailyDate", Context.MODE_PRIVATE);
            String apiKey = getApiKey();
            if (apiKey.isEmpty()) {
                callback.onError(new IOException("请先在设置中填写 DeepSeek API Key"));
                return;
            }
            boolean showReasoning = sp.getBoolean("showreasoning", false);
            OkHttpClient client = new OkHttpClient.Builder()
                    .protocols(Collections.singletonList(Protocol.HTTP_1_1))//强制HTTP/1.1，避免HTTP/2在部分模拟器上卡死
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(300, TimeUnit.SECONDS)
                    .build();
            JSONObject body = new JSONObject();
            body.put("model", "deepseek-v4-flash");
            body.put("stream", true);

            JSONArray messages = new JSONArray();
            JSONObject msg = new JSONObject();
            msg.put("role", "user");
            msg.put("content", userMsg);
            messages.put(msg);
            body.put("messages", messages);

            Request request = new Request.Builder()
                    .url(API_URL)
                    .header("Authorization", "Bearer " + apiKey)
                    .post(RequestBody.create(body.toString(), JSON))
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    String errorBody = response.body() != null ? response.body().string() : "无详情";
                    throw new IOException("请求失败: " + response.code() + ", " + errorBody);
                }

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(response.body().byteStream(), StandardCharsets.UTF_8));
                StringBuilder full = new StringBuilder();
                boolean reasoningLabeled = false;
                boolean contentStarted = false;
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) continue;
                    String jsonStr = line.substring(5).trim();
                    if (jsonStr.isEmpty()) continue;
                    if ("[DONE]".equals(jsonStr)) break;

                    JSONObject obj = new JSONObject(jsonStr);
                    JSONArray choices = obj.optJSONArray("choices");
                    if (choices == null || choices.length() == 0) continue;
                    JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                    if (delta == null) continue;

                    String seg = null;
                    if (showReasoning && !contentStarted) {
                        String reasoning = optText(delta, "reasoning_content");
                        if (!reasoning.isEmpty()) {
                            if (!reasoningLabeled) {
                                reasoningLabeled = true;
                                full.append("【思考过程】\n");
                                callback.onNewSegment("【思考过程】\n");
                            }
                            seg = reasoning;
                        }
                    }
                    String content = optText(delta, "content");
                    if (!content.isEmpty()) {
                        if (!contentStarted) {
                            contentStarted = true;
                            if (reasoningLabeled) {
                                full.append("\n\n【回答】\n");
                                callback.onNewSegment("\n\n【回答】\n");
                            }
                        }
                        seg = content;
                    }
                    if (seg != null && !seg.isEmpty()) {
                        full.append(seg);
                        callback.onNewSegment(seg);
                    }
                }
                callback.onFinished(full.toString());
            }
        } catch (Exception e) {
            callback.onError(e);
        }
    }
}