package cl.duoc.dsy1107.kafkaadminapi.service;

import cl.duoc.dsy1107.kafkaadminapi.dto.ClusterResponse;
import cl.duoc.dsy1107.kafkaadminapi.dto.GrupoResumen;
import cl.duoc.dsy1107.kafkaadminapi.dto.LagResponse;
import cl.duoc.dsy1107.kafkaadminapi.dto.TopicoResumen;
import java.util.List;
import java.util.Map;

/**
 * Puerto de administración: permite probar las reglas de negocio sin un broker
 * y deja el AdminClient aislado en el adaptador.
 */
public interface KafkaAdminPort {

    ClusterResponse describirCluster();

    List<TopicoResumen> listarTopicos();

    TopicoResumen describirTopico(String nombre);

    void crearTopico(String nombre, int particiones, int replicas, long retencionMs);

    void eliminarTopico(String nombre);

    /** Fija (SET) cada configuración indicada; las demás quedan igual. */
    void modificarConfiguraciones(String nombre, Map<String, String> configuraciones);

    /** Elimina el override de la configuración: vuelve al default del broker. */
    void eliminarConfiguracion(String nombre, String clave);

    /** Aumenta el total de particiones del topic. */
    void aumentarParticiones(String nombre, int particiones);

    List<GrupoResumen> listarGrupos();

    LagResponse lag(String grupo);
}
