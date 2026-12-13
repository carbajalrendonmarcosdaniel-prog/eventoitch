package itch.tspw.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.service.jpa.ISolicitudServiceJpa;

// Administrador: revisa las solicitudes para organizar eventos y para entrar a un evento
@Controller
@RequestMapping("/solicitud")
public class SolicitudController {

    @Autowired
    private ISolicitudServiceJpa serviceSolicitud;

    // Lista (por omisión solo las pendientes): /solicitud/lista?estado=APROBADA
    @GetMapping("/lista")
    public String mostrarLista(@RequestParam(name = "estado", required = false, defaultValue = "PENDIENTE") String estado,
                               Model model) {
        String filtro = "TODAS".equals(estado) ? null : estado;
        model.addAttribute("solicitudes", serviceSolicitud.buscarTodas(filtro));
        model.addAttribute("estado", estado);
        model.addAttribute("pendientes", serviceSolicitud.contarPendientes());
        return "solicitud/tablaSolicitudes";
    }

    @PostMapping("/aprobar/{id}")
    public String aprobar(@PathVariable("id") Integer id,
                          @RequestParam(name = "respuesta", required = false) String respuesta,
                          RedirectAttributes attributes) {
        try {
            attributes.addFlashAttribute("msg", serviceSolicitud.aprobar(id, respuesta));
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/solicitud/lista";
    }

    @PostMapping("/rechazar/{id}")
    public String rechazar(@PathVariable("id") Integer id,
                           @RequestParam(name = "respuesta", required = false) String respuesta,
                           RedirectAttributes attributes) {
        try {
            attributes.addFlashAttribute("msg", serviceSolicitud.rechazar(id, respuesta));
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/solicitud/lista";
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceSolicitud.eliminar(id);
        attributes.addFlashAttribute("msg", "Solicitud eliminada del listado.");
        return "redirect:/solicitud/lista?estado=TODAS";
    }
}
