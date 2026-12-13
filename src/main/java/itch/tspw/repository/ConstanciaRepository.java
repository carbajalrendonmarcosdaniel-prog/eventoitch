package itch.tspw.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Constancia;

public interface ConstanciaRepository extends JpaRepository<Constancia, Integer> {

    List<Constancia> findByEstatusOrderByFechaEmisionDesc(Integer estatus);

    List<Constancia> findByEventoIdAndEstatusOrderByEstudianteAsc(Integer eventoId, Integer estatus);

    Optional<Constancia> findByFolioUnicoAndEstatus(String folioUnico, Integer estatus);

    // Para reactivar una constancia dada de baja en lugar de duplicarla
    Optional<Constancia> findByInscripcionId(Integer inscripcionId);

    // Constancias de un participante (portal), por su número de control o RFC
    List<Constancia> findByInscripcion_NumeroControlIgnoreCaseAndEstatusOrderByFechaEmisionDesc(String numeroControl, Integer estatus);
}
