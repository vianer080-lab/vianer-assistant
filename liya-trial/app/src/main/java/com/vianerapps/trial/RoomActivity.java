package com.vianerapps.trial;
import org.godotengine.godot.GodotActivity;
import android.content.Intent;
import android.speech.RecognizerIntent;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicReference;

public final class RoomActivity extends GodotActivity {
    private static final int VOICE = 4082;
    private final AtomicReference<String> response = new AtomicReference<>("");
    private boolean pending;
    public String readPhrase() { return response.getAndSet(""); }
    public void listenRussian() {
        runOnUiThread(() -> {
            if (pending || isFinishing() || isDestroyed()) return;
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU");
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Помой полы, помой руками, стоп или продолжай");
            i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
            try {
                pending = true;
                startActivityForResult(i, VOICE);
            } catch (RuntimeException ex) {
                pending = false;
                Toast.makeText(this, "Голосовой ввод недоступен. Введите команду.", Toast.LENGTH_LONG).show();
            }
        });
    }
    @Override public void onActivityResult(int request, int result, Intent data) {
        if (request != VOICE) { super.onActivityResult(request,result,data); return; }
        pending = false;
        if (result != RESULT_OK || data == null) return;
        ArrayList<String> phrases = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (phrases != null && !phrases.isEmpty() && phrases.get(0)!=null) response.set(phrases.get(0));
    }
}
