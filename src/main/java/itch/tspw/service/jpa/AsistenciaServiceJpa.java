package itch.tspw.service.jpa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import itch.tspw.model.Agenda;
import itch.tspw.model.Asistencia;
import itch.tspw.model.Asistencia.MetodoValidacion;
import itch.tspw.model.CodigoQR;
import itch.tspw.model.Inscripcion;
import itch.tspw.model.Inscripcion.EstadoInscripcion;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.AsistenciaRepository;
import itch.tspw.repository.CodigoQRRepository;
import itch.tspw.repository.InscripcionRepository;

@Service
public class AsistenciaServiceJpa implements IAsistenciaServiceJpa {

    // El pase de lista se abre estos minutos antes de la hora de inicio del evento
    private static final int MINUTOS_ANTES = 30;
    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm");

    // Solo para pruebas: permite registrar asistencia de días pasados y fuera de horario
    @Value("${eventoitch.asistencia.modo-prueba:false}")
    private boolean modoPrueba;

    @Autowired
    private AsistenciaRepository repoAsistencia;

    @Autowired
    private CodigoQRRepository repoQR;

    @Autowired
    private InscripcionRepository repoInscripcion;

    @Autowired
    private AgendaRepository repoAgenda;

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    @Override
    public List<Asistencia> listarActivas() {
        return repoAsistencia.findByEstatusOrderByFechaHoraEntradaDesc(1);
    }

    // Escenario 5: el estudiante presenta su QR; se valida la inscripción y se registra la asistencia
    @Override
    @Transactional
    public Asistencia registrarPorQR(String codigoHash, LocalDate fechaAsistencia, Integer eventoId) {
        if (codigoHash == null || codigoHash.isBlank()) {
            throw new IllegalArgumentException("Debes capturar el código del QR.");
        }
        CodigoQR qr = repoQR.findByCodigoHashAndEstatus(codigoHash.trim(), 1)
                .orElseThrow(() -> new IllegalArgumentException("El código QR no existe o no es válido."));

        Inscripcion inscripcion = qr.getInscripcion();
        if (eventoId != null && !eventoId.equals(inscripcion.getEvento().getId())) {
            throw new IllegalArgumentException("El código QR de '" + inscripcion.getEstudiante()
                    + "' es del evento '" + inscripcion.getEvento().getTitulo() + "', no de este.");
        }
        Asistencia asistencia = procesarAsistencia(inscripcion, fechaAsistencia, MetodoValidacion.QR);

        qr.setFueUsado(true);
        repoQR.save(qr);
        return asistencia;
    }

    @Override
    @Transactional
    public Asistencia registrarManual(Integer inscripcionId, LocalDate fechaAsistencia) {
        Inscripcion inscripcion = repoInscripcion.findById(inscripcionId)
                .orElseThrow(() -> new IllegalArgumentException("La inscripción seleccionada no existe."));

        return procesarAsistencia(inscripcion, fechaAsistencia, MetodoValidacion.MANUAL);
    }

