package cl.duoc.dsy1107.pedidosapi.mensajeria;

import cl.duoc.dsy1107.pedidosapi.config.RabbitMQConfig;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Registra en el log cada mensaje que llega a una DLQ (mensaje no entregado).
 *
 * Lee las tres colas de carta muerta y, por cada mensaje, escribe la cola de
 * origen, el motivo (rejected, expired o maxlen), cuántas veces murió, la
 * routing key original, los intentos y el cuerpo del evento. Con eso el
 * operador sabe qué pedido no se procesó y por qué, sin abrir la Management UI.
 *
 * Al registrarlo, el mensaje se confirma y sale de la DLQ. Para mostrar los
 * mensajes acumulados en la DLQ (Management UI, monitor_queues.py o la purga de
 * rabbit-admin-api) se desactiva con PEDIDOS360_DLQ_CONSUMIDOR=false.
 */
@Component
public class DlqConsumer {

    private static final Logger log = LoggerFactory.getLogger(DlqConsumer.class);

    @RabbitListener(
            id = "pedidos360-dlq",
            queues = {
                RabbitMQConfig.NOTIFICACIONES_DLQ,
                RabbitMQConfig.COCINA_DLQ,
                RabbitMQConfig.DOCUMENTOS_DLQ
            },
            autoStartup = "${pedidos360.dlq.consumidor-habilitado:true}")
    public void registrar(Message mensaje) {
        log.error(describir(mensaje));
    }

    /** Línea de log del mensaje muerto; separada para poder probarla sin broker. */
    static String describir(Message mensaje) {
        MessageProperties propiedades = mensaje.getMessageProperties();
        String dlq = propiedades.getConsumerQueue();
        String cuerpo = new String(mensaje.getBody(), StandardCharsets.UTF_8);
        Object intentos = propiedades.getHeaders().get(RabbitMQConfig.HEADER_INTENTOS);

        String origen = "desconocida";
        String motivo = "desconocido";
        Object veces = 1;
        String routingKey = propiedades.getReceivedRoutingKey();
        List<Map<String, ?>> xDeath = propiedades.getXDeathHeader();
        if (xDeath != null && !xDeath.isEmpty()) {
            // La primera entrada es la muerte más reciente.
            Map<String, ?> ultima = xDeath.get(0);
            origen = String.valueOf(ultima.get("queue"));
            motivo = String.valueOf(ultima.get("reason"));
            veces = ultima.get("count") == null ? 1 : ultima.get("count");
            if (ultima.get("routing-keys") instanceof List<?> claves && !claves.isEmpty()) {
                routingKey = String.valueOf(claves.get(0));
            }
        }

        return String.format(
                "[DLQ] mensaje no entregado | dlq=%s | cola-origen=%s | motivo=%s | "
                        + "veces=%s | routing-key=%s | intentos=%s | evento=%s",
                dlq, origen, motivo, veces, routingKey,
                intentos == null ? "-" : intentos, cuerpo);
    }
}
