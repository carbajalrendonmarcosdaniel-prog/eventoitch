package itch.tspw.controller;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.model.CodigoQR;
import itch.tspw.model.Inscripcion;
import itch.tspw.model.Notificacion;
import itch.tspw.model.Usuario;
import itch.tspw.model.Categoria;
import itch.tspw.model.Espacio;
import itch.tspw.model.Solicitud;
import itch.tspw.service.jpa.ICategoriaServiceJpa;
import itch.tspw.service.jpa.IEspacioServiceJpa;
import itch.tspw.service.jpa.ISolicitudServiceJpa;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import itch.tspw.service.jpa.IAgendaServiceJpa;
import itch.tspw.service.jpa.IAsistenciaServiceJpa;
import itch.tspw.service.jpa.ICodigoQRServiceJpa;
import itch.tspw.service.jpa.IConstanciaServiceJpa;
import itch.tspw.service.jpa.IInscripcionServiceJpa;
import itch.tspw.service.jpa.INotificacionServiceJpa;
import itch.tspw.service.jpa.IUsuarioServiceJpa;

// Estudiante, Docente e Invitado: cada quien ve solo lo suyo (por su número de control o RFC)
@Controller
@RequestMapping("/mi")
public class PortalController {

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    @Autowired
    private IInscripcionServiceJpa serviceInscripcion;

    @Autowired
    private ICodigoQRServiceJpa serviceQR;

    @Autowired
    private IConstanciaServiceJpa serviceConstancia;

    @Autowired
    private IAsistenciaServiceJpa serviceAsistencia;

    @Autowired
    private INotificacionServiceJpa serviceNotificacion;

    @Autowired
    private IUsuarioServiceJpa serviceUsuario;

    @Autowired
    private ISolicitudServiceJpa serviceSolicitud;

    @Autowired
    private ICategoriaServiceJpa serviceCategoria;

    @Autowired
    private IEspacioServiceJpa serviceEspacio;

    // Número de control o RFC del usuario que inició sesión
    private String numeroControl(Authentication auth) {
        Usuario usuario = serviceUsuario.buscarPorUsername(auth.getName());
        return usuario != null ? usuario.getNumeroControl() : null;
    }

    // 2. Consultar eventos: se hace en el Inicio (un solo lugar con la cartelera y los botones)
    @GetMapping("/eventos")
    public String mostrarEventos() {
        return "redirect:/";
    }

