package com.vianerapps.liya;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;

public final class LiyaBackupActivity extends Activity {
    private static final int SAVE = 811, RESTORE = 812;
    private char[] password;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout content = new LinearLayout(this);
        content.setPadding(24, 28, 24, 24);
        content.setOrientation(LinearLayout.VERTICAL);
        TextView explanation = new TextView(this);
        explanation.setText("Копия памяти Лии\n\nВыбери карту памяти в системном окне Android. Файл шифруется твоим отдельным паролем. Без этого пароля восстановить его нельзя. Не удаляй Лию, пока не проверим копию.");
        explanation.setTextSize(18);
        content.addView(explanation);
        Button save = new Button(this);
        save.setText("Сохранить зашифрованную копию");
        save.setOnClickListener(v -> askPassword(SAVE));
        content.addView(save);
        Button restore = new Button(this);
        restore.setText("Восстановить из копии");
        restore.setOnClickListener(v -> askPassword(RESTORE));
        content.addView(restore);
        setContentView(content);
    }

    private void askPassword(int operation) {
        EditText field = new EditText(this);
        field.setHint("Пароль копии, минимум 8 символов");
        field.setSingleLine(true);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
            .setTitle(operation == SAVE ? "Создать копию" : "Восстановить копию")
            .setView(field)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Далее", (dialog, which) -> {
                char[] entered = field.getText().toString().toCharArray();
                if (entered.length < 8) {
                    Arrays.fill(entered, '\0');
                    show("Нужно не меньше восьми символов.");
                    return;
                }
                clearPassword();
                password = entered;
                Intent intent;
                if (operation == SAVE) {
                    intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.setType("application/octet-stream");
                    intent.putExtra(Intent.EXTRA_TITLE, "liya-private-backup.liya");
                } else {
                    intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.setType("*/*");
                }
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                try { startActivityForResult(intent, operation); }
                catch (Exception e) { clearPassword(); show("Не удалось открыть выбор файла."); }
            }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        try {
            if (result != RESULT_OK || data == null || password == null) return;
            Uri uri = data.getData();
            if (uri == null) return;
            if (request == SAVE) {
                LiyaBackup.save(this, uri, password);
                show("Копия сохранена. Проверь, что файл появился на карте.");
            } else if (request == RESTORE) {
                new AlertDialog.Builder(this).setTitle("Заменить память Лии?")
                    .setMessage("Данные из копии заменят совпадающие настройки и PIN. Перед продолжением сохрани текущую копию.")
                    .setNegativeButton("Отмена", (d, w) -> clearPassword())
                    .setPositiveButton("Восстановить", (d, w) -> {
                        try { LiyaBackup.restore(this, uri, password); show("Память восстановлена. Закрой и снова открой Лию."); }
                        catch (Exception e) { show("Не удалось восстановить. Проверь пароль и файл копии."); }
                        finally { clearPassword(); }
                    }).show();
                return;
            }
        } catch (Exception e) { show("Не удалось обработать копию. Проверь файл и свободное место."); }
        finally { if (request == SAVE || result != RESULT_OK) clearPassword(); }
    }

    private void show(String message) { new AlertDialog.Builder(this).setMessage(message).setPositiveButton("ОК", null).show(); }
    private void clearPassword() { if (password != null) Arrays.fill(password, '\0'); password = null; }
    @Override protected void onDestroy() {
        clearPassword();
        LiyaAccessibilityService service = LiyaAccessibilityService.getInstance();
        if (service != null) service.startContinuousVoice();
        super.onDestroy();
    }
}
