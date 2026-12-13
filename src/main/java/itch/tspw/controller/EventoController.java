package itch.tspw.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.model.Categoria;
import itch.tspw.model.Espacio;
import itch.tspw.model.Evento;
import itch.tspw.service.jpa.ICategoriaServiceJpa;
import itch.tspw.service.jpa.IEspacioServiceJpa;
import itch.tspw.service.jpa.IEventoServiceJpa;
import itch.tspw.service.jpa.INotificacionServiceJpa;

@Controller
@RequestMapping("/evento")
public class EventoController {

    @Autowired
    private IEventoServiceJpa serviceEvento;

    @Autowired
    private ICategoriaServiceJpa serviceCategoria;

    @Autowired
    private IEspacioServiceJpa serviceEspacio;

    @Autowired
    private INotificacionServiceJpa serviceNotificacion;

    @Autowired
    private itch.tspw.service.jpa.IUsuarioServiceJpa serviceUsuario;

    // Lista y búsqueda por id, nombre (título) o lugar (nombre del espacio)
    // Ej: /evento/listarevento?id=1   /evento/listarevento?nombre=taller   /evento/listarevento?lugar=auditorio
    @GetMapping("/listarevento")
    public String mostrarListaEvento(
            @RequestParam(name = "id", required = false) Integer id,
            @RequestParam(name = "nombre", required = false) String nombre,
            @RequestParam(name = "lugar", required = false) String lugar,
            Model model) {

        List<Evento> lista = serviceEvento.buscarEventos(id, nombre, lugar);
        model.addAttribute("eventos", lista);
        model.addAttribute("filtroId", id);
        model.addAttribute("filtroNombre", nombre);
        model.addAttribute("filtroLugar", lugar);
        return "evento/tablaEventos";
    }

    @GetMapping("/creareventos")
    public String nuevoEvento(Model model, org.springframework.security.core.Authentication auth) {
        Evento evento = new Evento();
        evento.setCategoria(new Categoria());
        evento.setEspacio(new Espacio());
        // El organizador que lo registra queda como organizador (se puede cambiar por el departamento)
        if (auth != null && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ORGANIZADOR"))) {
            itch.tspw.model.Usuario usuario = serviceUsuario.buscarPorUsername(auth.getName());
            if (usuario != null) {
                evento.setOrganizador(usuario.getNombreCompleto());
            }
        }

        model.addAttribute("evento", evento);
        cargarCatalogos(model);
        return "evento/formEvento";
    }

