package com.entrenamiento.app_entrenamiento;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.init.PrimerAdmin;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

/** Primer ADMIN desde ADMIN_EMAIL y ADMIN_PASSWORD (decisión 6). Cada caso hace rollback. */
@SpringBootTest
@Import(PostgresTestcontainersConfig.class)
@Transactional
class PrimerAdminTest {

    private static final String EMAIL = "admin@primer.test";
    private static final String PASSWORD = "clave-del-admin";

    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;

    private PrimerAdmin primerAdmin(String email, String password) {
        return new PrimerAdmin(usuarios, encoder, email, password);
    }

    private int cantidadDeAdmins() {
        usuarios.flush();
        return jdbc.queryForObject(
                "SELECT count(*) FROM usuario WHERE rol = 'ADMIN'", Integer.class);
    }

    @Test
    void conLasVariablesCreaUnUnicoAdminQueDebeCambiarLaPassword() {
        primerAdmin(" Admin@Primer.test ", PASSWORD).run();

        assertThat(cantidadDeAdmins()).isEqualTo(1);
        Usuario admin = usuarios.findByEmail(EMAIL).orElseThrow();
        assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(admin.isActivo()).isTrue();
        assertThat(admin.isDebeCambiarPassword()).isTrue();
        assertThat(admin.getPasswordHash()).isNotEqualTo(PASSWORD);
        assertThat(encoder.matches(PASSWORD, admin.getPasswordHash())).isTrue();
        assertThat(jdbc.queryForObject(
                "SELECT debe_cambiar_password FROM usuario WHERE email = ?", Boolean.class, EMAIL))
                .isTrue();
    }

    @Test
    void siYaHayUnAdminNoCreaOtroNiCambiaLaPassword() {
        primerAdmin(EMAIL, PASSWORD).run();
        String hash = usuarios.findByEmail(EMAIL).orElseThrow().getPasswordHash();

        primerAdmin("otro@primer.test", "otra-clave-larga").run();

        assertThat(cantidadDeAdmins()).isEqualTo(1);
        assertThat(usuarios.findByEmail("otro@primer.test")).isEmpty();
        assertThat(usuarios.findByEmail(EMAIL).orElseThrow().getPasswordHash()).isEqualTo(hash);
    }

    @Test
    void sinVariablesNoCreaNada() {
        long antes = usuarios.count();

        primerAdmin("", "").run();
        primerAdmin(null, null).run();
        primerAdmin(EMAIL, "").run();
        primerAdmin("", PASSWORD).run();

        assertThat(cantidadDeAdmins()).isZero();
        assertThat(usuarios.count()).isEqualTo(antes);
    }
}
