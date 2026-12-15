package com.papaji.wakecall;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.ByteBuffer;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Stores only an encrypted face embedding. Camera frames are never persisted. */
final class FaceStore {
    private static final String PREFS = "papaji_face";
    private static final String VALUE = "encrypted_embedding";
    private static final String KEY_ALIAS = "papaji_face_embedding_key";
    private static final int VECTOR_SIZE = 256;

    private FaceStore() {}

    static boolean hasEnrollment(Context context) { return load(context) != null; }

    static void save(Context context, float[] vector) throws Exception {
        if (vector == null || vector.length != VECTOR_SIZE) throw new IllegalArgumentException("Unexpected face vector size");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, secretKey());
        ByteBuffer raw = ByteBuffer.allocate(vector.length * 4);
        for (float v : vector) raw.putFloat(v);
        byte[] encrypted = cipher.doFinal(raw.array());
        byte[] iv = cipher.getIV();
        ByteBuffer stored = ByteBuffer.allocate(4 + iv.length + encrypted.length);
        stored.putInt(iv.length).put(iv).put(encrypted);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(VALUE, Base64.encodeToString(stored.array(), Base64.NO_WRAP)).commit();
    }

    static float[] load(Context context) {
        try {
            String encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(VALUE, null);
            if (encoded == null) return null;
            ByteBuffer stored = ByteBuffer.wrap(Base64.decode(encoded, Base64.NO_WRAP));
            int ivLength = stored.getInt();
            if (ivLength <= 0 || ivLength > 32 || stored.remaining() <= ivLength) return null;
            byte[] iv = new byte[ivLength]; stored.get(iv);
            byte[] cipherText = new byte[stored.remaining()]; stored.get(cipherText);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(128, iv));
            byte[] plain = cipher.doFinal(cipherText);
            if (plain.length != VECTOR_SIZE * 4) return null;
            ByteBuffer data = ByteBuffer.wrap(plain);
            float[] vector = new float[VECTOR_SIZE];
            double norm = 0;
            for (int i = 0; i < vector.length; i++) { vector[i] = data.getFloat(); norm += vector[i] * vector[i]; }
            if (norm <= 0) return null;
            float scale = (float)(1.0 / Math.sqrt(norm));
            for (int i = 0; i < vector.length; i++) vector[i] *= scale;
            return vector;
        } catch (Exception e) { return null; }
    }

    static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(VALUE).apply();
        try { KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null); store.deleteEntry(KEY_ALIAS); } catch (Exception ignored) {}
    }

    private static SecretKey secretKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        java.security.Key existing = store.getKey(KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
