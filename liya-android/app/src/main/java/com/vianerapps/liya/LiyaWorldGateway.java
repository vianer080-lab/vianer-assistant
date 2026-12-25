package com.vianerapps.liya;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Contract for a future private scene planner. Only whitelisted virtual actions are accepted. */
public final class LiyaWorldGateway {
    public static final class Move {
        public final String action;
        public final String speech;
        Move(String action, String speech) { this.action = action; this.speech = speech; }
    }

    public static void plan(String request, String localFact, Consumer<List<Move>> success, Consumer<String> failure) {
        String endpoint = BuildConfig.LIYA_WORLD_URL;
        if (endpoint.isEmpty() || !endpoint.startsWith("https://")) {
            failure.accept("Сервер новых сцен ещё не подключён. Команду сохранила на телефоне.");
            return;
        }
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(endpoint).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(6000);
                connection.setReadTimeout(30000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Authorization", "Bearer " + BuildConfig.LIYA_DEVICE_TOKEN);
                JSONObject requestBody = new JSONObject();
                requestBody.put("command", request);
                requestBody.put("scene", "demo_kitchen_v1");
                requestBody.put("memory", localFact);
                byte[] body = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream out = connection.getOutputStream()) { out.write(body); }
                if (connection.getResponseCode() != 200) throw new IllegalStateException("HTTP " + connection.getResponseCode());
                StringBuilder result = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        result.append(line);
                        if (result.length() > 32768) throw new IllegalStateException("Large response");
                    }
                }
                JSONArray steps = new JSONObject(result.toString()).getJSONArray("steps");
                if (steps.length() < 1 || steps.length() > 12) throw new IllegalStateException("Invalid plan size");
                ArrayList<Move> moves = new ArrayList<>();
                for (int i = 0; i < steps.length(); i++) {
                    JSONObject step = steps.getJSONObject(i);
                    String action = step.optString("action");
                    if (!action.equals("kitchen") && !action.equals("take") && !action.equals("cook")
                        && !action.equals("serve") && !action.equals("window") && !action.equals("wipe")) {
                        throw new IllegalStateException("Unsupported action");
                    }
                    String speech = step.optString("speech", "");
                    moves.add(new Move(action, speech.length() > 140 ? speech.substring(0, 140) : speech));
                }
                new Handler(Looper.getMainLooper()).post(() -> success.accept(moves));
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> failure.accept("Сервер сейчас не ответил. Просьба осталась в памяти телефона."));
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private LiyaWorldGateway() { }
}
