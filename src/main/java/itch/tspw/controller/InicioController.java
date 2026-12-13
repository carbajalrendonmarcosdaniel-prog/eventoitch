package itch.tspw.controller;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import itch.tspw.model.Inscripcion;
import itch.tspw.model.Solicitud;
import itch.tspw.model.Usuario;
import itch.tspw.service.jpa.IAgendaServiceJpa;
import itch.tspw.service.jpa.IInscripcionServiceJpa;
import itch.tspw.service.jpa.ISolicitudServiceJpa;
import itch.tspw.service.jpa.IUsuarioServiceJpa;

@Controller
public class InicioController {

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    @Autowired
    private IUsuarioServiceJpa serviceUsuario;

    @Autowired
    private IInscripcionServiceJpa serviceInscripcion;

    @Autowired
    private ISolicitudServiceJpa serviceSolicitud;

    // PUNTO: localhost sin iniciar sesión muestra los eventos presentes y futuros (sin búsqueda).
    // Es el único inicio para todos; al estudiante, docente e invitado se les agregan sus botones en cada tarjeta.
    @GetMapping("/")
    public String mostrarInicio(Model model, Authentication auth) {
        model.addAttribute("agendas", serviceAgenda.listarPresentesYFuturas());
        model.addAttribute("hoy", LocalDate.now());

        Map<Integer, Inscripcion> mias = new HashMap<>();
        Set<Integer> pedidas = new HashSet<>();
        if (auth != null) {
            // Al iniciar sesión DatabaseWebSecurity manda aquí ("/"): se registra el último acceso
            serviceUsuario.registrarAcceso(auth.getName());
            Usuario usuario = serviceUsuario.buscarPorUsername(auth.getName());
            if (usuario != null) {
                // Su inscripción vigente en cada evento (se muestra su estado en lugar del botón)
                for (Inscripcion ins : serviceInscripcion.listarDe(usuario.getNumeroControl())) {
                    if (ins.getEstado() != Inscripcion.EstadoInscripcion.CANCELADO) {
                        mias.put(ins.getEvento().getId(), ins);
                    }
                }
                // Eventos a los que el docente/invitado ya pidió entrar y siguen pendientes
                for (Solicitud s : serviceSolicitud.buscarPorUsuario(usuario.getId())) {
                    if (s.getTipo() == Solicitud.TipoSolicitud.INSCRIPCION
                            && s.getEstado() == Solicitud.EstadoSolicitud.PENDIENTE) {
                        pedidas.add(s.getEvento().getId());
                    }
                }
            }
        }
        model.addAttribute("mias", mias);
        model.addAttribute("pedidas", pedidas);
        return "index";
    }

    // Vista personalizada de inicio de sesión
    @GetMapping("/login")
    public String login(Authentication auth) {
        return auth != null ? "redirect:/" : "login";
    }

    // Perfil: datos del usuario en sesión y cambio de contraseña
    @GetMapping("/perfil")
    public String perfil(Model model, Authentication auth) {
        Usuario usuario = serviceUsuario.buscarPorUsername(auth.getName());
        model.addAttribute("usuario", usuario);
        model.addAttribute("credenciales", serviceUsuario.buscarCredenciales(usuario.getId()));
        return "perfil";
    }

    @PostMapping("/perfil/password")
    public String cambiarPassword(Authentication auth,
                                  @RequestParam("actual") String actual,
                                  @RequestParam("nueva") String nueva,
                                  @RequestParam("confirmacion") String confirmacion,
                                  RedirectAttributes attributes) {
        try {
            if (!nueva.equals(confirmacion)) {
                throw new IllegalArgumentException("La confirmación no coincide con la nueva contraseña.");
            }
            serviceUsuario.cambiarPassword(auth.getName(), actual, nueva);
            attributes.addFlashAttribute("msg", "Contraseña actualizada.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/perfil";
    }
}
