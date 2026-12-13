package itch.tspw.service.jpa;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import itch.tspw.model.Agenda;
import itch.tspw.model.DiaHabilitado;

public interface IAgendaServiceJpa {
    List<Agenda> buscarTodas();
    Agenda buscarPorId(Integer id);
    boolean existeTraslape(Agenda agenda);
    void guardar(Agenda agenda);
    void eliminar(Integer id);
    List<Agenda> buscarAgendas(LocalDate fechaEspecifica, LocalDate fechaInicio, LocalDate fechaFin,
                               LocalTime horaEspecifica, LocalTime horaInicio, LocalTime horaFin,
                               String nombreEvento, String nombreEspacio);

    // Reglas de calendario: sin fechas pasadas y sin sábados/domingos salvo días habilitados.
    // Devuelve el mensaje de error o null si la agenda es válida. 'original' es null si es nueva.
    String validarCalendario(Agenda agenda, Agenda original);

    // Día en que sí se realizan eventos: lunes a viernes, o sábado/domingo habilitado por el administrador.
    // Un rango que cruza un fin de semana es válido: esos días simplemente no cuentan.
    boolean esDiaActivo(LocalDate dia);
    long contarDiasActivos(LocalDate desde, LocalDate hasta);
    // Primer día activo dentro del rango (null si no hay ninguno)
    LocalDate primerDiaActivo(LocalDate desde, LocalDate hasta);

    // Eventos presentes y futuros para la portada pública (sin cancelados)
    List<Agenda> listarPresentesYFuturas();

    // Excepciones de fin de semana habilitadas por el administrador
    List<DiaHabilitado> listarDiasHabilitados();
    void habilitarDia(LocalDate fecha, String motivo);
    void deshabilitarDia(Integer id);
}