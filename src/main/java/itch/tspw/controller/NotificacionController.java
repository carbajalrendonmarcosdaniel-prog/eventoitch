package itch.tspw.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.service.jpa.INotificacionServiceJpa;

@Controller
@RequestMapping("/notificacion")
public class NotificacionController {

    @Autowired
    private INotificacionServiceJpa serviceNotificacion;

    @GetMapping("/listanotificacion")
    public String listar(Model model) {
        model.addAttribute("notificaciones", serviceNotificacion.listarActivas());
        model.addAttribute("noLeidas", serviceNotificacion.contarNoLeidas());
        return "notificacion/tablaNotificacion";
    }

    @GetMapping("/leer/{id}")
    public String marcarLeida(@PathVariable("id") Integer id) {
        serviceNotificacion.marcarComoLeida(id);
        return "redirect:/notificacion/listanotificacion";
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceNotificacion.eliminarLogico(id);
        attributes.addFlashAttribute("msg", "Notificación eliminada.");
        return "redirect:/notificacion/listanotificacion";
    }
}
