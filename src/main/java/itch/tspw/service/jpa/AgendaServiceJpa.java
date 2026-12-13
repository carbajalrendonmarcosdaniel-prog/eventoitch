package itch.tspw.service.jpa;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import itch.tspw.model.Agenda;
import itch.tspw.model.DiaHabilitado;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.DiaHabilitadoRepository;

@Service
public class AgendaServiceJpa implements IAgendaServiceJpa {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // Horario institucional para eventos (lunes a viernes) y duración mínima.
    // Con inicio mínimo a las 07:00 el pase de lista abre a las 06:30 (30 min antes).
    public static final LocalTime HORA_MINIMA = LocalTime.of(7, 0);
    public static final LocalTime HORA_MAXIMA = LocalTime.of(20, 0);
    public static final int DURACION_MINIMA_MIN = 30;

    @Autowired
    private AgendaRepository repoAgenda;

    @Autowired
    private DiaHabilitadoRepository repoDiaHabilitado;

    @Override
    public List<Agenda> buscarTodas() {
        return repoAgenda.findByEstatus(1);
    }

    @Override
    public Agenda buscarPorId(Integer id) {
        return repoAgenda.findById(id).orElse(null);
    }

    @Override
    public boolean existeTraslape(Agenda agenda) {
        if (agenda.getEspacio() == null || agenda.getFechaInicio() == null || agenda.getFechaFin() == null
                || agenda.getHoraInicio() == null || agenda.getHoraFin() == null) {
            return false;
        }
        return repoAgenda.existeTraslape(
                agenda.getEspacio().getId(),
                agenda.getFechaInicio(),
                agenda.getFechaFin(),
                agenda.getHoraInicio(),
                agenda.getHoraFin(),
                agenda.getId());
    }

    @Override
    public void guardar(Agenda agenda) {
        // 1. Validar que las fechas estén presentes y Fecha Fin >= Fecha Inicio
        if (agenda.getFechaInicio() == null || agenda.getFechaFin() == null) {
            throw new IllegalArgumentException("Debe especificar la fecha de inicio y la fecha de fin.");
        }
        if (agenda.getFechaFin().isBefore(agenda.getFechaInicio())) {
            throw new IllegalArgumentException("La fecha de fin no puede ser anterior a la fecha de inicio.");
        }

        // 2. Validar que la hora de fin sea posterior a la hora de inicio
        if (agenda.getHoraInicio() == null || agenda.getHoraFin() == null ||
            !agenda.getHoraFin().isAfter(agenda.getHoraInicio())) {
            throw new IllegalArgumentException("La hora de fin debe ser posterior a la hora de inicio.");
        }

        // 3. Reglas de calendario (pasado, fin de semana, horario). Se repiten aquí para que
        //    ningún camino pueda guardar una agenda inválida aunque no pase por el controlador.
        Agenda original = (agenda.getId() != null) ? repoAgenda.findById(agenda.getId()).orElse(null) : null;
        String errorCalendario = validarCalendario(agenda, original);
        if (errorCalendario != null) {
            throw new IllegalArgumentException(errorCalendario);
        }

        // 4. Validar traslape de fechas y horarios en el mismo espacio
        if (existeTraslape(agenda)) {
            throw new IllegalArgumentException("El espacio seleccionado ya está reservado en ese rango de fechas y horario.");
        }

        // 5. Si es un registro nuevo pero ya existía uno inactivo exacto, se reactiva
        if (agenda.getId() == null) {
            Optional<Agenda> inactivo = repoAgenda.buscarInactivoExacto(
                    agenda.getEspacio().getId(),
                    agenda.getFechaInicio(),
                    agenda.getFechaFin(),
                    agenda.getHoraInicio(),
                    agenda.getHoraFin());
            if (inactivo.isPresent()) {
                Agenda existente = inactivo.get();
                existente.setEvento(agenda.getEvento());
                existente.setEstadoDisponibilidad(agenda.getEstadoDisponibilidad());
                existente.setEstatus(1);
                repoAgenda.save(existente);
                return;
            }
        }

        agenda.setEstatus(1);
        repoAgenda.save(agenda);
    }

