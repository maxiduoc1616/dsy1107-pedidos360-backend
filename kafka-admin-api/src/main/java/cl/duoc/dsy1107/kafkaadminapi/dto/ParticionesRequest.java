package cl.duoc.dsy1107.kafkaadminapi.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Nuevo total de particiones de un topic. Kafka solo permite aumentarlas:
 * reducirlas obligaría a mover o perder mensajes.
 */
public record ParticionesRequest(
        @NotNull(message = "particiones es obligatorio")
        @Min(value = 1, message = "particiones debe ser mayor o igual a 1")
        @Max(value = 1000, message = "particiones no puede superar 1000")
        Integer particiones) {
}
