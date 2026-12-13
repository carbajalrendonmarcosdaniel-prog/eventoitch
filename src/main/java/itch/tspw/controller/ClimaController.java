package itch.tspw.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.model.Agenda;
import itch.tspw.model.Clima;
import itch.tspw.model.Evento;
import itch.tspw.service.jpa.IAgendaServiceJpa;
import itch.tspw.service.jpa.IClimaServiceJpa;
import itch.tspw.service.jpa.IClimaServiceJpa.Decision;
import itch.tspw.service.jpa.IEventoServiceJpa;

@Controller
@RequestMapping("/clima")
public class ClimaController {

    @Autowired
    private IClimaServiceJpa serviceClima;

    @Autowired
    private IEventoServiceJpa serviceEvento;

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    // Todos los eventos vigentes (al aire libre o techados) con su última consulta de clima
    @GetMapping("/listaclima")
    public String listar(Model model) {
        List<Evento> eventos = serviceClima.listarEventosVigentes();
        Map<Integer, Clima> ultimas = new LinkedHashMap<>();
        Map<Integer, Boolean> aireLibre = new LinkedHashMap<>();
        for (Evento e : eventos) {
            Clima c = serviceClima.ultimaConsulta(e.getId());
            if (c != null) {
                ultimas.put(e.getId(), c);
            }
            aireLibre.put(e.getId(), serviceClima.esAlAireLibre(e));
        }
        model.addAttribute("eventos", eventos);
        model.addAttribute("ultimas", ultimas);
        model.addAttribute("aireLibre", aireLibre);
        model.addAttribute("umbralLluvia", serviceClima.getUmbralLluvia());
        model.addAttribute("umbralViento", serviceClima.getUmbralViento());
        return "clima/tablaClima";
    }

    // Escenario 3: consultar el pronóstico (API externa) y evaluar el riesgo
    @PostMapping("/consultar/{eventoId}")
    public String consultar(@PathVariable("eventoId") Integer eventoId, RedirectAttributes attributes) {
        try {
            Clima c = serviceClima.consultar(eventoId);
            if (c.getAlertaRiesgo()) {
                attributes.addFlashAttribute("error", "Evento en riesgo por condiciones meteorológicas: "
                        + c.getMotivoRiesgo() + ". El organizador debe decidir qué hacer.");
            } else if (c.getMotivoRiesgo() != null) {
                // Evento techado con mal pronóstico: solo se informa
                attributes.addFlashAttribute("msg", "Pronóstico para '" + c.getEvento().getTitulo() + "': "
                        + c.getCondicionClimatica() + ". " + c.getMotivoRiesgo() + ".");
            } else {
                attributes.addFlashAttribute("msg", "Pronóstico favorable para '" + c.getEvento().getTitulo()
                        + "': " + c.getCondicionClimatica() + ", " + c.getProbabilidadLluvia() + "% de lluvia.");
            }
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/clima/detalle/" + eventoId;
    }

    @GetMapping("/detalle/{eventoId}")
    public String detalle(@PathVariable("eventoId") Integer eventoId, Model model, RedirectAttributes attributes) {
        Evento evento = serviceEvento.buscarPorId(eventoId);
        if (evento == null || evento.getEstatus() != 1) {
            attributes.addFlashAttribute("error", "El evento no existe.");
            return "redirect:/clima/listaclima";
        }
        model.addAttribute("evento", evento);
        model.addAttribute("aireLibre", serviceClima.esAlAireLibre(evento));
        model.addAttribute("ultima", serviceClima.ultimaConsulta(eventoId));
        model.addAttribute("historial", serviceClima.historial(eventoId));
        model.addAttribute("umbralLluvia", serviceClima.getUmbralLluvia());
        model.addAttribute("umbralViento", serviceClima.getUmbralViento());
        // Para llevar al organizador directo a editar el horario/lugar si reprograma o cambia de ubicación
        Agenda proxima = serviceAgenda.buscarAgendas(null, null, null, null, null, null, null, null).stream()
                .filter(a -> a.getEvento() != null && a.getEvento().getId().equals(eventoId))
                .findFirst().orElse(null);
        model.addAttribute("agenda", proxima);
        return "clima/detalleClima";
    }

    // Escenario 4: decisión del organizador (mantener, cambiar ubicación, reprogramar o cancelar)
    @PostMapping("/decision/{eventoId}")
    public String decidir(@PathVariable("eventoId") Integer eventoId,
                          @RequestParam("decision") Decision decision,
                          RedirectAttributes attributes) {
        try {
            attributes.addFlashAttribute("msg", serviceClima.decidir(eventoId, decision));
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/clima/detalle/" + eventoId;
    }
}
