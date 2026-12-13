package itch.tspw.controller;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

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
import itch.tspw.model.Agenda.EstadoDisponibilidad;
import itch.tspw.model.Espacio;
import itch.tspw.model.Evento;
import itch.tspw.service.jpa.IAgendaServiceJpa;
import itch.tspw.service.jpa.IEspacioServiceJpa;
import itch.tspw.service.jpa.IEventoServiceJpa;

@Controller
@RequestMapping("/agenda")
public class AgendaController {

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    @Autowired
    private IEventoServiceJpa serviceEvento;

    @Autowired
    private IEspacioServiceJpa serviceEspacio;

    @GetMapping("/listaagenda")
    public String mostrarListaAgenda(
            @RequestParam(name = "fechaEspecifica", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaEspecifica,
            @RequestParam(name = "fechaInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(name = "fechaFin", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(name = "horaEspecifica", required = false)
            @DateTimeFormat(pattern = "HH:mm") LocalTime horaEspecifica,
            @RequestParam(name = "horaInicio", required = false)
            @DateTimeFormat(pattern = "HH:mm") LocalTime horaInicio,
            @RequestParam(name = "horaFin", required = false)
            @DateTimeFormat(pattern = "HH:mm") LocalTime horaFin,
            @RequestParam(name = "nombreEvento", required = false) String nombreEvento,
            @RequestParam(name = "nombreEspacio", required = false) String nombreEspacio,
            Model model) {

        List<Agenda> lista = serviceAgenda.buscarAgendas(fechaEspecifica, fechaInicio, fechaFin,
                horaEspecifica, horaInicio, horaFin, nombreEvento, nombreEspacio);
        model.addAttribute("agendas", lista);
        // Días en que realmente se realiza cada evento (sin fines de semana no habilitados)
        java.util.Map<Integer, Long> diasPorAgenda = new java.util.HashMap<>();
        for (Agenda a : lista) {
            diasPorAgenda.put(a.getId(), serviceAgenda.contarDiasActivos(a.getFechaInicio(), a.getFechaFin()));
        }
        model.addAttribute("diasPorAgenda", diasPorAgenda);

        model.addAttribute("fFechaEspecifica", fechaEspecifica);
        model.addAttribute("fFechaInicio", fechaInicio);
        model.addAttribute("fFechaFin", fechaFin);
        model.addAttribute("fHoraEspecifica", horaEspecifica);
        model.addAttribute("fHoraInicio", horaInicio);
        model.addAttribute("fHoraFin", horaFin);
        model.addAttribute("fNombreEvento", nombreEvento);
        model.addAttribute("fNombreEspacio", nombreEspacio);
        return "agenda/tablaAgenda";
    }

    @GetMapping("/nuevaagenda")
    public String nuevaagenda(Model model) {
        Agenda agenda = new Agenda();
        agenda.setEvento(new Evento());
        agenda.setEspacio(new Espacio());

        model.addAttribute("agenda", agenda);
        cargarCatalogos(model);
        return "agenda/formAgenda";
    }

    @PostMapping("/guardar")
    public String guardarAgenda(Agenda agenda, Model model, RedirectAttributes attributes) {
        Evento evento = null;
        if (agenda.getEvento() != null && agenda.getEvento().getId() != null) {
            evento = serviceEvento.buscarPorId(agenda.getEvento().getId());
        }

        // Registro original (solo en edición) para saber qué cambió
        Agenda original = (agenda.getId() != null) ? serviceAgenda.buscarPorId(agenda.getId()) : null;

        // El espacio se precarga con el del evento, pero se puede cambiar (por si ese lugar ya está ocupado).
        // Si no se eligió ninguno, se usa el del evento.
        Espacio espacio = null;
        if (agenda.getEspacio() != null && agenda.getEspacio().getId() != null) {
            espacio = serviceEspacio.buscarPorId(agenda.getEspacio().getId());
        }
        if (espacio == null && evento != null) {
            espacio = evento.getEspacio();
        }
        boolean cambioEspacio = original == null || original.getEspacio() == null || espacio == null
                || !original.getEspacio().getId().equals(espacio.getId());
        agenda.setEvento(evento);
        agenda.setEspacio(espacio);

        // Herencia automática del estado de disponibilidad según el ciclo de vida del evento
        if (evento != null) {
            if ("CANCELADO".equalsIgnoreCase(evento.getEstado())) {
                agenda.setEstadoDisponibilidad(EstadoDisponibilidad.CANCELADO);
            } else if ("FINALIZADO".equalsIgnoreCase(evento.getEstado())) {
                agenda.setEstadoDisponibilidad(EstadoDisponibilidad.FINALIZADO);
            } else {
                agenda.setEstadoDisponibilidad(EstadoDisponibilidad.RESERVADO);
            }
        }

        String error = null;
        if (evento == null) {
            error = "Debes seleccionar un evento válido.";
        }
        // REGLA INSTITUCIONAL: No permitir crear agendas para eventos cancelados o finalizados
        else if (agenda.getId() == null && ("CANCELADO".equalsIgnoreCase(evento.getEstado())
                || "FINALIZADO".equalsIgnoreCase(evento.getEstado()))) {
            error = "Acción denegada: No puedes programar agenda para el evento '" + evento.getTitulo()
                    + "' porque su estado es " + evento.getEstado() + ".";
        } else if (espacio == null || espacio.getEstatus() == null || espacio.getEstatus() != 1) {
            error = "Debes seleccionar un espacio válido.";
        } else if (cambioEspacio && !"DISPONIBLE".equalsIgnoreCase(espacio.getEstado())) {
            error = "El espacio " + espacio.getNombre() + " no se encuentra disponible ("
                    + espacio.getEstado() + ").";
        } else if (espacio.getCapacidad() != null && evento.getCupoMaximo() != null
                && evento.getCupoMaximo() > espacio.getCapacidad()) {
            error = "El espacio '" + espacio.getNombre() + "' tiene capacidad para " + espacio.getCapacidad()
                    + " personas y el evento tiene un cupo de " + evento.getCupoMaximo() + ".";
        } else if (agenda.getFechaInicio() == null || agenda.getFechaFin() == null
                || agenda.getHoraInicio() == null || agenda.getHoraFin() == null) {
            error = "Debes indicar la fecha de inicio, la fecha de fin, la hora de inicio y la hora de fin.";
        } else if (agenda.getFechaFin().isBefore(agenda.getFechaInicio())) {
            error = "La fecha de fin no puede ser anterior a la fecha de inicio.";
        } else if (!agenda.getHoraFin().isAfter(agenda.getHoraInicio())) {
            error = "La hora de fin debe ser posterior a la hora de inicio.";
        } else if ((error = serviceAgenda.validarCalendario(agenda, original)) != null) {
            // error ya asignado: fecha pasada o fin de semana no habilitado
        } else if (serviceAgenda.existeTraslape(agenda)) {
            error = "El espacio '" + espacio.getNombre()
                    + "' ya está reservado en ese rango de fechas y horario. Elige otro.";
        }

        if (error == null) {
            try {
                serviceAgenda.guardar(agenda);
            } catch (IllegalArgumentException ex) {
                error = ex.getMessage();
            }
        }

        // Sincronización: si el evento está cancelado/finalizado, sus agendas heredan ese estado
        if (error == null && evento != null && ("CANCELADO".equalsIgnoreCase(evento.getEstado())
                || "FINALIZADO".equalsIgnoreCase(evento.getEstado()))) {
            EstadoDisponibilidad heredado = EstadoDisponibilidad.valueOf(evento.getEstado().toUpperCase());
            List<Agenda> agendasDelEvento = serviceAgenda.buscarAgendas(null, null, null, null, null, null,
                    evento.getTitulo(), null);
            for (Agenda asociada : agendasDelEvento) {
                if (asociada.getEvento() != null && asociada.getEvento().getId().equals(evento.getId())) {
                    asociada.setEstadoDisponibilidad(heredado);
                    try {
                        serviceAgenda.guardar(asociada);
                    } catch (IllegalArgumentException ex) {
                        // Si alguna agenda histórica no pasa la validación, se conserva como estaba
                    }
                }
            }
        }

        if (error != null) {
            if (agenda.getEvento() == null) {
                agenda.setEvento(new Evento());
            }
            if (agenda.getEspacio() == null) {
                agenda.setEspacio(new Espacio());
            }
            model.addAttribute("agenda", agenda);
            model.addAttribute("error", error);
            cargarCatalogos(model);
            return "agenda/formAgenda";
        }

        attributes.addFlashAttribute("msg", "La agenda se guardó correctamente.");
        return "redirect:/agenda/listaagenda";
    }

    @GetMapping("/detalle/{id}")
    public String verDetalleAgenda(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Agenda agenda = serviceAgenda.buscarPorId(id);
        if (agenda == null || agenda.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "El registro de agenda no existe.");
            return "redirect:/agenda/listaagenda";
        }
        model.addAttribute("agenda", agenda);
        model.addAttribute("diasActivos", serviceAgenda.contarDiasActivos(agenda.getFechaInicio(), agenda.getFechaFin()));
        return "agenda/detalleAgenda";
    }

    @GetMapping("/editaagenda/{id}")
    public String editarAgenda(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Agenda agenda = serviceAgenda.buscarPorId(id);
        if (agenda == null || agenda.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "El registro de agenda no existe.");
            return "redirect:/agenda/listaagenda";
        }
        if (agenda.getEvento() == null) {
            agenda.setEvento(new Evento());
        }
        if (agenda.getEspacio() == null) {
            agenda.setEspacio(new Espacio());
        }
        model.addAttribute("agenda", agenda);
        cargarCatalogos(model);
        return "agenda/formAgenda";
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/eliminar/{id}")
    public String eliminarAgenda(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceAgenda.eliminar(id);
        attributes.addFlashAttribute("msg", "El registro de agenda fue eliminado correctamente.");
        return "redirect:/agenda/listaagenda";
    }

    // ---- Días habilitados: excepciones de fin de semana (las define el administrador) ----
    @GetMapping("/dias-habilitados")
    public String diasHabilitados(Model model) {
        model.addAttribute("dias", serviceAgenda.listarDiasHabilitados());
        return "agenda/diasHabilitados";
    }

    @PostMapping("/dias-habilitados")
    public String habilitarDia(
            @RequestParam("fecha") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(name = "motivo", required = false) String motivo,
            RedirectAttributes attributes) {
        try {
            serviceAgenda.habilitarDia(fecha, motivo);
            attributes.addFlashAttribute("msg", "Se habilitó el día " + fecha + " para agendar eventos.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/agenda/dias-habilitados";
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/dias-habilitados/eliminar/{id}")
    public String deshabilitarDia(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceAgenda.deshabilitarDia(id);
        attributes.addFlashAttribute("msg", "El día ya no está habilitado.");
        return "redirect:/agenda/dias-habilitados";
    }

    // Catálogos: solo permite enlistar eventos activos para nuevas agendas
    private void cargarCatalogos(Model model) {
        List<Evento> eventosActivos = serviceEvento.buscarTodos().stream()
                .filter(e -> e.getEstado() != null
                        && !"CANCELADO".equalsIgnoreCase(e.getEstado())
                        && !"FINALIZADO".equalsIgnoreCase(e.getEstado()))
                .toList();
        model.addAttribute("eventos", eventosActivos);
        // Sábados/domingos habilitados por el administrador: el calendario del formulario los deja elegir
        model.addAttribute("diasHabilitados", serviceAgenda.listarDiasHabilitados().stream()
                .map(d -> d.getFecha().toString()).toList());
        model.addAttribute("espacios", serviceEspacio.buscarTodos());
    }
}
