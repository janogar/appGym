package com.entrenamiento.app_entrenamiento.model;

import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.init.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    private String nombre;

    private String apellido;

    @Column(nullable = false)
    private String email;

    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Rol rol;

    private boolean activo;

    // Baja de un jugador o un entrenador (sección 5, decisiones 82 y 83): null
    // mientras está activo.
    private Instant fechaDesactivacion;

    private boolean debeCambiarPassword;

    // Bloqueos (decisión 9): logins fallidos seguidos, fin del bloqueo
    // automático y bloqueo manual del ADMIN.
    private int intentosFallidos;

    private Instant bloqueadoHasta;

    private boolean bloqueoManual;

    @ManyToOne
    private Usuario entrenador;

    // Funciones habilitadas por su entrenador (T85, decisión 127). Arrancan apagadas.
    private boolean usaPesoCorporal;

    private boolean usaRpe;

    private boolean usaClips;

    public Usuario() {
    }

    public Usuario(
            String nombre,
            String email,
            String passwordHash,
            Rol rol,
            boolean activo) {

        this.nombre = nombre;
        this.email = email;
        this.passwordHash = passwordHash;
        this.rol = rol;
        this.activo = activo;
    }

    public int getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getApellido() {
        return apellido;
    }

    public void setApellido(String apellido) {
        this.apellido = apellido;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Rol getRol() {
        return rol;
    }

    public boolean isActivo() {
        return activo;
    }

    public Instant getFechaDesactivacion() {
        return fechaDesactivacion;
    }

    // La cuenta queda inactiva desde ahora (sección 5).
    public void desactivar(Instant ahora) {
        this.activo = false;
        this.fechaDesactivacion = ahora;
    }

    public void reactivar() {
        this.activo = true;
        this.fechaDesactivacion = null;
    }

    public boolean isDebeCambiarPassword() {
        return debeCambiarPassword;
    }

    public void setDebeCambiarPassword(boolean debeCambiarPassword) {
        this.debeCambiarPassword = debeCambiarPassword;
    }

    public int getIntentosFallidos() {
        return intentosFallidos;
    }

    public void setIntentosFallidos(int intentosFallidos) {
        this.intentosFallidos = intentosFallidos;
    }

    public Instant getBloqueadoHasta() {
        return bloqueadoHasta;
    }

    public void setBloqueadoHasta(Instant bloqueadoHasta) {
        this.bloqueadoHasta = bloqueadoHasta;
    }

    public boolean isBloqueoManual() {
        return bloqueoManual;
    }

    public void setBloqueoManual(boolean bloqueoManual) {
        this.bloqueoManual = bloqueoManual;
    }

    // Bloqueo manual o automático todavía vigente.
    public boolean estaBloqueado(Instant ahora) {
        return bloqueoManual || (bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora));
    }

    public Usuario getEntrenador() {
        return entrenador;
    }

    public void setEntrenador(Usuario entrenador) {
        this.entrenador = entrenador;
    }

    public boolean isUsaPesoCorporal() {
        return usaPesoCorporal;
    }

    public void setUsaPesoCorporal(boolean usaPesoCorporal) {
        this.usaPesoCorporal = usaPesoCorporal;
    }

    public boolean isUsaRpe() {
        return usaRpe;
    }

    public void setUsaRpe(boolean usaRpe) {
        this.usaRpe = usaRpe;
    }

    public boolean isUsaClips() {
        return usaClips;
    }

    public void setUsaClips(boolean usaClips) {
        this.usaClips = usaClips;
    }
}
