package cl.duoc.dsy1107.kafkaadminapi.service;

import cl.duoc.dsy1107.kafkaadminapi.dto.ClusterResponse;
import cl.duoc.dsy1107.kafkaadminapi.dto.ConfiguracionesEditables;
import cl.duoc.dsy1107.kafkaadminapi.dto.GrupoResumen;
import cl.duoc.dsy1107.kafkaadminapi.dto.LagResponse;
import cl.duoc.dsy1107.kafkaadminapi.dto.Nombres;
import cl.duoc.dsy1107.kafkaadminapi.dto.TopicoRequest;
import cl.duoc.dsy1107.kafkaadminapi.dto.TopicoResumen;
import cl.duoc.dsy1107.kafkaadminapi.exception.AdminKafkaException;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Reglas del administrador de Kafka (EP5: administración por código).
 *
 * Valida entradas, aplica defaults y protege la topología del laboratorio:
 * sensores-temperatura, sensores-alertas, sus DLT y __consumer_offsets se
 * pueden consultar, pero no eliminar ni modificar.
 */
@Service
public class KafkaAdminService {

    private final KafkaAdminPort puerto;
    private final Pattern topologiaProtegida;
    private final int particionesDefecto;
    private final int replicasDefecto;
    private final long retencionDefecto;

    public KafkaAdminService(
            KafkaAdminPort puerto,
            @Value("${kafka-admin.topologia-protegida:^sensores-(temperatura|alertas)(\\.DLT)?$|^__consumer_offsets$}")
            String topologiaProtegida,
            @Value("${kafka-admin.particiones:3}") int particionesDefecto,
            @Value("${kafka-admin.replicas:1}") int replicasDefecto,
            @Value("${kafka-admin.retencion-ms:86400000}") long retencionDefecto) {
        this.puerto = puerto;
        this.topologiaProtegida = Pattern.compile(topologiaProtegida);
        this.particionesDefecto = particionesDefecto;
        this.replicasDefecto = replicasDefecto;
        this.retencionDefecto = retencionDefecto;
    }

    public ClusterResponse describirCluster() {
        return puerto.describirCluster();
    }

    public List<TopicoResumen> listarTopicos() {
        return puerto.listarTopicos();
    }

    public TopicoResumen describirTopico(String nombre) {
        validarNombre(nombre);
        return puerto.describirTopico(nombre);
    }

    public void crearTopico(TopicoRequest solicitud) {
        validarNombre(solicitud.nombre());
        int particiones = solicitud.particiones() == null
                ? particionesDefecto : solicitud.particiones();
        int replicas = solicitud.replicas() == null
                ? replicasDefecto : solicitud.replicas();
        long retencion = solicitud.retencionMs() == null
                ? retencionDefecto : solicitud.retencionMs();

        if (particiones < 1) {
            throw new AdminKafkaException(
                    "particiones debe ser mayor o igual a 1", HttpStatus.BAD_REQUEST);
        }
        if (replicas < 1) {
            throw new AdminKafkaException(
                    "replicas debe ser mayor o igual a 1", HttpStatus.BAD_REQUEST);
        }
        if (retencion < 60000) {
            throw new AdminKafkaException(
                    "retencionMs debe ser al menos 60000", HttpStatus.BAD_REQUEST);
        }
        puerto.crearTopico(solicitud.nombre(), particiones, replicas, retencion);
    }

    public void eliminarTopico(String nombre) {
        validarModificable(nombre);
        puerto.eliminarTopico(nombre);
    }

    /** Fija las configuraciones indicadas (por ejemplo retention.ms) en un topic. */
    public void modificarConfiguraciones(String nombre, Map<String, String> configuraciones) {
        validarModificable(nombre);
        if (configuraciones == null || configuraciones.isEmpty()) {
            throw new AdminKafkaException(
                    "configuraciones debe tener al menos una clave", HttpStatus.BAD_REQUEST);
        }
        configuraciones.forEach((clave, valor) -> {
            validarClave(clave);
            if (valor == null || valor.isBlank()) {
                throw new AdminKafkaException(
                        "El valor de " + clave + " no puede estar vacío", HttpStatus.BAD_REQUEST);
            }
        });
        puerto.modificarConfiguraciones(nombre, configuraciones);
    }

    /** Quita el override de una configuración: el topic vuelve al default del broker. */
    public void eliminarConfiguracion(String nombre, String clave) {
        validarModificable(nombre);
        validarClave(clave);
        puerto.eliminarConfiguracion(nombre, clave);
    }

    /** Aumenta las particiones; Kafka no permite reducirlas. */
    public void aumentarParticiones(String nombre, int particiones) {
        validarModificable(nombre);
        int actuales = puerto.describirTopico(nombre).particiones();
        if (particiones <= actuales) {
            throw new AdminKafkaException(
                    "El topic " + nombre + " ya tiene " + actuales + " particiones; "
                            + "solo se pueden aumentar",
                    HttpStatus.BAD_REQUEST);
        }
        puerto.aumentarParticiones(nombre, particiones);
    }

    public List<GrupoResumen> listarGrupos() {
        return puerto.listarGrupos();
    }

    public LagResponse lag(String grupo) {
        validarNombre(grupo);
        return puerto.lag(grupo);
    }

    private void validarModificable(String nombre) {
        validarNombre(nombre);
        if (topologiaProtegida.matcher(nombre).matches()) {
            throw new AdminKafkaException(
                    "El topic " + nombre + " pertenece a la topología del laboratorio; "
                            + "solo se puede consultar",
                    HttpStatus.CONFLICT);
        }
    }

    private static void validarClave(String clave) {
        if (clave == null || !ConfiguracionesEditables.CLAVES.contains(clave)) {
            throw new AdminKafkaException(
                    "Configuración no editable: " + clave + ". Permitidas: "
                            + new TreeSet<>(ConfiguracionesEditables.CLAVES),
                    HttpStatus.BAD_REQUEST);
        }
    }

    private static void validarNombre(String nombre) {
        if (nombre == null || !nombre.matches(Nombres.PATRON)) {
            throw new AdminKafkaException("nombre " + Nombres.MENSAJE, HttpStatus.BAD_REQUEST);
        }
    }
}
