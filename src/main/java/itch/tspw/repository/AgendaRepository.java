package itch.tspw.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import itch.tspw.model.Agenda;

public interface AgendaRepository extends JpaRepository<Agenda, Integer> {

    List<Agenda> findByEstatus(Integer estatus);

    List<Agenda> findByEventoIdAndEstatus(Integer eventoId, Integer estatus);

    // Portada pública: horarios que todavía no terminan (presentes y futuros)
    List<Agenda> findByEstatusAndFechaFinGreaterThanEqualOrderByFechaInicioAscHoraInicioAsc(Integer estatus, LocalDate fecha);

    // Verifica traslape de rango de fechas y rango de horas en el mismo espacio
    @Query("SELECT COUNT(a) > 0 FROM Agenda a " +
           "WHERE a.espacio.id = :espacioId " +
           "AND a.estatus = 1 " +
           "AND a.estadoDisponibilidad <> 'CANCELADO' " +
           "AND (:idExcluir IS NULL OR a.id <> :idExcluir) " +
           "AND (a.fechaInicio <= :fechaFin AND a.fechaFin >= :fechaInicio) " +
           "AND (a.horaInicio < :horaFin AND a.horaFin > :horaInicio)")
    boolean existeTraslape(@Param("espacioId") Integer espacioId,
                           @Param("fechaInicio") LocalDate fechaInicio,
                           @Param("fechaFin") LocalDate fechaFin,
                           @Param("horaInicio") LocalTime horaInicio,
                           @Param("horaFin") LocalTime horaFin,
                           @Param("idExcluir") Integer idExcluir);

    // Busca registro inactivo idéntico para reactivarlo (Regla de borrado lógico)
    @Query("SELECT a FROM Agenda a " +
           "WHERE a.espacio.id = :espacioId " +
           "AND a.fechaInicio = :fechaInicio " +
           "AND a.fechaFin = :fechaFin " +
           "AND a.horaInicio = :horaInicio " +
           "AND a.horaFin = :horaFin " +
           "AND a.estatus = 0")
    Optional<Agenda> buscarInactivoExacto(@Param("espacioId") Integer espacioId,
                                          @Param("fechaInicio") LocalDate fechaInicio,
                                          @Param("fechaFin") LocalDate fechaFin,
                                          @Param("horaInicio") LocalTime horaInicio,
                                          @Param("horaFin") LocalTime horaFin);
}