    // Borrado lógico: estatus = 0
    @Override
    public void eliminar(Integer id) {
        repoAgenda.findById(id).ifPresent(a -> {
            a.setEstatus(0);
            repoAgenda.save(a);
        });
    }

    @Override
    public String validarCalendario(Agenda agenda, Agenda original) {
        if (agenda.getFechaInicio() == null || agenda.getFechaFin() == null
                || agenda.getHoraInicio() == null || agenda.getHoraFin() == null) {
            return null; // el controlador ya avisa de los campos faltantes
        }

        // En edición, si no se tocaron fecha ni horario se respeta lo ya registrado
        boolean cambioHorario = original == null
                || !agenda.getFechaInicio().equals(original.getFechaInicio())
                || !agenda.getFechaFin().equals(original.getFechaFin())
                || !agenda.getHoraInicio().equals(original.getHoraInicio())
                || !agenda.getHoraFin().equals(original.getHoraFin());
        if (!cambioHorario) {
            return null;
        }

        // 0. Horario institucional y duración mínima
        if (agenda.getHoraInicio().isBefore(HORA_MINIMA) || agenda.getHoraFin().isAfter(HORA_MAXIMA)) {
            return "Los eventos se agendan entre las " + HORA_MINIMA + " y las " + HORA_MAXIMA
                    + " (horario de operación del plantel).";
        }
        if (agenda.getHoraInicio().plusMinutes(DURACION_MINIMA_MIN).isAfter(agenda.getHoraFin())) {
            return "El evento debe durar al menos " + DURACION_MINIMA_MIN + " minutos.";
        }

        // 1. No se puede agendar en el pasado
        LocalDateTime inicio = LocalDateTime.of(agenda.getFechaInicio(), agenda.getHoraInicio());
        if (inicio.isBefore(LocalDateTime.now())) {
            return "No se puede agendar en una fecha u hora que ya pasó ("
                    + agenda.getFechaInicio().format(FMT) + " " + agenda.getHoraInicio() + ").";
        }

        // 2. El evento no puede EMPEZAR ni TERMINAR en un fin de semana no habilitado.
        //    Si el rango cruza un fin de semana (p. ej. viernes a lunes) sí se permite:
        //    esos sábados y domingos simplemente no cuentan como días del evento.
        List<String> bloqueados = new ArrayList<>();
        if (!esDiaActivo(agenda.getFechaInicio())) {
            bloqueados.add("inicia en " + nombreDia(agenda.getFechaInicio()));
        }
        if (!agenda.getFechaFin().equals(agenda.getFechaInicio()) && !esDiaActivo(agenda.getFechaFin())) {
            bloqueados.add("termina en " + nombreDia(agenda.getFechaFin()));
        }
        if (!bloqueados.isEmpty()) {
            return "No se agendan eventos en fin de semana: el evento " + String.join(" y ", bloqueados)
                    + ". Si el evento abarca un fin de semana, inicia y termina en día hábil (esos días no cuentan), "
                    + "o el administrador puede habilitar el día en Agenda > Días habilitados.";
        }
        return null;
    }

    private static String nombreDia(LocalDate d) {
        return (d.getDayOfWeek() == DayOfWeek.SATURDAY ? "sábado " : "domingo ") + d.format(FMT);
    }

