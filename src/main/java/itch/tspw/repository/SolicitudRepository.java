package itch.tspw.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Solicitud;
import itch.tspw.model.Solicitud.EstadoSolicitud;
import itch.tspw.model.Solicitud.TipoSolicitud;

public interface SolicitudRepository extends JpaRepository<Solicitud, Integer> {

    List<Solicitud> findByEstatusOrderByFechaSolicitudDesc(Integer estatus);

    List<Solicitud> findByEstadoAndEstatusOrderByFechaSolicitudAsc(EstadoSolicitud estado, Integer estatus);

    long countByEstadoAndEstatus(EstadoSolicitud estado, Integer estatus);

    // Las solicitudes de un usuario (portal)
    List<Solicitud> findByUsuarioIdAndEstatusOrderByFechaSolicitudDesc(Integer usuarioId, Integer estatus);

    // Para no repetir una solicitud de inscripción pendiente al mismo evento
    boolean existsByUsuarioIdAndEventoIdAndTipoAndEstadoAndEstatus(Integer usuarioId, Integer eventoId,
            TipoSolicitud tipo, EstadoSolicitud estado, Integer estatus);
}
