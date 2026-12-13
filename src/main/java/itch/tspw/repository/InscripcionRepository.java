package itch.tspw.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Inscripcion;
import itch.tspw.model.Inscripcion.EstadoInscripcion;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Integer> {

    List<Inscripcion> findByEstatusOrderByFechaInscripcionDesc(Integer estatus);

    List<Inscripcion> findByEventoIdAndEstatusOrderByFechaInscripcionAsc(Integer eventoId, Integer estatus);

    List<Inscripcion> findByEventoIdAndEstadoAndEstatus(Integer eventoId, EstadoInscripcion estado, Integer estatus);

    long countByEventoIdAndEstadoAndEstatus(Integer eventoId, EstadoInscripcion estado, Integer estatus);

    // Obtiene al primer alumno en lista de espera (FIFO) cuando alguien cancela
    Optional<Inscripcion> findFirstByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(
            Integer eventoId, EstadoInscripcion estado, Integer estatus);

    // Para detectar si el alumno ya tenía registro (activo o inactivo) en el evento
    Optional<Inscripcion> findFirstByEventoIdAndEstudianteIgnoreCase(Integer eventoId, String estudiante);

    Optional<Inscripcion> findFirstByEventoIdAndNumeroControlIgnoreCase(Integer eventoId, String numeroControl);

    // Relación inscripción -> usuario registrado
    Optional<Inscripcion> findFirstByEventoIdAndUsuarioId(Integer eventoId, Integer usuarioId);

    // Inscripciones de un participante (portal)
    List<Inscripcion> findByNumeroControlIgnoreCaseAndEstatusOrderByFechaInscripcionDesc(String numeroControl, Integer estatus);
}
