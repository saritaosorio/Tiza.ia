package com.tiza.security.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Cifra columnas de texto de forma transparente con AES-256-GCM.
 * <p>
 * Hibernate instancia este conversor a través del {@code SpringBeanContainer} que
 * configura Spring Boot, por eso puede recibir {@link AesGcmEncryptor} por constructor.
 * <p>
 * {@code null} y la cadena vacía se guardan tal cual: no hay contenido que proteger y
 * así se respetan las restricciones {@code NOT NULL} y las consultas por vacío.
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private final AesGcmEncryptor encryptor;

    public EncryptedStringConverter(AesGcmEncryptor encryptor) {
        this.encryptor = encryptor;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null || attribute.isEmpty()) {
            return attribute;
        }
        return encryptor.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isEmpty()) {
            return dbData;
        }
        return encryptor.decrypt(dbData);
    }
}
