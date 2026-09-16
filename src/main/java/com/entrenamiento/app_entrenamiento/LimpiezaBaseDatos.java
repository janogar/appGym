package com.entrenamiento.app_entrenamiento;

import java.sql.Connection;
import java.sql.Statement;
import javax.sql.DataSource;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// Limpieza de asociaciones antiguas
@Component
@Order(0)
public class LimpiezaBaseDatos {

    public LimpiezaBaseDatos(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {

            statement.executeUpdate(
                    "DELETE FROM entrenamiento_ejercicios "
                    + "WHERE ejercicios_id NOT IN "
                    + "(SELECT id FROM ejercicio_entrenamiento)");

        } catch (Exception e) {
            throw new IllegalStateException(
                    "No se pudo limpiar la base de datos", e);
        }
    }
}
