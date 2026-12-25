package com.vianerapps.liya;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Locale;

/** An intentionally small, interactive scene. It does not pretend to generate arbitrary 3D motion. */
public final class LiyaWorldActivity extends Activity {
    private static final int VOICE_REQUEST = 720;
    private final ArrayDeque<Step> plan = new ArrayDeque<>();
    private SharedPreferences memory;
    private Scene scene;
    private TextView status;
    private EditText command;
    private float x = 170, y = 750;
    private float targetX = x, targetY = y;
    private long lastFrame;
    private long stepEnd;
    private Step current;
    private String camera = "follow";
    private String prop = "";
    private boolean cooking;

    private static final class Step {
        final float x, y;
        final String label, effect;
        final long pauseMs;
        Step(float x, float y, String label, String effect, long pauseMs) {
            this.x = x; this.y = y; this.label = label; this.effect = effect; this.pauseMs = pauseMs;
        }
    }

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        memory = getSharedPreferences("liya_world_private", MODE_PRIVATE);
        camera = memory.getString("camera", "follow");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(14, 18, 29));
        TextView title = label("Мир Лии · первая интерактивная сцена", 18);
        root.addView(title);
        scene = new Scene();
        root.addView(scene, new LinearLayout.LayoutParams(-1, 0, 1));
        status = label("Скажи или напиши: «иди на кухню, приготовь ужин»", 15);
        root.addView(status);
        LinearLayout cameras = new LinearLayout(this);
        for (String mode : new String[]{"За Лией", "Сверху", "Крупно"}) {
            Button b = button(mode);
            b.setOnClickListener(v -> setCamera(mode.equals("Сверху") ? "top" : mode.equals("Крупно") ? "detail" : "follow"));
            cameras.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(cameras);
        LinearLayout input = new LinearLayout(this);
        command = new EditText(this);
        command.setSingleLine(true);
        command.setTextColor(Color.WHITE);
        command.setHintTextColor(Color.LTGRAY);
        command.setHint("Что Лии сделать?");
        input.addView(command, new LinearLayout.LayoutParams(0, -2, 1));
        Button send = button("Сказать");
        send.setOnClickListener(v -> { String text = command.getText().toString(); command.setText(""); accept(text); });
        input.addView(send);
        root.addView(input);
        LinearLayout actions = new LinearLayout(this);
        Button voice = button("🎙 Голос");
        voice.setOnClickListener(v -> listen());
        actions.addView(voice, new LinearLayout.LayoutParams(0, -2, 1));
        Button demo = button("Ужин");
        demo.setOnClickListener(v -> accept("Иди на кухню, приготовь ужин и подай на стол"));
        actions.addView(demo, new LinearLayout.LayoutParams(0, -2, 1));
        Button stop = button("Стоп");
        stop.setOnClickListener(v -> stop());
        actions.addView(stop, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(actions);
        setContentView(root);
        lastFrame = System.currentTimeMillis();
    }

    private TextView label(String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(Color.WHITE);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        view.setPadding(8, 8, 8, 8);
        return view;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        return b;
    }

    private void setCamera(String mode) {
        camera = mode;
        memory.edit().putString("camera", mode).apply();
        status.setText(mode.equals("top") ? "Камера сверху" : mode.equals("detail") ? "Камера крупно" : "Камера следует за Лией");
        scene.invalidate();
    }

    private void listen() {
        try {
            Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU");
            speech.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            startActivityForResult(speech, VOICE_REQUEST);
        } catch (Exception e) {
            status.setText("Голосовой ввод недоступен. Напиши команду внизу.");
        }
    }

    @Override protected void onDestroy() {
        LiyaAccessibilityService service = LiyaAccessibilityService.getInstance();
        if (service != null) service.startContinuousVoice();
        super.onDestroy();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == VOICE_REQUEST && result == RESULT_OK && data != null) {
            ArrayList<String> words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (words != null && !words.isEmpty()) accept(words.get(0));
        }
    }

    private void accept(String raw) {
        String text = raw.trim();
        if (text.isEmpty()) return;
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("стоп") || lower.contains("останов")) { stop(); return; }
        if (lower.contains("сверху")) { setCamera("top"); return; }
        if (lower.contains("крупно") || lower.contains("поближе")) { setCamera("detail"); return; }
        if (lower.contains("следуй") || lower.contains("за тобой")) { setCamera("follow"); return; }
        if (lower.startsWith("запомни ")) {
            String fact = text.substring(8).trim();
            if (!fact.isEmpty()) {
                memory.edit().putString("last_fact", fact).apply();
                status.setText("Запомнила: " + fact);
            }
            return;
        }
        if (lower.contains("что ты помнишь")) {
            status.setText(memory.getString("last_fact", "Ты ещё не сообщил мне подробностей о доме."));
            return;
        }
        if (lower.contains("кухн") || lower.contains("ужин") || lower.contains("готов") || lower.contains("стейк")) {
            stopPlan();
            add(520, 640, "Иду на кухню", "", 150);
            if (lower.contains("готов") || lower.contains("ужин") || lower.contains("стейк")) {
                add(760, 440, "Беру продукты", "take", 900);
                add(800, 340, "Готовлю виртуальный ужин", "cook", 1800);
                add(530, 510, "Подаю на стол", "serve", 800);
            }
            next(); return;
        }
        if (lower.contains("окн") && (lower.contains("мой") || lower.contains("помой"))) {
            stopPlan(); add(140, 360, "Иду к окну", "", 100);
            add(140, 360, "Протираю виртуальное окно", "wipe", 1300);
            next(); return;
        }
        if (lower.contains("пальм")) {
            status.setText("Для пальмы нужен новый объект и движение. Сцена пока содержит кухню и окно.");
            return;
        }
        status.setText("Пока не знаю, как показать это действие. Запомню просьбу для будущей сцены.");
        memory.edit().putString("unhandled_request", text).apply();
        LiyaWorldGateway.plan(text, memory.getString("last_fact", ""), moves -> {
            stopPlan();
            for (LiyaWorldGateway.Move move : moves) {
                String label = move.speech.isEmpty() ? "Выполняю: " + move.action : move.speech;
                switch (move.action) {
                    case "kitchen": add(520, 640, label, "", 100); break;
                    case "take": add(760, 440, label, "take", 750); break;
                    case "cook": add(800, 340, label, "cook", 1500); break;
                    case "serve": add(530, 510, label, "serve", 600); break;
                    case "window": add(140, 360, label, "", 100); break;
                    case "wipe": add(140, 360, label, "wipe", 1200); break;
                    default: break;
                }
            }
            next();
        }, error -> status.setText(error));
    }

    private void add(float px, float py, String label, String effect, long pause) {
        plan.add(new Step(px, py, label, effect, pause));
    }

    private void stopPlan() { plan.clear(); current = null; stepEnd = 0; }
    private void stop() { stopPlan(); targetX = x; targetY = y; status.setText("Остановилась. Слушаю следующую просьбу."); }
    private void next() {
        current = plan.poll();
        if (current == null) { status.setText("Готово. Можно дать следующую команду."); return; }
        targetX = current.x; targetY = current.y;
        status.setText(current.label);
    }

    private final class Scene extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Scene() { super(LiyaWorldActivity.this); }
        private void color(int value) { p.setColor(value); p.setStyle(Paint.Style.FILL); }
        private void rect(Canvas c, float a, float b, float d, float e, int color) {
            color(color); c.drawRoundRect(a, b, d, e, 12, 12, p);
        }
        private void circle(Canvas c, float a, float b, float r, int color) { color(color); c.drawCircle(a, b, r, p); }
        private void line(Canvas c, float a, float b, float d, float e, int color, int width) {
            color(color); p.setStrokeWidth(width); c.drawLine(a, b, d, e, p);
        }
        private void text(Canvas c, String s, float a, float b, int size) {
            color(Color.WHITE); p.setTextSize(size); c.drawText(s, a, b, p);
        }
        @Override protected void onDraw(Canvas canvas) {
            long now = System.currentTimeMillis();
            float dt = Math.min(0.05f, (now - lastFrame) / 1000f);
            lastFrame = now;
            float dx = targetX - x, dy = targetY - y;
            float distance = (float) Math.hypot(dx, dy);
            boolean moving = current != null && distance > 3;
            if (moving) {
                float amount = Math.min(distance, 265 * dt);
                x += dx / distance * amount; y += dy / distance * amount;
            } else if (current != null) {
                if (stepEnd == 0) {
                    stepEnd = now + current.pauseMs;
                    if (current.effect.equals("take")) prop = "продукты";
                    if (current.effect.equals("cook")) cooking = true;
                    if (current.effect.equals("serve")) { cooking = false; prop = "ужин"; }
                } else if (now >= stepEnd) { stepEnd = 0; next(); }
            }
            float sx = getWidth() / 1000f, sy = getHeight() / 850f;
            canvas.save();
            canvas.scale(sx, sy);
            float zoom = camera.equals("detail") ? 1.65f : camera.equals("top") ? 0.88f : 1f;
            canvas.scale(zoom, zoom, camera.equals("follow") ? x : 500, camera.equals("follow") ? y : 425);
            canvas.drawColor(Color.rgb(24, 34, 45));
            rect(canvas, 32, 42, 968, 810, Color.rgb(65, 70, 76));
            rect(canvas, 52, 55, 947, 790, Color.rgb(172, 155, 128));
            rect(canvas, 620, 105, 918, 445, Color.rgb(102, 77, 63));
            rect(canvas, 647, 132, 885, 215, Color.rgb(51, 59, 67));
            rect(canvas, 670, 290, 878, 408, Color.rgb(200, 197, 185));
            circle(canvas, 779, 350, 28, cooking ? Color.rgb(242, 147, 64) : Color.rgb(80, 82, 88));
            rect(canvas, 406, 407, 603, 554, Color.rgb(111, 78, 49));
            rect(canvas, 90, 140, 258, 408, Color.rgb(127, 183, 207));
            line(canvas, 174, 145, 174, 404, Color.WHITE, 9);
            text(canvas, "КУХНЯ", 710, 95, 30);
            text(canvas, "СТОЛ", 454, 493, 25);
            float bob = moving ? (float) Math.sin(now / 90.0) * 5 : (float) Math.sin(now / 800.0) * 2;
            float stride = moving ? (float) Math.sin(now / 100.0) * 15 : 0;
            line(canvas, x - 11, y + 18, x - 20 + stride, y + 82, Color.rgb(37, 30, 48), 15);
            line(canvas, x + 11, y + 18, x + 20 - stride, y + 82, Color.rgb(37, 30, 48), 15);
            rect(canvas, x - 32, y - 87 + bob, x + 32, y + 27 + bob, Color.rgb(100, 66, 144));
            line(canvas, x - 27, y - 60 + bob, x - 49 - stride / 2, y - 3 + bob, Color.rgb(234, 185, 149), 13);
            line(canvas, x + 27, y - 60 + bob, x + 49 + stride / 2, y - 3 + bob, Color.rgb(234, 185, 149), 13);
            circle(canvas, x, y - 118 + bob, 33, Color.rgb(72, 40, 29));
            circle(canvas, x, y - 109 + bob, 27, Color.rgb(235, 190, 154));
            circle(canvas, x - 9, y - 114 + bob, 2.5f, Color.rgb(33, 33, 40));
            circle(canvas, x + 9, y - 114 + bob, 2.5f, Color.rgb(33, 33, 40));
            line(canvas, x - 7, y - 97 + bob, x + 8, y - 97 + bob, Color.rgb(151, 62, 84), 2);
            if (!prop.isEmpty()) text(canvas, prop, x + 38, y - 12, 19);
            canvas.restore();
            if (getWindow().getDecorView().isShown()) postInvalidateDelayed(25);
        }
    }
}
