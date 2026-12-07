package com.entrenamiento.app_entrenamiento.model;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;

// Tipo de aviso que un usuario apagó (T144, decisión 159). Sin fila, el tipo
// está encendido. Se borra con la cuenta (V37).
@Entity
@IdClass(AvisoApagado.Clave.class)
public class AvisoApagado {

    @Id
    private int usuarioId;

    @Id
    @Enumerated(EnumType.STRING)
    private TipoAviso tipo;

    public AvisoApagado() {
    }

    public AvisoApagado(int usuarioId, TipoAviso tipo) {
        this.usuarioId = usuarioId;
        this.tipo = tipo;
    }

    public int getUsuarioId() {
        return usuarioId;
    }

    public TipoAviso getTipo() {
        return tipo;
    }

    public static class Clave implements Serializable {

        private int usuarioId;
        private TipoAviso tipo;

        public Clave() {
        }

        public Clave(int usuarioId, TipoAviso tipo) {
            this.usuarioId = usuarioId;
            this.tipo = tipo;
        }

        @Override
        public boolean equals(Object otro) {
            return otro instanceof Clave clave && usuarioId == clave.usuarioId && tipo == clave.tipo;
        }

        @Override
        public int hashCode() {
            return Objects.hash(usuarioId, tipo);
        }
    }
}
