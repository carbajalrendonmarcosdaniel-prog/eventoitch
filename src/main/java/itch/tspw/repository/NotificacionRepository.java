package itch.tspw.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Notificacion;

public interface NotificacionRepository extends JpaRepository<Notificacion, Integer> {

    List<Notificacion> findByEstatusOrderByFechaEnvioDesc(Integer estatus);

    long countByLeidoFalseAndEstatus(Integer estatus);

    // Notificaciones de un usuario (portal del estudiante)
    List<Notificacion> findByNumeroControlIgnoreCaseAndEstatusOrderByFechaEnvioDesc(String numeroControl, Integer estatus);

    long countByNumeroControlIgnoreCaseAndLeidoFalseAndEstatus(String numeroControl, Integer estatus);
}
