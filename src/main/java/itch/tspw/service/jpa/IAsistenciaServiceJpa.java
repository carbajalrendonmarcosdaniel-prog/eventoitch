package itch.tspw.service.jpa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import itch.tspw.model.Asistencia;
import itch.tspw.model.Asistencia.MetodoValidacion;

public interface IAsistenciaServiceJpa {
    List<Asistencia> listarActivas();
    List<Asistencia> listarPorEvento(Integer eventoId);
    // fechaAsistencia solo se toma en cuenta en modo de prueba; normalmente se usa el día actual.
    // Si se indica eventoId, el QR debe pertenecer a ese evento (pase de lista por evento).
    Asistencia registrarPorQR(String codigoHash, LocalDate fechaAsistencia, Integer eventoId);
    Asistencia registrarManual(Integer inscripcionId, LocalDate fechaAsistencia);
    boolean isModoPrueba();
    // Portal del estudiante: su propia asistencia
    List<Asistencia> listarDe(String numeroControl);
    Asistencia buscarPorId(Integer id);
    Asistencia actualizar(Integer id, Boolean asistio, MetodoValidacion metodo, LocalDateTime fechaHoraEntrada);
    void eliminarLogico(Integer id);
}
