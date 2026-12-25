package com.vianerapps.liya;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Message handoff: confirms recipient and content before opening the selected messenger. */
public final class LiyaMessageActivity extends Activity {
    private EditText recipient, body;
    private String messenger = "com.whatsapp";

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(20, 24, 20, 20);
        TextView title = new TextView(this);
        title.setText("Сообщение по твоей просьбе");
        title.setTextSize(22);
        root.addView(title);
        TextView choice = new TextView(this);
        choice.setText("WhatsApp");
        root.addView(choice);
        Button select = new Button(this);
        select.setText("Выбрать WhatsApp / Telegram");
        select.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setItems(new String[]{"WhatsApp", "Telegram"}, (dialog, which) -> {
                messenger = which == 0 ? "com.whatsapp" : "org.telegram.messenger";
                choice.setText(which == 0 ? "WhatsApp" : "Telegram");
            }).show());
        root.addView(select);
        recipient = new EditText(this);
        recipient.setSingleLine(true);
        recipient.setHint("Кому? Имя чата");
        root.addView(recipient);
        body = new EditText(this);
        body.setHint("Текст сообщения");
        body.setMinLines(3);
        root.addView(body);
        Button handoff = new Button(this);
        handoff.setText("Проверить и открыть мессенджер");
        handoff.setOnClickListener(v -> preview());
        root.addView(handoff);
        TextView explanation = new TextView(this);
        explanation.setText("Пока это безопасная передача черновика. Выбери нужный чат в мессенджере и нажми отправку там. Лия не читает чужие чаты и не отправляет сообщения автоматически в этой версии.");
        root.addView(explanation);
        setContentView(root);
        if (getIntent() != null) {
            recipient.setText(getIntent().getStringExtra("recipient"));
            body.setText(getIntent().getStringExtra("message"));
            if ("telegram".equals(getIntent().getStringExtra("messenger"))) {
                messenger = "org.telegram.messenger";
                choice.setText("Telegram");
            }
        }
    }

    private void preview() {
        String to = recipient.getText().toString().trim();
        String text = body.getText().toString().trim();
        if (to.isEmpty() || text.isEmpty()) {
            new AlertDialog.Builder(this).setMessage("Укажи имя чата и текст.").setPositiveButton("ОК", null).show();
            return;
        }
        new AlertDialog.Builder(this)
            .setTitle("Проверь сообщение")
            .setMessage("Кому: " + to + "\n\nТекст: " + text + "\n\nВ мессенджере ещё нужно выбрать этот чат и нажать отправку.")
            .setNegativeButton("Исправить", null)
            .setPositiveButton("Открыть", (d, w) -> {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.setPackage(messenger);
                share.putExtra(Intent.EXTRA_TEXT, text);
                try { startActivity(share); }
                catch (Exception ex) {
                    new AlertDialog.Builder(this).setMessage("Мессенджер не найден на телефоне.").setPositiveButton("ОК", null).show();
                }
            }).show();
    }

    @Override protected void onDestroy() {
        LiyaAccessibilityService service = LiyaAccessibilityService.getInstance();
        if (service != null) service.startContinuousVoice();
        super.onDestroy();
    }
}
