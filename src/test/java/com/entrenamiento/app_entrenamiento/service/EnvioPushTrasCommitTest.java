package com.entrenamiento.app_entrenamiento.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Usuario;
import com.entrenamiento.app_entrenamiento.support.DatosDePrueba;
import com.entrenamiento.app_entrenamiento.support.PostgresTestcontainersConfig;

// El aviso push sale solo después del commit (T144, decisión 159): con rollback
// no se manda. Sin @Transactional en la clase, para que el commit sea real; lo
// que crea se borra al final.
@SpringBootTest
@Import({ PostgresTestcontainersConfig.class, DatosDePrueba.class })
class EnvioPushTrasCommitTest {

    @Autowired
    AvisoService avisos;

    @Autowired
    DatosDePrueba datos;

    @Autowired
    PlatformTransactionManager transacciones;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    EnvioPushService envio;

    private Usuario entrenador;
    private Usuario jugador;
    private Ejercicio ejercicio;

    private void crearDatos() {
        entrenador = datos.entrenador();
        jugador = datos.jugadorDe(entrenador);
        ejercicio = datos.ejercicio("P");
    }

    @AfterEach
    void limpiar() {
        if (entrenador == null) {
            return;
        }
        jdbc.update("DELETE FROM aviso WHERE destinatario_id = ?", entrenador.getId());
        jdbc.update("DELETE FROM usuario WHERE id = ?", jugador.getId());
        jdbc.update("DELETE FROM usuario WHERE id = ?", entrenador.getId());
        jdbc.update("DELETE FROM ejercicio WHERE id = ?", ejercicio.getId());
    }

    @Test
    void conCommitSeEnviaElAviso() {
        crearDatos();

        new TransactionTemplate(transacciones).executeWithoutResult(estado -> avisos.rmNuevo(jugador, ejercicio));

        verify(envio, timeout(5000)).enviar(any(AvisoGuardado.class));
    }

    @Test
    void conRollbackNoSeEnviaNada() {
        crearDatos();

        new TransactionTemplate(transacciones).executeWithoutResult(estado -> {
            avisos.rmNuevo(jugador, ejercicio);
            estado.setRollbackOnly();
        });

        verify(envio, after(500).never()).enviar(any(AvisoGuardado.class));
    }
}
