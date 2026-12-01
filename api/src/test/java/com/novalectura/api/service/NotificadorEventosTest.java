package com.novalectura.api.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import static org.assertj.core.api.Assertions.assertThat;

class NotificadorEventosTest {

    private final NotificadorEventos notificador = new NotificadorEventos();

    @Test
    void conectar_registraSuscriptor() {
        SseEmitter emisor = notificador.conectar();

        assertThat(emisor).isNotNull();
        assertThat(notificador.suscriptores()).isEqualTo(1);
    }

    @Test
    void publicar_conSuscriptores() {
        notificador.conectar();

        notificador.publicar(RecursoCambiado.PEDIDOS);

        assertThat(notificador.suscriptores()).isEqualTo(1);
    }

    @Test
    void publicar_descartaClientesDesconenctados() {
        SseEmitter desconectado = notificador.conectar();
        notificador.conectar();
        desconectado.complete();

        notificador.publicar(RecursoCambiado.PEDIDOS);

        assertThat(notificador.suscriptores()).isEqualTo(1);
    }

    @Test
    void latido_limpiaConexiones() {
        notificador.conectar().complete();

        notificador.latido();

        assertThat(notificador.suscriptores()).isZero();
    }

    @Test
    void alCambiar_publicaAviso() {
        SseEmitter emisor = notificador.conectar();
        emisor.complete();

        notificador.alCambiar(new CambioEvent(RecursoCambiado.USUARIOS));

        assertThat(notificador.suscriptores()).isZero();
    }
}
