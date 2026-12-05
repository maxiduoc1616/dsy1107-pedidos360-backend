package cl.duoc.dsy1107.kafkaadminapi.dto;

import java.util.Set;

/**
 * Configuraciones de topic que el administrador permite modificar o eliminar
 * (volver al valor por defecto del broker). El resto se consulta, pero no se
 * cambia por REST, para no exponer ajustes internos del broker.
 */
public final class ConfiguracionesEditables {

    public static final Set<String> CLAVES = Set.of(
            "retention.ms",
            "retention.bytes",
            "cleanup.policy",
            "delete.retention.ms",
            "min.insync.replicas",
            "max.message.bytes",
            "segment.ms",
            "segment.bytes");

    private ConfiguracionesEditables() {
    }
}
