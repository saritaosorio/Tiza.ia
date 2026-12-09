package com.tiza.security.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

/**
 * Cifrado autenticado AES-256-GCM ({@code AES/GCM/NoPadding}).
 * <p>
 * Formato del resultado: {@code Base64( IV[12 bytes] || ciphertext || tag[16 bytes] )}.
 * Cada llamada a {@link #encrypt(String)} usa un IV aleatorio nuevo, por lo que el mismo
 * texto produce cifrados distintos. La etiqueta GCM detecta cualquier manipulación.
 * <p>
 * Es seguro para uso concurrente: {@link Cipher} no lo es, así que se crea uno por operación;
 * {@link SecureRandom} sí lo es y se comparte.
 */
@Component
public class AesGcmEncryptor {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_ALGORITHM = "AES";
    static final int KEY_LENGTH_BYTES = 32;   // AES-256
    static final int IV_LENGTH_BYTES = 12;    // recomendado por NIST SP 800-38D
    static final int TAG_LENGTH_BITS = 128;
    private static final int TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8;

    private final SecretKey key;
    private final SecureRandom secureRandom = new SecureRandom();

    public AesGcmEncryptor(EncryptionProperties properties) {
        this.key = new SecretKeySpec(resolveKey(properties.masterKey()), KEY_ALGORITHM);
    }

    /** Cifra el texto (UTF-8) y devuelve el payload en Base64. */
    public String encrypt(String plainText) {
        if (plainText == null) {
            throw new IllegalArgumentException("El texto a cifrar no puede ser null");
        }
        byte[] iv = new byte[IV_LENGTH_BYTES];
        secureRandom.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] cipherTextWithTag = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            byte[] payload = ByteBuffer.allocate(iv.length + cipherTextWithTag.length)
                    .put(iv)
                    .put(cipherTextWithTag)
                    .array();
            return Base64.getEncoder().encodeToString(payload);
        } catch (GeneralSecurityException e) {
            throw new EncryptionException("No fue posible cifrar el dato", e);
        }
    }

    /** Descifra un payload producido por {@link #encrypt(String)}. */
    public String decrypt(String encoded) {
        if (encoded == null) {
            throw new IllegalArgumentException("El texto a descifrar no puede ser null");
        }
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(encoded);
        } catch (IllegalArgumentException e) {
            throw new EncryptionException("El dato cifrado no es Base64 válido", e);
        }
        if (payload.length < IV_LENGTH_BYTES + TAG_LENGTH_BYTES) {
            throw new EncryptionException("El dato cifrado es demasiado corto");
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, payload, 0, IV_LENGTH_BYTES));
            byte[] plain = cipher.doFinal(payload, IV_LENGTH_BYTES, payload.length - IV_LENGTH_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            throw new EncryptionException("Etiqueta de autenticación inválida: clave incorrecta o dato manipulado", e);
        } catch (GeneralSecurityException e) {
            throw new EncryptionException("No fue posible descifrar el dato", e);
        }
    }

    /**
     * Acepta la clave en Base64 (si decodifica a exactamente 32 bytes) o como texto de
     * 32 bytes UTF-8. Cualquier otra cosa detiene el arranque: mejor fallar que cifrar mal.
     */
    static byte[] resolveKey(String masterKey) {
        if (masterKey == null || masterKey.isBlank()) {
            throw new IllegalStateException("app.security.encryption.master-key no está configurada. "
                    + "Defina la variable de entorno ENCRYPTION_MASTER_KEY (por ejemplo: openssl rand -base64 32).");
        }
        String trimmed = masterKey.trim();
        try {
            byte[] decoded = Base64.getDecoder().decode(trimmed);
            if (decoded.length == KEY_LENGTH_BYTES) {
                return decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // No es Base64: se intenta como texto plano
        }
        byte[] raw = trimmed.getBytes(StandardCharsets.UTF_8);
        if (raw.length == KEY_LENGTH_BYTES) {
            return raw;
        }
        throw new IllegalStateException("app.security.encryption.master-key debe ser de 256 bits: "
                + "32 bytes en Base64 (44 caracteres) o un texto de exactamente 32 bytes.");
    }
}
