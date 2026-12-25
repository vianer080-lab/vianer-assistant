package com.vianerapps.liya;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** A password-protected export. The user chooses the destination with Android's document picker. */
public final class LiyaBackup {
    private static final byte[] MAGIC = "LIYA1".getBytes(StandardCharsets.US_ASCII);
    private static final int SALT = 16, NONCE = 12, MAX_BYTES = 1024 * 1024;

    public static void save(Context context, Uri destination, char[] password) throws Exception {
        JSONObject data = new JSONObject();
        data.put("format", 1);
        data.put("personal", pack(context.getSharedPreferences("liya_personal_private", Context.MODE_PRIVATE)));
        data.put("world", pack(context.getSharedPreferences("liya_world_private", Context.MODE_PRIVATE)));
        byte[] salt = new byte[SALT], nonce = new byte[NONCE];
        SecureRandom random = new SecureRandom();
        random.nextBytes(salt); random.nextBytes(nonce);
        Cipher cipher = cipher(Cipher.ENCRYPT_MODE, password, salt, nonce);
        byte[] encrypted = cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));
        try (OutputStream stream = context.getContentResolver().openOutputStream(destination, "wt")) {
            if (stream == null) throw new IllegalStateException("Нельзя записать файл");
            stream.write(MAGIC); stream.write(salt); stream.write(nonce); stream.write(encrypted);
        }
    }

    public static void restore(Context context, Uri source, char[] password) throws Exception {
        byte[] bytes;
        try (InputStream input = context.getContentResolver().openInputStream(source)) {
            if (input == null) throw new IllegalStateException("Нельзя открыть файл");
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096]; int n;
            while ((n = input.read(chunk)) != -1) {
                buffer.write(chunk, 0, n);
                if (buffer.size() > MAX_BYTES) throw new IllegalArgumentException("Копия слишком большая");
            }
            bytes = buffer.toByteArray();
        }
        int header = MAGIC.length + SALT + NONCE;
        if (bytes.length <= header || !Arrays.equals(MAGIC, Arrays.copyOf(bytes, MAGIC.length)))
            throw new IllegalArgumentException("Это не копия Лии");
        byte[] salt = Arrays.copyOfRange(bytes, MAGIC.length, MAGIC.length + SALT);
        byte[] nonce = Arrays.copyOfRange(bytes, MAGIC.length + SALT, header);
        byte[] plain = cipher(Cipher.DECRYPT_MODE, password, salt, nonce).doFinal(Arrays.copyOfRange(bytes, header, bytes.length));
        JSONObject data = new JSONObject(new String(plain, StandardCharsets.UTF_8));
        if (data.getInt("format") != 1) throw new IllegalArgumentException("Неизвестный формат копии");
        JSONObject personal = data.getJSONObject("personal"), world = data.getJSONObject("world");
        // Parse both completely before changing the phone's state.
        if (personal.length() > 100 || world.length() > 100) throw new IllegalArgumentException("Повреждённая копия");
        unpack(context.getSharedPreferences("liya_personal_private", Context.MODE_PRIVATE), personal);
        unpack(context.getSharedPreferences("liya_world_private", Context.MODE_PRIVATE), world);
    }

    private static JSONObject pack(SharedPreferences preferences) throws Exception {
        JSONObject data = new JSONObject();
        for (Map.Entry<String, ?> entry : preferences.getAll().entrySet()) {
            Object value = entry.getValue();
            if (value instanceof String || value instanceof Boolean || value instanceof Integer || value instanceof Long)
                data.put(entry.getKey(), value);
        }
        return data;
    }

    private static void unpack(SharedPreferences preferences, JSONObject data) throws Exception {
        SharedPreferences.Editor edit = preferences.edit();
        java.util.Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            Object value = data.get(key);
            if (value instanceof Boolean) edit.putBoolean(key, (Boolean) value);
            else if (value instanceof Integer) edit.putInt(key, (Integer) value);
            else if (value instanceof Long) edit.putLong(key, (Long) value);
            else if (value instanceof String) edit.putString(key, (String) value);
        }
        if (!edit.commit()) throw new IllegalStateException("Не удалось сохранить данные");
    }

    private static Cipher cipher(int mode, char[] password, byte[] salt, byte[] nonce) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, 150000, 256);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        spec.clearPassword();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        Arrays.fill(key, (byte) 0);
        return cipher;
    }

    private LiyaBackup() { }
}
