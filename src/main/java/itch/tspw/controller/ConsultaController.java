package itch.tspw.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import itch.tspw.model.Asistencia;
import itch.tspw.service.jpa.IAsistenciaServiceJpa;
import itch.tspw.service.jpa.IEventoServiceJpa;

/** DOCENTE (y gestión): buscar y ver la asistencia de los alumnos, solo lectura. */
@Controller
@RequestMapping("/consulta")
public class ConsultaController {

    @Autowired private IAsistenciaServiceJpa serviceAsistencia;
    @Autowired private IEventoServiceJpa serviceEvento;

    @GetMapping("/asistencia")
    public String asistencia(@RequestParam(name = "eventoId", required = false) Integer eventoId,
                             @RequestParam(name = "texto", required = false) String texto,
                             @RequestParam(name = "fecha", required = false)
                             @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
                             Model model) {
        model.addAttribute("eventos", serviceEvento.buscarTodos());
        model.addAttribute("eventoId", eventoId);
        model.addAttribute("texto", texto);
        model.addAttribute("fecha", fecha);
        if (eventoId != null) {
            String t = texto == null ? "" : texto.trim().toLowerCase();
            List<Asistencia> registros = serviceAsistencia.listarPorEvento(eventoId).stream()
                    .filter(a -> fecha == null || fecha.equals(a.getFechaAsistencia()))
                    .filter(a -> t.isEmpty() || a.getEstudiante().toLowerCase().contains(t)
                            || (a.getInscripcion().getNumeroControl() != null
                                && a.getInscripcion().getNumeroControl().toLowerCase().contains(t)))
                    .toList();
            model.addAttribute("registros", registros);
            model.addAttribute("evento", serviceEvento.buscarPorId(eventoId));
        }
        return "portal/consultaAsistencia";
    }
}
