package itch.tspw.controller;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.model.Agenda;
import itch.tspw.model.Asistencia;
import itch.tspw.model.Asistencia.MetodoValidacion;
import itch.tspw.model.Evento;
import itch.tspw.model.Inscripcion;
import itch.tspw.service.jpa.IAgendaServiceJpa;
import itch.tspw.service.jpa.IAsistenciaServiceJpa;
import itch.tspw.service.jpa.IEventoServiceJpa;
import itch.tspw.service.jpa.IInscripcionServiceJpa;

/**
 * Pase de lista por evento: 1) se elige uno de los eventos de hoy, 2) se registra a cada
 * participante (QR o botón "Presente") y 3) se consulta el historial de ese evento por día.
 */
@Controller
@RequestMapping("/asistencia")
public class AsistenciaController {

    private static final int MINUTOS_ANTES = 30;

    @Autowired
    private IAsistenciaServiceJpa serviceAsistencia;

    @Autowired
    private IInscripcionServiceJpa serviceInscripcion;

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    @Autowired
    private IEventoServiceJpa serviceEvento;

    /** Un evento que se realiza hoy, con el estado de su ventana de pase de lista. */
    public static class SesionHoy {
        private final Agenda agenda;
        private final String estado; // POR_ABRIR, ABIERTA, CERRADA
        private final LocalTime apertura;
        private final long presentes;
        private final long inscritos;

        SesionHoy(Agenda agenda, String estado, LocalTime apertura, long presentes, long inscritos) {
            this.agenda = agenda;
            this.estado = estado;
            this.apertura = apertura;
            this.presentes = presentes;
            this.inscritos = inscritos;
        }
        public Agenda getAgenda() { return agenda; }
        public Evento getEvento() { return agenda.getEvento(); }
        public String getEstado() { return estado; }
        public LocalTime getApertura() { return apertura; }
        public long getPresentes() { return presentes; }
        public long getInscritos() { return inscritos; }
    }

    /** Renglón de la lista: el inscrito y su asistencia de hoy (null si aún no llega). */
    public static class FilaLista {
        private final Inscripcion inscripcion;
        private final Asistencia asistenciaHoy;

        FilaLista(Inscripcion inscripcion, Asistencia asistenciaHoy) {
            this.inscripcion = inscripcion;
            this.asistenciaHoy = asistenciaHoy;
        }
        public Inscripcion getInscripcion() { return inscripcion; }
        public Asistencia getAsistenciaHoy() { return asistenciaHoy; }
    }

    @GetMapping("/listaasistencia")
    public String pantalla(@RequestParam(name = "eventoId", required = false) Integer eventoId,
                           @RequestParam(name = "fecha", required = false)
                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHistorial,
                           Model model) {
        LocalDate hoy = LocalDate.now();
        boolean modoPrueba = serviceAsistencia.isModoPrueba();
        model.addAttribute("hoy", hoy);
        model.addAttribute("modoPrueba", modoPrueba);

        // Paso 1: eventos que se realizan hoy
        List<SesionHoy> sesiones = sesionesDeHoy(hoy);
        model.addAttribute("sesiones", sesiones);
        // Para consultar el historial de cualquier evento (o pasar lista a cualquiera en modo de prueba)
        model.addAttribute("eventos", serviceEvento.buscarTodos());

        if (eventoId == null) {
            return "asistencia/tablaAsistencia";
        }
        Evento evento = serviceEvento.buscarPorId(eventoId);
        if (evento == null || evento.getEstatus() != 1) {
            model.addAttribute("error", "El evento no existe.");
            return "asistencia/tablaAsistencia";
        }
        model.addAttribute("evento", evento);

        List<Asistencia> registros = serviceAsistencia.listarPorEvento(eventoId);

        // Paso 2: lista del día (solo si el evento es hoy, o cualquiera en modo de prueba)
        SesionHoy sesion = sesiones.stream().filter(s -> s.getEvento().getId().equals(eventoId)).findFirst().orElse(null);
        model.addAttribute("sesion", sesion);
        if (sesion != null || modoPrueba) {
            Map<Integer, Asistencia> deHoy = registros.stream()
                    .filter(a -> hoy.equals(a.getFechaAsistencia()))
                    .collect(Collectors.toMap(a -> a.getInscripcion().getId(), Function.identity(), (a, b) -> a));
            List<FilaLista> lista = new ArrayList<>();
            for (Inscripcion ins : serviceInscripcion.listarPorEvento(eventoId)) {
                if (ins.getEstado() == Inscripcion.EstadoInscripcion.INSCRITO) {
                    lista.add(new FilaLista(ins, deHoy.get(ins.getId())));
                }
            }
            lista.sort((x, y) -> x.getInscripcion().getEstudiante().compareToIgnoreCase(y.getInscripcion().getEstudiante()));
            model.addAttribute("lista", lista);
            model.addAttribute("presentesHoy", lista.stream().filter(f -> f.getAsistenciaHoy() != null).count());
        }

        // Paso 3: historial del evento, filtrable por día
        TreeSet<LocalDate> dias = registros.stream().map(Asistencia::getFechaAsistencia)
                .collect(Collectors.toCollection(TreeSet::new));
        model.addAttribute("diasHistorial", dias.descendingSet());
        model.addAttribute("fechaHistorial", fechaHistorial);
        model.addAttribute("historial", registros.stream()
                .filter(a -> fechaHistorial == null || fechaHistorial.equals(a.getFechaAsistencia()))
                .sorted((x, y) -> {
                    int c = y.getFechaAsistencia().compareTo(x.getFechaAsistencia());
                    return c != 0 ? c : x.getEstudiante().compareToIgnoreCase(y.getEstudiante());
                })
                .toList());
        return "asistencia/tablaAsistencia";
    }