    @Override
    public boolean esDiaActivo(LocalDate dia) {
        DayOfWeek dow = dia.getDayOfWeek();
        if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
            return true;
        }
        return repoDiaHabilitado.existsByFechaAndEstatus(dia, 1);
    }

    @Override
    public long contarDiasActivos(LocalDate desde, LocalDate hasta) {
        long total = 0;
        for (LocalDate d = desde; !d.isAfter(hasta); d = d.plusDays(1)) {
            if (esDiaActivo(d)) {
                total++;
            }
        }
        return total;
    }

    @Override
    public LocalDate primerDiaActivo(LocalDate desde, LocalDate hasta) {
        for (LocalDate d = desde; !d.isAfter(hasta); d = d.plusDays(1)) {
            if (esDiaActivo(d)) {
                return d;
            }
        }
        return null;
    }

    @Override
    public List<Agenda> listarPresentesYFuturas() {
        LocalDate hoy = LocalDate.now();
        LocalTime ahora = LocalTime.now();
        return repoAgenda.findByEstatusAndFechaFinGreaterThanEqualOrderByFechaInicioAscHoraInicioAsc(1, hoy).stream()
                .filter(a -> a.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.CANCELADO
                        && a.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.FINALIZADO)
                .filter(a -> a.getEvento() != null && a.getEvento().getEstatus() == 1
                        && !"CANCELADO".equalsIgnoreCase(a.getEvento().getEstado())
                        && !"FINALIZADO".equalsIgnoreCase(a.getEvento().getEstado()))
                // Si el último día es hoy y ya pasó la hora de fin, el evento ya no es "presente"
                .filter(a -> a.getFechaFin().isAfter(hoy) || a.getHoraFin().isAfter(ahora))
                .toList();
    }

    @Override
    public List<DiaHabilitado> listarDiasHabilitados() {
        return repoDiaHabilitado.findByEstatusOrderByFechaAsc(1);
    }

    @Override
    public void habilitarDia(LocalDate fecha, String motivo) {
        if (fecha == null) {
            throw new IllegalArgumentException("Debes indicar la fecha a habilitar.");
        }
        DayOfWeek dow = fecha.getDayOfWeek();
        if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
            throw new IllegalArgumentException("El " + fecha.format(FMT)
                    + " es día hábil; solo hace falta habilitar sábados o domingos.");
        }
        if (fecha.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("No se puede habilitar una fecha que ya pasó.");
        }
        // Si ya existía (activa o dada de baja) se reutiliza el registro: regla de estatus 0 -> 1
        DiaHabilitado d = repoDiaHabilitado.findByFecha(fecha).orElseGet(DiaHabilitado::new);
        if (d.getId() != null && d.getEstatus() == 1) {
            throw new IllegalArgumentException("El " + fecha.format(FMT) + " ya está habilitado.");
        }
        d.setFecha(fecha);
        d.setMotivo(motivo);
        d.setEstatus(1);
        repoDiaHabilitado.save(d);
    }

    // Borrado lógico: estatus = 0
    @Override
    public void deshabilitarDia(Integer id) {
        repoDiaHabilitado.findById(id).ifPresent(d -> {
            d.setEstatus(0);
            repoDiaHabilitado.save(d);
        });
    }

    @Override
    public List<Agenda> buscarAgendas(LocalDate fechaEspecifica, LocalDate fechaInicio, LocalDate fechaFin,
                                      LocalTime horaEspecifica, LocalTime horaInicio, LocalTime horaFin,
                                      String nombreEvento, String nombreEspacio) {
        return repoAgenda.findByEstatus(1).stream()
                // Fecha específica: el día debe caer dentro del rango de la agenda
                .filter(a -> fechaEspecifica == null
                        || (!fechaEspecifica.isBefore(a.getFechaInicio()) && !fechaEspecifica.isAfter(a.getFechaFin())))
                // Rango de fechas: la agenda debe traslaparse con el rango buscado
                .filter(a -> fechaInicio == null || !a.getFechaFin().isBefore(fechaInicio))
                .filter(a -> fechaFin == null || !a.getFechaInicio().isAfter(fechaFin))
                // Hora específica: dentro del horario de la agenda
                .filter(a -> horaEspecifica == null
                        || (!horaEspecifica.isBefore(a.getHoraInicio()) && horaEspecifica.isBefore(a.getHoraFin())))
                // Rango de horas: traslape con el horario buscado
                .filter(a -> horaInicio == null || a.getHoraFin().isAfter(horaInicio))
                .filter(a -> horaFin == null || a.getHoraInicio().isBefore(horaFin))
                .filter(a -> nombreEvento == null || nombreEvento.isBlank()
                        || (a.getEvento() != null && a.getEvento().getTitulo() != null
                            && a.getEvento().getTitulo().toLowerCase().contains(nombreEvento.trim().toLowerCase())))
                .filter(a -> nombreEspacio == null || nombreEspacio.isBlank()
                        || (a.getEspacio() != null && a.getEspacio().getNombre() != null
                            && a.getEspacio().getNombre().toLowerCase().contains(nombreEspacio.trim().toLowerCase())))
                .toList();
    }
}