    // Escenario 2: el estudiante solicita su inscripción
    @PostMapping("/inscribir/{eventoId}")
    public String inscribir(@PathVariable("eventoId") Integer eventoId, Authentication auth,
                            RedirectAttributes attributes) {
        try {
            Usuario usuario = serviceUsuario.buscarPorUsername(auth.getName());
            Inscripcion ins = serviceInscripcion.inscribirUsuario(usuario, eventoId);
            if (ins.getEstado() == Inscripcion.EstadoInscripcion.INSCRITO) {
                attributes.addFlashAttribute("msg", "¡Listo! Quedaste inscrito(a) en '" + ins.getEvento().getTitulo()
                        + "'. Tu código QR ya está disponible.");
            } else {
                attributes.addFlashAttribute("msg", "El cupo de '" + ins.getEvento().getTitulo()
                        + "' está lleno: quedaste en lista de espera.");
            }
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/";
    }

    // El estudiante puede cancelar su propia inscripción (si había lista de espera, sube el siguiente)
    @PostMapping("/cancelar/{id}")
    public String cancelar(@PathVariable("id") Integer id, Authentication auth, RedirectAttributes attributes) {
        Inscripcion ins = buscarPropia(id, auth);
        try {
            serviceInscripcion.cancelarInscripcionYPromoverEspera(id);
            attributes.addFlashAttribute("msg", "Cancelaste tu inscripción a '" + ins.getEvento().getTitulo() + "'.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/mi/inscripciones";
    }

    // 5. Eventos a los que está inscrito
    @GetMapping("/inscripciones")
    public String mostrarInscripciones(Model model, Authentication auth) {
        model.addAttribute("inscripciones", serviceInscripcion.listarDe(numeroControl(auth)));
        return "portal/inscripciones";
    }

    // 1. Su código QR
    @GetMapping("/qr/{id}")
    public String verQR(@PathVariable("id") Integer id, Model model, Authentication auth,
                        RedirectAttributes attributes) {
        Inscripcion ins = buscarPropia(id, auth);
        if (ins.getEstado() != Inscripcion.EstadoInscripcion.INSCRITO) {
            attributes.addFlashAttribute("error", "Solo las inscripciones con estado INSCRITO tienen código QR.");
            return "redirect:/mi/inscripciones";
        }
        CodigoQR qr = serviceQR.buscarPorInscripcion(id);
        if (qr == null) {
            qr = serviceQR.generarParaInscripcion(ins);
        }
        model.addAttribute("inscripcion", ins);
        model.addAttribute("qr", qr);
        model.addAttribute("menuActivo", "mi-inscripciones");
        return "inscripcion/verQR";
    }

    // 3. Ver y descargar sus constancias
    @GetMapping("/constancias")
    public String mostrarConstancias(Model model, Authentication auth) {
        model.addAttribute("constancias", serviceConstancia.listarDe(numeroControl(auth)));
        return "portal/constancias";
    }

    // 4. Ver su asistencia (estudiante)
    @GetMapping("/asistencia")
    public String mostrarAsistencia(Model model, Authentication auth) {
        model.addAttribute("asistencias", serviceAsistencia.listarDe(numeroControl(auth)));
        return "portal/asistencia";
    }

    // 6. Sus notificaciones (estudiante)
    @GetMapping("/notificaciones")
    public String mostrarNotificaciones(Model model, Authentication auth) {
        String numero = numeroControl(auth);
        model.addAttribute("notificaciones", serviceNotificacion.listarDe(numero));
        model.addAttribute("noLeidas", serviceNotificacion.contarNoLeidasDe(numero));
        return "portal/notificaciones";
    }

    @GetMapping("/notificaciones/leer/{id}")
    public String marcarLeida(@PathVariable("id") Integer id, Authentication auth) {
        Notificacion n = serviceNotificacion.buscarPorId(id);
        String numero = numeroControl(auth);
        if (n != null && numero != null && numero.equalsIgnoreCase(n.getNumeroControl())) {
            serviceNotificacion.marcarComoLeida(id);
        }
        return "redirect:/mi/notificaciones";
    }

    // ---- Solicitudes: proponer un evento (estudiante, docente, invitado) ----
    @GetMapping("/solicitudes")
    public String mostrarSolicitudes(Model model, Authentication auth) {
        Usuario usuario = serviceUsuario.buscarPorUsername(auth.getName());
        if (!model.containsAttribute("propuesta")) {
            Solicitud propuesta = new Solicitud();
            propuesta.setCategoria(new Categoria());
            propuesta.setEspacio(new Espacio());
            model.addAttribute("propuesta", propuesta);
        }
        model.addAttribute("solicitudes", serviceSolicitud.buscarPorUsuario(usuario.getId()));
        model.addAttribute("categorias", serviceCategoria.buscarTodas());
        model.addAttribute("espacios", serviceEspacio.buscarTodos());
        return "portal/solicitudes";
    }

    @PostMapping("/solicitudes/evento")
    public String proponerEvento(@ModelAttribute("propuesta") Solicitud propuesta, Authentication auth,
                                 RedirectAttributes attributes) {
        try {
            serviceSolicitud.proponerEvento(serviceUsuario.buscarPorUsername(auth.getName()), propuesta);
            attributes.addFlashAttribute("msg", "Tu propuesta '" + propuesta.getTitulo()
                    + "' se envió al administrador. Aquí verás si la aprueba o la rechaza.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
            attributes.addFlashAttribute("propuesta", propuesta);
        }
        return "redirect:/mi/solicitudes";
    }

    // Docente o invitado: pide entrar a un evento (el estudiante se inscribe solo)
    @PostMapping("/solicitar-inscripcion/{eventoId}")
    public String solicitarInscripcion(@PathVariable("eventoId") Integer eventoId,
                                       @RequestParam(name = "comentario", required = false) String comentario,
                                       Authentication auth, RedirectAttributes attributes) {
        try {
            serviceSolicitud.solicitarInscripcion(serviceUsuario.buscarPorUsername(auth.getName()), eventoId, comentario);
            attributes.addFlashAttribute("msg", "Se envió tu solicitud para entrar al evento. Revisa su estado en «Mis solicitudes».");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/";
    }

    // Retirar una solicitud que sigue pendiente
    @PostMapping("/solicitudes/cancelar/{id}")
    public String cancelarSolicitud(@PathVariable("id") Integer id, Authentication auth, RedirectAttributes attributes) {
        try {
            serviceSolicitud.cancelar(id, serviceUsuario.buscarPorUsername(auth.getName()));
            attributes.addFlashAttribute("msg", "Retiraste tu solicitud.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/mi/solicitudes";
    }

    // La inscripción debe ser del usuario que inició sesión
    private Inscripcion buscarPropia(Integer id, Authentication auth) {
        Inscripcion ins = serviceInscripcion.buscarPorId(id);
        String numero = numeroControl(auth);
        if (ins == null || ins.getEstatus() != 1 || numero == null || !numero.equalsIgnoreCase(ins.getNumeroControl())) {
            throw new AccessDeniedException("Esta inscripción no te pertenece.");
        }
        return ins;
    }
}
