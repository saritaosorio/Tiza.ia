package com.tiza.model.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/**
 * Directivo docente registrado en Tiza.ia.
 */
@Entity
@Table(name = "usuarios")
public class Usuario {

    public static final String ROL_USER = "ROLE_USER";
    public static final String ROL_ADMIN = "ROLE_ADMIN";

    public static final String PLAN_BASICO = "BASICO";
    public static final String PLAN_AVANZADO = "AVANZADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String institucion;

    @Column(nullable = false, length = 20)
    private String rol;

    @Column(nullable = false, length = 20)
    private String plan;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaRegistro;

    protected Usuario() {
        // Requerido por JPA
    }

    public Usuario(String email, String passwordHash, String institucion, String rol, String plan) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.institucion = institucion;
        this.rol = rol;
        this.plan = plan;
    }

    @PrePersist
    void prePersist() {
        if (fechaRegistro == null) {
            fechaRegistro = LocalDateTime.now();
        }
        if (rol == null) {
            rol = ROL_USER;
        }
        if (plan == null) {
            plan = PLAN_BASICO;
        }
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getInstitucion() {
        return institucion;
    }

    public void setInstitucion(String institucion) {
        this.institucion = institucion;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public String getPlan() {
        return plan;
    }

    public void setPlan(String plan) {
        this.plan = plan;
    }

    public LocalDateTime getFechaRegistro() {
        return fechaRegistro;
    }

    @Override
    public String toString() {
        // passwordHash se omite a propósito para que no aparezca en logs
        return "Usuario{id=" + id + ", email='" + email + "', institucion='" + institucion
                + "', rol='" + rol + "', plan='" + plan + "', fechaRegistro=" + fechaRegistro + "}";
    }
}
