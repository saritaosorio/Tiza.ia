package com.tiza.model.entity;

import java.time.LocalDateTime;

import com.tiza.security.crypto.EncryptedStringConverter;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Consulta legal realizada por un usuario y la respuesta generada por la IA.
 * <p>
 * {@code prompt} y {@code respuesta} se cifran en reposo con AES-256-GCM mediante
 * {@link EncryptedStringConverter}: en la base de datos solo se guarda Base64 cifrado,
 * mientras que la aplicación y la API trabajan siempre con texto plano.
 */
@Entity
@Table(name = "consultas")
public class Consulta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(columnDefinition = "TEXT", nullable = false)
    private String prompt;

    @Convert(converter = EncryptedStringConverter.class)
    @Column(columnDefinition = "TEXT", nullable = false)
    private String respuesta;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    protected Consulta() {
        // Requerido por JPA
    }

    public Consulta(Usuario usuario, String prompt, String respuesta) {
        this.usuario = usuario;
        this.prompt = prompt;
        this.respuesta = respuesta;
    }

    @PrePersist
    void prePersist() {
        if (fechaCreacion == null) {
            fechaCreacion = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    public String getRespuesta() {
        return respuesta;
    }

    public void setRespuesta(String respuesta) {
        this.respuesta = respuesta;
    }

    public LocalDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    /** Permite fijar la fecha antes de persistir (útil en pruebas e importaciones). */
    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    @Override
    public String toString() {
        // No se incluyen prompt/respuesta (datos confidenciales) ni el usuario (carga LAZY)
        return "Consulta{id=" + id + ", fechaCreacion=" + fechaCreacion + "}";
    }
}
