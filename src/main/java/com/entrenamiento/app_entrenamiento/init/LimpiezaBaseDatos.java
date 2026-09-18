package com.entrenamiento.app_entrenamiento.init;

import com.entrenamiento.app_entrenamiento.model.*;
import com.entrenamiento.app_entrenamiento.repository.*;
import com.entrenamiento.app_entrenamiento.service.*;
import com.entrenamiento.app_entrenamiento.controller.*;
import com.entrenamiento.app_entrenamiento.config.*;
import com.entrenamiento.app_entrenamiento.util.*;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import javax.sql.DataSource;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// Migra la base de datos
@Component
@Order(0)
public class LimpiezaBaseDatos {

    public LimpiezaBaseDatos(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            migrarColumnas(connection);
            migrarOrden(connection);
            limpiarAsociaciones(connection);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo preparar la base de datos", e);
        }
    }

    private void migrarColumnas(Connection connection) throws Exception {
        if (existeTabla(connection, "bloque_carga")
                && !existeColumna(connection, "bloque_carga", "usa_segundos")) {
            ejecutar(connection,
                    "ALTER TABLE bloque_carga "
                    + "ADD COLUMN usa_segundos BOOLEAN NOT NULL DEFAULT 0");
        }

        if (existeTabla(connection, "resultado_serie")
                && !existeColumna(connection, "resultado_serie", "segundos")) {
            ejecutar(connection,
                    "ALTER TABLE resultado_serie "
                    + "ADD COLUMN segundos INTEGER NOT NULL DEFAULT 0");
        }
    }

    private void migrarOrden(Connection connection) throws Exception {
        if (!existeTabla(connection, "entrenamiento_ejercicios")) {
            return;
        }

        if (!existeColumna(connection, "entrenamiento_ejercicios", "orden")) {
            ejecutar(connection,
                    "ALTER TABLE entrenamiento_ejercicios ADD COLUMN orden INTEGER");

            ejecutar(connection,
                    "UPDATE entrenamiento_ejercicios "
                    + "SET orden = (SELECT COUNT(*) - 1 "
                    + "FROM entrenamiento_ejercicios e2 "
                    + "WHERE e2.entrenamiento_id = entrenamiento_ejercicios.entrenamiento_id "
                    + "AND e2.rowid <= entrenamiento_ejercicios.rowid)");
        }

        if (tieneRestriccionUnicaSobreEjercicio(connection)) {
            ejecutar(connection,
                    "CREATE TABLE entrenamiento_ejercicios_nuevo ("
                    + "entrenamiento_id INTEGER NOT NULL, "
                    + "ejercicios_id INTEGER NOT NULL, "
                    + "orden INTEGER"
                    + ")");

            ejecutar(connection,
                    "INSERT INTO entrenamiento_ejercicios_nuevo "
                    + "(entrenamiento_id, ejercicios_id, orden) "
                    + "SELECT entrenamiento_id, ejercicios_id, orden "
                    + "FROM entrenamiento_ejercicios");

            ejecutar(connection, "DROP TABLE entrenamiento_ejercicios");
            ejecutar(connection,
                    "ALTER TABLE entrenamiento_ejercicios_nuevo "
                    + "RENAME TO entrenamiento_ejercicios");
        }
    }

    private void limpiarAsociaciones(Connection connection) throws Exception {
        if (!existeTabla(connection, "entrenamiento_ejercicios")
                || !existeTabla(connection, "ejercicio_entrenamiento")) {
            return;
        }

        ejecutar(connection,
                "DELETE FROM entrenamiento_ejercicios "
                + "WHERE ejercicios_id NOT IN "
                + "(SELECT id FROM ejercicio_entrenamiento)");
    }

    private boolean existeTabla(Connection connection, String tabla) throws Exception {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT name FROM sqlite_master WHERE type='table' AND name='"
                     + tabla + "'")) {
            return result.next();
        }
    }

    private boolean existeColumna(
            Connection connection,
            String tabla,
            String columna) throws Exception {

        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("PRAGMA table_info(" + tabla + ")")) {

            while (result.next()) {
                if (columna.equalsIgnoreCase(result.getString("name"))) {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean tieneRestriccionUnicaSobreEjercicio(Connection connection)
            throws Exception {

        try (Statement statement = connection.createStatement();
             ResultSet indices = statement.executeQuery(
                     "PRAGMA index_list(entrenamiento_ejercicios)")) {

            while (indices.next()) {
                String nombre = indices.getString("name");
                boolean unico = indices.getBoolean("unique");

                if (!unico) {
                    continue;
                }

                try (Statement indiceStatement = connection.createStatement();
                     ResultSet columnas = indiceStatement.executeQuery(
                             "PRAGMA index_info('" + nombre + "')")) {

                    int cantidad = 0;
                    boolean soloEjercicio = false;

                    while (columnas.next()) {
                        cantidad++;
                        soloEjercicio = "ejercicios_id".equalsIgnoreCase(
                                columnas.getString("name"));
                    }

                    if (cantidad == 1 && soloEjercicio) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private void ejecutar(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}
