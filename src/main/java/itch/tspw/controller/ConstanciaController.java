package itch.tspw.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import itch.tspw.model.Constancia;
import itch.tspw.model.Usuario;
import itch.tspw.service.jpa.IConstanciaServiceJpa;
import itch.tspw.service.jpa.IEventoServiceJpa;
import itch.tspw.service.jpa.IUsuarioServiceJpa;

@Controller
@RequestMapping("/constancia")
public class ConstanciaController {

    @Autowired
    private IConstanciaServiceJpa serviceConstancia;

    @Autowired
    private IEventoServiceJpa serviceEvento;

    @Autowired
    private IUsuarioServiceJpa serviceUsuario;

    // Administrador y Organizador ven todas las constancias
    private boolean veTodas(Authentication auth) {
        return auth != null && auth.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ADMINISTRADOR")
                || a.getAuthority().equals("ORGANIZADOR"));
    }

    @GetMapping("/listaconstancia")
    public String listar(@RequestParam(name = "eventoId", required = false) Integer eventoId, Model model) {
        model.addAttribute("constancias", serviceConstancia.listar(eventoId));
        model.addAttribute("eventosTerminados", serviceConstancia.listarEventosTerminados());
        model.addAttribute("eventoFiltro", eventoId != null ? serviceEvento.buscarPorId(eventoId) : null);
        return "constancia/tablaConstancia";
    }

    @PostMapping("/generar")
    public String generar(@RequestParam("eventoId") Integer eventoId, RedirectAttributes attributes) {
        try {
            attributes.addFlashAttribute("msg", serviceConstancia.generarParaEvento(eventoId));
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/constancia/listaconstancia?eventoId=" + eventoId;
    }

    // Abre el PDF en el navegador; el folio también sirve para verificar la constancia
    @GetMapping("/pdf/{folio}")
    public ResponseEntity<byte[]> pdf(@PathVariable("folio") String folio,
                                      @RequestParam(name = "descargar", required = false) boolean descargar,
                                      Authentication auth) {
        Constancia c = serviceConstancia.buscarPorFolio(folio);
        if (c == null) {
            return ResponseEntity.notFound().build();
        }
        // Un estudiante, docente o invitado solo puede ver sus propias constancias
        if (!veTodas(auth)) {
            Usuario u = serviceUsuario.buscarPorUsername(auth.getName());
            if (u == null || !u.getNumeroControl().equalsIgnoreCase(c.getInscripcion().getNumeroControl())) {
                throw new AccessDeniedException("No tienes permiso para ver esta constancia.");
            }
        }
        byte[] pdf = serviceConstancia.generarPdf(c);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        (descargar ? ContentDisposition.attachment() : ContentDisposition.inline())
                                .filename(c.getFolioUnico() + ".pdf").build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    // Borrado lógico: estatus = 0 (al volver a generar, se reactiva con el mismo folio)
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceConstancia.eliminarLogico(id);
        attributes.addFlashAttribute("msg", "Constancia dada de baja.");
        return "redirect:/constancia/listaconstancia";
    }
}
