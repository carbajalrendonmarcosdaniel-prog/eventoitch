package itch.tspw.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Asistencia;

public interface AsistenciaRepository extends JpaRepository<Asistencia, Integer> {

    List<Asistencia> findByEstatusOrderByFechaHoraEntradaDesc(Integer estatus);

    List<Asistencia> findByEventoIdAndEstatusOrderByFechaAsistenciaAscFechaHoraEntradaAsc(Integer eventoId, Integer estatus);

    boolean existsByInscripcionIdAndFechaAsistenciaAndEstatus(Integer inscripcionId, LocalDate fechaAsistencia, Integer estatus);

    // Días en que el participante sí asistió (para constancias y reportes)
    long countByInscripcionIdAndAsistioTrueAndEstatus(Integer inscripcionId, Integer estatus);

    long countByEventoIdAndAsistioTrueAndEstatus(Integer eventoId, Integer estatus);

    Optional<Asistencia> findByInscripcionIdAndFechaAsistencia(Integer inscripcionId, LocalDate fechaAsistencia);

    // Asistencia de un participante (portal del estudiante)
    List<Asistencia> findByInscripcion_NumeroControlIgnoreCaseAndEstatusOrderByFechaAsistenciaDesc(String numeroControl, Integer estatus);

    // Reportes: asistencias de un rango de fechas (consulta JPA derivada)
    List<Asistencia> findByFechaAsistenciaBetweenAndEstatus(LocalDate desde, LocalDate hasta, Integer estatus);
}
