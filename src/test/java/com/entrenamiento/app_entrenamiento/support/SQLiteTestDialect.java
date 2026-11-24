package com.entrenamiento.app_entrenamiento.support;

import org.hibernate.community.dialect.SQLiteDialect;
import org.hibernate.community.dialect.identity.SQLiteIdentityColumnSupport;
import org.hibernate.dialect.identity.IdentityColumnSupport;

/**
 * Solo para tests. Con hibernate-community-dialects 7.4.x y un esquema nuevo
 * (create-drop) el DDL generado es "id, ... primary key (id)": la columna no
 * tiene tipo, no es alias de rowid y los ids se guardan como NULL (las
 * entidades se leen como null). Forzamos "id integer" para poder testear
 * con persistencia real. La base de datos de producción no se ve afectada.
 */
public class SQLiteTestDialect extends SQLiteDialect {

    @Override
    public IdentityColumnSupport getIdentityColumnSupport() {
        return new SQLiteIdentityColumnSupport() {
            @Override
            public boolean hasDataTypeInIdentityColumn() {
                return true;
            }

            @Override
            public String getIdentityColumnString(int type) {
                return "";
            }
        };
    }
}