    private Asistencia procesarAsistencia(Inscripcion inscripcion, LocalDate fechaAsistencia, MetodoValidacion metodo) {
        if (inscripcion.getEstatus() == 0 || inscripcion.getEstado() != EstadoInscripcion.INSCRITO) {
            throw new IllegalArgumentException("El alumno '" + inscripcion.getEstudiante()
                    + "' no tiene estado INSCRITO (Estado actual: " + inscripcion.getEstado() + ").");
        }

        // Regla: la asistencia se toma solo del día actual.
        // En modo de prueba (eventoitch.asistencia.modo-prueba=true) se permite elegir un día pasado.
        LocalDate fechaEvaluar = (modoPrueba && fechaAsistencia != null) ? fechaAsistencia : LocalDate.now();

        // La fecha debe corresponder a los días programados del evento en la Agenda
        List<Agenda> agendas = repoAgenda.findByEventoIdAndEstatus(inscripcion.getEvento().getId(), 1);
        if (agendas.isEmpty()) {
            throw new IllegalArgumentException("El evento '" + inscripcion.getEvento().getTitulo()
                    + "' aún no tiene fechas programadas en el módulo de Agenda.");
        }

        Optional<Agenda> agendaDelDia = agendas.stream()
                .filter(ag -> ag.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.CANCELADO
                        && !fechaEvaluar.isBefore(ag.getFechaInicio())
                        && !fechaEvaluar.isAfter(ag.getFechaFin()))
                .findFirst();

        if (agendaDelDia.isEmpty()) {
            Agenda ag = agendas.get(0);
            throw new IllegalArgumentException("El evento '" + inscripcion.getEvento().getTitulo()
                    + "' no se realiza el " + fechaEvaluar.format(FMT_FECHA) + " (programado del "
                    + ag.getFechaInicio().format(FMT_FECHA) + " al " + ag.getFechaFin().format(FMT_FECHA) + ").");
        }

        // Si el evento abarca un fin de semana, ese sábado/domingo no es día del evento
        if (!serviceAgenda.esDiaActivo(fechaEvaluar)) {
            throw new IllegalArgumentException("El " + fechaEvaluar.format(FMT_FECHA)
                    + " es fin de semana y no es día del evento '" + inscripcion.getEvento().getTitulo() + "'.");
        }

        // Ventana de pase de lista: abre 30 minutos antes de la hora de inicio y se cierra al terminar el evento
        if (!modoPrueba) {
            Agenda ag = agendaDelDia.get();
            LocalTime ahora = LocalTime.now();
            LocalTime apertura = ag.getHoraInicio().minusMinutes(MINUTOS_ANTES);
            if (ahora.isBefore(apertura)) {
                throw new IllegalArgumentException("Aún no se puede pasar asistencia en '" + inscripcion.getEvento().getTitulo()
                        + "': se abre a las " + apertura.format(FMT_HORA) + " (" + MINUTOS_ANTES
                        + " minutos antes del inicio, " + ag.getHoraInicio().format(FMT_HORA) + ").");
            }
            if (ahora.isAfter(ag.getHoraFin())) {
                throw new IllegalArgumentException("La asistencia de '" + inscripcion.getEvento().getTitulo()
                        + "' ya se cerró: el evento terminó a las " + ag.getHoraFin().format(FMT_HORA) + ".");
            }
        }

        // Solo una asistencia activa por alumno por día
        if (repoAsistencia.existsByInscripcionIdAndFechaAsistenciaAndEstatus(inscripcion.getId(), fechaEvaluar, 1)) {
            throw new IllegalArgumentException("El alumno '" + inscripcion.getEstudiante()
                    + "' ya tiene asistencia registrada para el día " + fechaEvaluar + ".");
        }

        // Si existía una asistencia inactiva de ese mismo día, se reactiva (regla de estatus 0 -> 1)
        Optional<Asistencia> inactiva = repoAsistencia.findByInscripcionIdAndFechaAsistencia(inscripcion.getId(), fechaEvaluar);
        Asistencia asistencia = inactiva.orElseGet(Asistencia::new);

        asistencia.setInscripcion(inscripcion);
        asistencia.setEvento(inscripcion.getEvento());
        asistencia.setEstudiante(inscripcion.getEstudiante());
        asistencia.setFechaAsistencia(fechaEvaluar);
        asistencia.setFechaHoraEntrada(LocalDateTime.now());
        asistencia.setMetodoValidacion(metodo);
        asistencia.setAsistio(true);
        asistencia.setEstatus(1);

        return repoAsistencia.save(asistencia);
    }

    @Override
    public List<Asistencia> listarPorEvento(Integer eventoId) {
        return repoAsistencia.findByEventoIdAndEstatusOrderByFechaAsistenciaAscFechaHoraEntradaAsc(eventoId, 1);
    }

    @Override
    public List<Asistencia> listarDe(String numeroControl) {
        return numeroControl == null ? List.of()
                : repoAsistencia.findByInscripcion_NumeroControlIgnoreCaseAndEstatusOrderByFechaAsistenciaDesc(numeroControl, 1);
    }

    @Override
    public boolean isModoPrueba() {
        return modoPrueba;
    }

    @Override
    public Asistencia buscarPorId(Integer id) {
        return repoAsistencia.findById(id).filter(a -> a.getEstatus() == 1).orElse(null);
    }

    // Corrección hecha por el administrador (no aplica la ventana de horario)
    @Override
    public Asistencia actualizar(Integer id, Boolean asistio, MetodoValidacion metodo, LocalDateTime fechaHoraEntrada) {
        Asistencia a = buscarPorId(id);
        if (a == null) {
            throw new IllegalArgumentException("El registro de asistencia no existe.");
        }
        if (asistio != null) {
            a.setAsistio(asistio);
        }
        if (metodo != null) {
            a.setMetodoValidacion(metodo);
        }
        if (fechaHoraEntrada != null) {
            a.setFechaHoraEntrada(fechaHoraEntrada);
            a.setFechaAsistencia(fechaHoraEntrada.toLocalDate());
        }
        return repoAsistencia.save(a);
    }

    // Borrado lógico: estatus = 0
    @Override
    public void eliminarLogico(Integer id) {
        repoAsistencia.findById(id).ifPresent(a -> {
            a.setEstatus(0);
            repoAsistencia.save(a);
        });
    }
}
