package cl.duoc.dsy1107.kafkaadminapi.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.duoc.dsy1107.kafkaadminapi.dto.LagResponse;
import cl.duoc.dsy1107.kafkaadminapi.dto.TopicoRequest;
import cl.duoc.dsy1107.kafkaadminapi.dto.TopicoResumen;
import cl.duoc.dsy1107.kafkaadminapi.exception.AdminKafkaException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Reglas del administrador sin Spring ni broker. */
class KafkaAdminServiceTests {

    private static final String PROTEGIDA =
            "^sensores-(temperatura|alertas)(\\.DLT)?$|^__consumer_offsets$";

    private final KafkaAdminPort port = mock(KafkaAdminPort.class);
    private final KafkaAdminService service =
            new KafkaAdminService(port, PROTEGIDA, 3, 1, 86400000L);

    @Test
    void crearTopicoSinValoresUsaDefaults() {
        service.crearTopico(new TopicoRequest("lab.auditoria", null, null, null));

        verify(port).crearTopico("lab.auditoria", 3, 1, 86400000L);
    }

    @Test
    void crearTopicoConValoresRespetaLaSolicitud() {
        service.crearTopico(new TopicoRequest("lab.auditoria", 6, 3, 3600000L));

        verify(port).crearTopico("lab.auditoria", 6, 3, 3600000L);
    }

    @Test
    void eliminarTopicoProtegidoDevuelve409() {
        assertThatThrownBy(() -> service.eliminarTopico("sensores-temperatura"))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);

        verify(port, never()).eliminarTopico("sensores-temperatura");
    }

    @Test
    void eliminarDltProtegidoDevuelve409() {
        assertThatThrownBy(() -> service.eliminarTopico("sensores-alertas.DLT"))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void eliminarTopicoNoProtegidoDelegaEnElPuerto() {
        service.eliminarTopico("lab.auditoria");

        verify(port).eliminarTopico("lab.auditoria");
    }

    @Test
    void nombreInvalidoDevuelve400() {
        assertThatThrownBy(() -> service.describirTopico("topic con espacios"))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void particionesCeroDevuelve400() {
        assertThatThrownBy(() ->
                service.crearTopico(new TopicoRequest("lab.auditoria", 0, null, null)))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void lagDelegaEnElPuerto() {
        LagResponse respuesta = new LagResponse("grupo-monitor-s13", 0L, List.of());
        when(port.lag("grupo-monitor-s13")).thenReturn(respuesta);

        assertThat(service.lag("grupo-monitor-s13")).isSameAs(respuesta);
    }

    @Test
    void modificarConfiguracionPermitidaDelegaEnElPuerto() {
        Map<String, String> cambios = Map.of("retention.ms", "3600000");

        service.modificarConfiguraciones("lab.auditoria", cambios);

        verify(port).modificarConfiguraciones("lab.auditoria", cambios);
    }

    @Test
    void modificarConfiguracionNoEditableDevuelve400() {
        assertThatThrownBy(() -> service.modificarConfiguraciones(
                "lab.auditoria", Map.of("unclean.leader.election.enable", "true")))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(port, never()).modificarConfiguraciones(
                "lab.auditoria", Map.of("unclean.leader.election.enable", "true"));
    }

    @Test
    void modificarConfiguracionConValorVacioDevuelve400() {
        assertThatThrownBy(() -> service.modificarConfiguraciones(
                "lab.auditoria", Map.of("retention.ms", " ")))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void modificarTopicoProtegidoDevuelve409() {
        assertThatThrownBy(() -> service.modificarConfiguraciones(
                "sensores-temperatura", Map.of("retention.ms", "3600000")))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void eliminarConfiguracionDelegaEnElPuerto() {
        service.eliminarConfiguracion("lab.auditoria", "retention.ms");

        verify(port).eliminarConfiguracion("lab.auditoria", "retention.ms");
    }

    @Test
    void aumentarParticionesDelegaEnElPuerto() {
        when(port.describirTopico("lab.auditoria")).thenReturn(topico("lab.auditoria", 3));

        service.aumentarParticiones("lab.auditoria", 6);

        verify(port).aumentarParticiones("lab.auditoria", 6);
    }

    @Test
    void reducirOMantenerParticionesDevuelve400() {
        when(port.describirTopico("lab.auditoria")).thenReturn(topico("lab.auditoria", 3));

        assertThatThrownBy(() -> service.aumentarParticiones("lab.auditoria", 3))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(port, never()).aumentarParticiones("lab.auditoria", 3);
    }

    @Test
    void aumentarParticionesDeTopicoProtegidoDevuelve409() {
        assertThatThrownBy(() -> service.aumentarParticiones("sensores-alertas", 6))
                .isInstanceOf(AdminKafkaException.class)
                .extracting(e -> ((AdminKafkaException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);

        verify(port, never()).aumentarParticiones("sensores-alertas", 6);
    }

    private static TopicoResumen topico(String nombre, int particiones) {
        return new TopicoResumen(nombre, particiones, 1, List.of(), Map.of());
    }
}
