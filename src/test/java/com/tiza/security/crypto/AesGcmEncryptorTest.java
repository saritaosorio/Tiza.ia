package com.tiza.security.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class AesGcmEncryptorTest {

    private static final String KEY_TEXT = "0123456789abcdef0123456789abcdef"; // 32 bytes
    private static final String KEY_BASE64 = Base64.getEncoder()
            .encodeToString("fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8));

    private static AesGcmEncryptor encryptor(String key) {
        return new AesGcmEncryptor(new EncryptionProperties(key));
    }

    @Test
    void roundTripPreservesUnicodeText() {
        AesGcmEncryptor enc = encryptor(KEY_TEXT);
        String plain = "¿Qué dice la Ley 1620 sobre el niño José? — situación tipo II ✓";

        String cipher = enc.encrypt(plain);

        assertThat(cipher).isNotEqualTo(plain).doesNotContain("Ley 1620");
        assertThat(enc.decrypt(cipher)).isEqualTo(plain);
    }

    @Test
    void payloadIsBase64OfIvPlusCiphertextPlusTag() {
        String plain = "hola";
        byte[] payload = Base64.getDecoder().decode(encryptor(KEY_TEXT).encrypt(plain));

        int expected = AesGcmEncryptor.IV_LENGTH_BYTES
                + plain.getBytes(StandardCharsets.UTF_8).length
                + AesGcmEncryptor.TAG_LENGTH_BITS / 8;
        assertThat(payload).hasSize(expected);
    }

    @Test
    void sameTextEncryptsDifferentlyEachTime() {
        AesGcmEncryptor enc = encryptor(KEY_TEXT);
        String a = enc.encrypt("misma consulta");
        String b = enc.encrypt("misma consulta");

        assertThat(a).isNotEqualTo(b);
        // Los primeros 12 bytes (IV) deben diferir
        byte[] ivA = Arrays.copyOf(Base64.getDecoder().decode(a), AesGcmEncryptor.IV_LENGTH_BYTES);
        byte[] ivB = Arrays.copyOf(Base64.getDecoder().decode(b), AesGcmEncryptor.IV_LENGTH_BYTES);
        assertThat(ivA).isNotEqualTo(ivB);
    }

    @Test
    void base64KeyIsAccepted() {
        AesGcmEncryptor enc = encryptor(KEY_BASE64);
        assertThat(enc.decrypt(enc.encrypt("texto"))).isEqualTo("texto");
    }

    @Test
    void tamperedCiphertextIsRejected() {
        AesGcmEncryptor enc = encryptor(KEY_TEXT);
        byte[] payload = Base64.getDecoder().decode(enc.encrypt("dato confidencial"));
        payload[payload.length - 1] ^= 0x01;
        String tampered = Base64.getEncoder().encodeToString(payload);

        assertThatThrownBy(() -> enc.decrypt(tampered))
                .isInstanceOf(EncryptionException.class)
                .hasMessageContaining("manipulado");
    }

    @Test
    void wrongKeyCannotDecrypt() {
        String cipher = encryptor(KEY_TEXT).encrypt("dato confidencial");

        assertThatThrownBy(() -> encryptor(KEY_BASE64).decrypt(cipher))
                .isInstanceOf(EncryptionException.class);
    }

    @Test
    void malformedInputIsRejected() {
        AesGcmEncryptor enc = encryptor(KEY_TEXT);

        assertThatThrownBy(() -> enc.decrypt("texto plano antiguo"))
                .isInstanceOf(EncryptionException.class);
        assertThatThrownBy(() -> enc.decrypt(Base64.getEncoder().encodeToString(new byte[10])))
                .isInstanceOf(EncryptionException.class)
                .hasMessageContaining("corto");
    }

    @Test
    void invalidKeysStopStartup() {
        assertThatThrownBy(() -> encryptor(null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> encryptor("  ")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> encryptor("demasiado-corta")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> encryptor(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class); // AES-128 no se acepta
    }

    @Test
    void converterIsTransparentAndHandlesNullAndEmpty() {
        EncryptedStringConverter converter = new EncryptedStringConverter(encryptor(KEY_TEXT));

        String column = converter.convertToDatabaseColumn("respuesta jurídica");
        assertThat(column).isNotEqualTo("respuesta jurídica");
        assertThat(converter.convertToEntityAttribute(column)).isEqualTo("respuesta jurídica");

        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
        assertThat(converter.convertToDatabaseColumn("")).isEmpty();
        assertThat(converter.convertToEntityAttribute("")).isEmpty();
    }
}