    @PostMapping("/guardar")
    public String guardarEvento(Evento evento, Model model, RedirectAttributes attributes) {
        if (evento.getCategoria() != null && evento.getCategoria().getId() != null) {
            evento.setCategoria(serviceCategoria.buscarPorId(evento.getCategoria().getId()));
        } else {
            evento.setCategoria(null);
        }

        // Estado que tenía el evento antes de guardar (null si es un evento nuevo)
        String estadoAnterior = null;

        // Si es edición, mantenemos el espacio original de la base de datos por seguridad
        if (evento.getId() != null) {
            Evento original = serviceEvento.buscarPorId(evento.getId());
            if (original != null) {
                evento.setEspacio(original.getEspacio());
                estadoAnterior = original.getEstado();
            }
        } else {
            // Si es nuevo, asignamos el espacio seleccionado y estado PROGRAMADO por defecto
            if (evento.getEspacio() != null && evento.getEspacio().getId() != null) {
                evento.setEspacio(serviceEspacio.buscarPorId(evento.getEspacio().getId()));
            } else {
                evento.setEspacio(null);
            }
            if (evento.getEstado() == null || evento.getEstado().isBlank()) {
                evento.setEstado("PROGRAMADO");
            }
        }

        // "¿Al aire libre?" no se captura: se hereda del espacio asignado
        evento.setEsAlAireLibre(evento.getEspacio() != null
                && Boolean.TRUE.equals(evento.getEspacio().getEsAlAireLibre()));

        // Validación estricta de negocio: Cupo Máximo vs Capacidad del Espacio
        String error = null;
        if (evento.getEspacio() == null) {
            error = "Debes seleccionar un espacio válido para el evento.";
        } else if (!"DISPONIBLE".equalsIgnoreCase(evento.getEspacio().getEstado())) {
            error = "El espacio '" + evento.getEspacio().getNombre() + "' no está disponible actualmente.";
        } else if (evento.getCupoMaximo() == null || evento.getCupoMaximo() <= 0) {
            error = "El cupo máximo debe ser mayor a 0.";
        } else if (evento.getEspacio().getCapacidad() != null 
                && evento.getCupoMaximo() > evento.getEspacio().getCapacidad()) {
            error = "Error lógico: El cupo máximo (" + evento.getCupoMaximo() 
                  + ") supera la capacidad máxima de '" + evento.getEspacio().getNombre() 
                  + "' (" + evento.getEspacio().getCapacidad() + " personas).";
        }

        if (error == null) {
            try {
                serviceEvento.guardar(evento);
            } catch (IllegalArgumentException ex) {
                error = ex.getMessage();
            }
        }

        if (error != null) {
            if (evento.getCategoria() == null) {
                evento.setCategoria(new Categoria());
            }
            if (evento.getEspacio() == null) {
                evento.setEspacio(new Espacio());
            }
            model.addAttribute("error", error);
            model.addAttribute("evento", evento);
            cargarCatalogos(model);
            return "evento/formEvento";
        }

        // Escenario 4: si el organizador cambió el estado (cancelar, reprogramar, etc.), se avisa a los inscritos
        boolean cambioEstado = estadoAnterior != null && evento.getEstado() != null
                && !estadoAnterior.equalsIgnoreCase(evento.getEstado());
        if (cambioEstado) {
            int avisados = notificarCambioEstado(evento);
            attributes.addFlashAttribute("msg", "El evento se guardó correctamente. Estado actualizado a "
                    + evento.getEstado() + " y se notificó a " + avisados + " participante(s).");
        } else {
            attributes.addFlashAttribute("msg", "El evento se guardó correctamente.");
        }
        return "redirect:/evento/listarevento";
    }

    @GetMapping("/detalle/{id}")
    public String verDetalleEvento(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Evento evento = serviceEvento.buscarPorId(id);
        if (evento == null || evento.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "El evento no existe.");
            return "redirect:/evento/listarevento";
        }
        model.addAttribute("evento", evento);
        return "evento/detalleEvento";
    }

    @GetMapping("/editaevento/{id}")
    public String editarEvento(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Evento evento = serviceEvento.buscarPorId(id);
        if (evento == null || evento.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "El evento no existe.");
            return "redirect:/evento/listarevento";
        }
        if (evento.getCategoria() == null) {
            evento.setCategoria(new Categoria());
        }
        if (evento.getEspacio() == null) {
            evento.setEspacio(new Espacio());
        }
        model.addAttribute("evento", evento);
        cargarCatalogos(model);
        return "evento/formEvento";
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/eliminar/{id}")
    public String eliminarEvento(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceEvento.eliminar(id);
        attributes.addFlashAttribute("msg", "El evento fue eliminado correctamente.");
        return "redirect:/evento/listarevento";
    }

    // Genera una notificación para cada alumno INSCRITO o EN_LISTA_ESPERA del evento
    private int notificarCambioEstado(Evento evento) {
        return serviceNotificacion.notificarInscritos(evento.getId(),
                "Aviso importante: evento " + evento.getEstado() + " - " + evento.getTitulo(),
                "El organizador actualizó el estado del evento '" + evento.getTitulo() + "' a: " + evento.getEstado() + ".");
    }

    // Listas para los <select> del formulario
    private void cargarCatalogos(Model model) {
        model.addAttribute("categorias", serviceCategoria.buscarTodas());
        model.addAttribute("espacios", serviceEspacio.buscarTodos());
    }
}