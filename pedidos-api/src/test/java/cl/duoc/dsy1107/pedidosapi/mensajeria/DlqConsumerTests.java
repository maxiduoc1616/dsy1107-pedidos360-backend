package cl.duoc.dsy1107.pedidosapi.mensajeria;

import static org.assertj.core.api.Assertions.assertThat;

import cl.duoc.dsy1107.pedidosapi.config.RabbitMQConfig;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;

/** Registro de mensajes muertos: lo que el log dice de cada mensaje en una DLQ. */
class DlqConsumerTests {

    private static final String EVENTO = "{\"pedidoId\":210,\"estado\":\"ACEPTADO\"}";

    @Test
    void registraColaDeOrigenMotivoRoutingKeyEIntentos() {
        Message mensaje = MessageBuilder.withBody(EVENTO.getBytes(StandardCharsets.UTF_8))
                .setReceivedRoutingKey(RabbitMQConfig.COCINA_DLQ)
                .setHeader(RabbitMQConfig.HEADER_INTENTOS, RabbitMQConfig.MAX_INTENTOS)
                .setHeader("x-death", List.of(Map.of(
                        "queue", RabbitMQConfig.COCINA,
                        "reason", "rejected",
                        "count", 1L,
                        "exchange", RabbitMQConfig.EXCHANGE,
                        "routing-keys", List.of(RabbitMQConfig.PEDIDO_ACEPTADO))))
                .build();
        mensaje.getMessageProperties().setConsumerQueue(RabbitMQConfig.COCINA_DLQ);

        String linea = DlqConsumer.describir(mensaje);

        assertThat(linea)
                .startsWith("[DLQ] mensaje no entregado")
                .contains("dlq=pedidos360.cocina.dlq")
                .contains("cola-origen=pedidos360.cocina.queue")
                .contains("motivo=rejected")
                .contains("veces=1")
                .contains("routing-key=pedido.aceptado")
                .contains("intentos=3")
                .contains("evento=" + EVENTO);
    }

    @Test
    void sinCabeceraXDeathRegistraElMensajeIgual() {
        Message mensaje = MessageBuilder.withBody(EVENTO.getBytes(StandardCharsets.UTF_8))
                .setReceivedRoutingKey(RabbitMQConfig.DOCUMENTOS_DLQ)
                .build();
        mensaje.getMessageProperties().setConsumerQueue(RabbitMQConfig.DOCUMENTOS_DLQ);

        String linea = DlqConsumer.describir(mensaje);

        assertThat(linea)
                .contains("dlq=pedidos360.documentos.dlq")
                .contains("cola-origen=desconocida")
                .contains("routing-key=pedidos360.documentos.dlq")
                .contains("intentos=-")
                .contains("evento=" + EVENTO);
    }
}
