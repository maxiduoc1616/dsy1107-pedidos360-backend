package cl.duoc.dsy1107.kafkaadminapi.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.Map;

/**
 * Modificación de configuraciones de un topic, por ejemplo
 * {"configuraciones": {"retention.ms": "3600000", "cleanup.policy": "delete"}}.
 * Solo se aceptan las claves de {@link ConfiguracionesEditables}.
 */
public record ConfiguracionRequest(
        @NotEmpty(message = "configuraciones debe tener al menos una clave")
        Map<String, String> configuraciones) {
}
