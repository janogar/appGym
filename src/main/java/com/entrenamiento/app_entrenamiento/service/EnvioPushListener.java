package com.entrenamiento.app_entrenamiento.service;

import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// Manda el aviso push solo cuando el aviso quedó guardado (T144, decisión 159):
// después del commit y en otro hilo, para que la espera del servicio de push
// no demore al pedido. Con rollback no se manda nada.
@Component
public class EnvioPushListener {

    private final EnvioPushService envio;

    public EnvioPushListener(EnvioPushService envio) {
        this.envio = envio;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void alGuardarseElAviso(AvisoGuardado aviso) {
        envio.enviar(aviso);
    }
}