    private List<SesionHoy> sesionesDeHoy(LocalDate hoy) {
        LocalTime ahora = LocalTime.now();
        List<SesionHoy> sesiones = new ArrayList<>();
        // Sábado/domingo no habilitado: ningún evento se realiza hoy aunque su rango lo abarque
        if (!serviceAgenda.esDiaActivo(hoy)) {
            return sesiones;
        }
        for (Agenda ag : serviceAgenda.buscarAgendas(hoy, null, null, null, null, null, null, null)) {
            Evento ev = ag.getEvento();
            if (ev == null || ev.getEstatus() != 1
                    || ag.getEstadoDisponibilidad() == Agenda.EstadoDisponibilidad.CANCELADO
                    || "CANCELADO".equalsIgnoreCase(ev.getEstado())) {
                continue;
            }
            LocalTime apertura = ag.getHoraInicio().minusMinutes(MINUTOS_ANTES);
            String estado = ahora.isBefore(apertura) ? "POR_ABRIR" : (ahora.isAfter(ag.getHoraFin()) ? "CERRADA" : "ABIERTA");
            long inscritos = serviceInscripcion.contarInscritosConfirmados(ev.getId());
            long presentes = serviceAsistencia.listarPorEvento(ev.getId()).stream()
                    .filter(a -> hoy.equals(a.getFechaAsistencia()) && Boolean.TRUE.equals(a.getAsistio()))
                    .count();
            sesiones.add(new SesionHoy(ag, estado, apertura, presentes, inscritos));
        }
        sesiones.sort((a, b) -> a.getAgenda().getHoraInicio().compareTo(b.getAgenda().getHoraInicio()));
        return sesiones;
    }

    private static String volver(Integer eventoId) {
        return eventoId != null ? "redirect:/asistencia/listaasistencia?eventoId=" + eventoId : "redirect:/asistencia/listaasistencia";
    }

    // La fecha solo llega cuando está activo el modo de prueba; si no, se usa el día actual
    @PostMapping("/validar-qr")
    public String validarPorQR(@RequestParam("codigoHash") String codigoHash,
                               @RequestParam(name = "eventoId", required = false) Integer eventoId,
                               @RequestParam(name = "fechaAsistencia", required = false)
                               @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaAsistencia,
                               RedirectAttributes attributes) {
        try {
            Asistencia reg = serviceAsistencia.registrarPorQR(codigoHash, fechaAsistencia, eventoId);
            attributes.addFlashAttribute("msg", "✔ " + reg.getEstudiante() + " registrado(a) por QR a las "
                    + reg.getFechaHoraEntrada().toLocalTime().withNano(0) + ".");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return volver(eventoId);
    }

    @PostMapping("/validar-manual")
    public String validarManual(@RequestParam("inscripcionId") Integer inscripcionId,
                                @RequestParam(name = "eventoId", required = false) Integer eventoId,
                                @RequestParam(name = "fechaAsistencia", required = false)
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaAsistencia,
                                RedirectAttributes attributes) {
        try {
            Asistencia reg = serviceAsistencia.registrarManual(inscripcionId, fechaAsistencia);
            attributes.addFlashAttribute("msg", "✔ " + reg.getEstudiante() + " marcado(a) como presente.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return volver(eventoId);
    }

    // Edición de asistencia: corresponde al ADMINISTRADOR
    // (se restringirá por rol cuando se agregue el módulo de Autenticación)
    @GetMapping("/editar/{id}")
    public String editar(@PathVariable("id") Integer id, Model model, RedirectAttributes attributes) {
        Asistencia asistencia = serviceAsistencia.buscarPorId(id);
        if (asistencia == null) {
            attributes.addFlashAttribute("error", "El registro de asistencia no existe.");
            return "redirect:/asistencia/listaasistencia";
        }
        model.addAttribute("asistencia", asistencia);
        return "asistencia/formAsistencia";
    }

    @PostMapping("/editar/{id}")
    public String actualizar(@PathVariable("id") Integer id,
                             @RequestParam("asistio") Boolean asistio,
                             @RequestParam("metodoValidacion") MetodoValidacion metodo,
                             @RequestParam("fechaHoraEntrada")
                             @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime fechaHoraEntrada,
                             RedirectAttributes attributes) {
        Integer eventoId = null;
        try {
            Asistencia a = serviceAsistencia.actualizar(id, asistio, metodo, fechaHoraEntrada);
            eventoId = a.getEvento().getId();
            attributes.addFlashAttribute("msg", "Se actualizó la asistencia de '" + a.getEstudiante() + "'.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return volver(eventoId);
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        Asistencia a = serviceAsistencia.buscarPorId(id);
        serviceAsistencia.eliminarLogico(id);
        attributes.addFlashAttribute("msg", "Registro de asistencia dado de baja.");
        return volver(a != null ? a.getEvento().getId() : null);
    }
}
