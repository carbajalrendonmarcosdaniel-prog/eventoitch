package itch.tspw.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.model.CodigoQR;
import itch.tspw.model.Evento;
import itch.tspw.model.Inscripcion;
import itch.tspw.model.TipoUsuario;
import itch.tspw.model.Usuario;
import itch.tspw.service.jpa.IUsuarioServiceJpa;
import itch.tspw.service.jpa.ICodigoQRServiceJpa;
import itch.tspw.service.jpa.IEventoServiceJpa;
import itch.tspw.service.jpa.IInscripcionServiceJpa;

@Controller
@RequestMapping("/inscripcion")
public class InscripcionController {

    @Autowired
    private IInscripcionServiceJpa serviceInscripcion;

    @Autowired
    private IEventoServiceJpa serviceEvento;

    @Autowired
    private ICodigoQRServiceJpa serviceQR;

    @Autowired
    private IUsuarioServiceJpa serviceUsuario;

    // Lista general o filtrada por evento: /inscripcion/listainscripcion?eventoId=1
    @GetMapping("/listainscripcion")
    public String listar(@RequestParam(name = "eventoId", required = false) Integer eventoId, Model model) {
        if (eventoId != null) {
            Evento evento = serviceEvento.buscarPorId(eventoId);
            model.addAttribute("inscripciones", serviceInscripcion.listarPorEvento(eventoId));
            model.addAttribute("eventoFiltro", evento);
            model.addAttribute("totalInscritos", serviceInscripcion.contarInscritosConfirmados(eventoId));
            model.addAttribute("totalEnEspera", serviceInscripcion.contarEnListaEspera(eventoId));
        } else {
            model.addAttribute("inscripciones", serviceInscripcion.listarActivas());
        }
        model.addAttribute("eventos", serviceEvento.buscarTodos());
        return "inscripcion/tablaInscripcion";
    }

    @GetMapping("/nueva")
    public String nueva(@RequestParam(name = "eventoId", required = false) Integer eventoId, Model model) {
        Inscripcion inscripcion = new Inscripcion();
        Evento evento = (eventoId != null) ? serviceEvento.buscarPorId(eventoId) : null;
        inscripcion.setEvento(evento != null ? evento : new Evento());
        inscripcion.setUsuario(new Usuario());
        model.addAttribute("inscripcion", inscripcion);
        cargarCatalogos(model);
        model.addAttribute("modo", "registrado");
        return "inscripcion/formInscripcion";
    }

    private void cargarCatalogos(Model model) {
        model.addAttribute("eventos", serviceEvento.buscarTodos());
        model.addAttribute("participantes", serviceUsuario.listarParticipantes());
        // Para dar de alta a un participante nuevo: solo estudiante, docente o invitado
        model.addAttribute("tiposParticipante", serviceUsuario.listarTipos().stream()
                .filter(t -> t.getNombre().equals("ESTUDIANTE") || t.getNombre().equals("DOCENTE")
                        || t.getNombre().equals("INVITADO"))
                .toList());
    }

    // modo = "registrado": se elige de la lista.  modo = "nuevo": se da de alta al participante y se inscribe.
    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("inscripcion") Inscripcion inscripcion,
                          @RequestParam(name = "modo", defaultValue = "registrado") String modo,
                          @RequestParam(name = "nuevoNombre", required = false) String nuevoNombre,
                          @RequestParam(name = "nuevoApellidos", required = false) String nuevoApellidos,
                          @RequestParam(name = "nuevoNumeroControl", required = false) String nuevoNumeroControl,
                          @RequestParam(name = "nuevoEmail", required = false) String nuevoEmail,
                          @RequestParam(name = "nuevoTelefono", required = false) String nuevoTelefono,
                          @RequestParam(name = "nuevoTipoId", required = false) Integer nuevoTipoId,
                          RedirectAttributes attributes, Model model) {
        String altaMsg = "";
        try {
            if ("nuevo".equals(modo)) {
                if (nuevoNumeroControl == null || nuevoNumeroControl.trim().length() < 6) {
                    throw new IllegalArgumentException("El número de control o RFC debe tener al menos 6 caracteres.");
                }
                boolean tipoValido = serviceUsuario.listarTipos().stream().anyMatch(t -> t.getId().equals(nuevoTipoId)
                        && (t.getNombre().equals("ESTUDIANTE") || t.getNombre().equals("DOCENTE") || t.getNombre().equals("INVITADO")));
                if (!tipoValido) {
                    throw new IllegalArgumentException("Selecciona si el participante es estudiante, docente o invitado.");
                }
                Usuario existente = serviceUsuario.buscarPorNumeroControl(nuevoNumeroControl.trim());
                if (existente != null) {
                    // Ya estaba registrado: se usa su perfil y no se duplica
                    inscripcion.setUsuario(existente);
                    altaMsg = " (ya estaba registrado; se usó su perfil)";
                } else {
                    Usuario u = new Usuario();
                    u.setNombre(nuevoNombre);
                    u.setApellidos(nuevoApellidos);
                    u.setNumeroControl(nuevoNumeroControl);
                    u.setEmail(nuevoEmail);
                    u.setTelefono(nuevoTelefono);
                    TipoUsuario tipo = new TipoUsuario();
                    tipo.setId(nuevoTipoId);
                    u.setTipoUsuario(tipo);
                    // Cuenta de acceso: usuario y contraseña inicial = número de control o RFC
                    Usuario nuevo = serviceUsuario.guardar(u, null, nuevoNumeroControl.trim());
                    inscripcion.setUsuario(nuevo);
                    altaMsg = " Se dio de alta como usuario (usuario y contraseña: " + nuevo.getNumeroControl() + ").";
                }
            }
            Inscripcion guardada = serviceInscripcion.registrarInscripcion(inscripcion);
            if (guardada.getEstado() == Inscripcion.EstadoInscripcion.INSCRITO) {
                attributes.addFlashAttribute("msg",
                        "Inscripción confirmada para '" + guardada.getEstudiante() + "'. Código QR generado." + altaMsg);
            } else {
                attributes.addFlashAttribute("msg",
                        "Cupo lleno: '" + guardada.getEstudiante() + "' quedó registrado en LISTA DE ESPERA." + altaMsg);
            }
            return "redirect:/inscripcion/listainscripcion";
        } catch (IllegalArgumentException ex) {
            if (inscripcion.getEvento() == null) {
                inscripcion.setEvento(new Evento());
            }
            if (inscripcion.getUsuario() == null || "nuevo".equals(modo)) {
                inscripcion.setUsuario(new Usuario());
            }
            model.addAttribute("inscripcion", inscripcion);
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("modo", modo);
            // Se conservan los datos capturados del participante nuevo
            model.addAttribute("nuevoNombre", nuevoNombre);
            model.addAttribute("nuevoApellidos", nuevoApellidos);
            model.addAttribute("nuevoNumeroControl", nuevoNumeroControl);
            model.addAttribute("nuevoEmail", nuevoEmail);
            model.addAttribute("nuevoTelefono", nuevoTelefono);
            model.addAttribute("nuevoTipoId", nuevoTipoId);
            cargarCatalogos(model);
            return "inscripcion/formInscripcion";
        }
    }

    // Cancela la inscripción y, si había lista de espera, sube automáticamente al primero
    @GetMapping("/cancelar/{id}")
    public String cancelar(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        try {
            String resultado = serviceInscripcion.cancelarInscripcionYPromoverEspera(id);
            attributes.addFlashAttribute("msg", resultado);
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/inscripcion/listainscripcion";
    }

    @GetMapping("/qr/{id}")
    public String verQR(@PathVariable("id") Integer idInscripcion, Model model, RedirectAttributes attributes) {
        Inscripcion ins = serviceInscripcion.buscarPorId(idInscripcion);
        if (ins == null || ins.getEstatus() != 1 || ins.getEstado() != Inscripcion.EstadoInscripcion.INSCRITO) {
            attributes.addFlashAttribute("error", "Solo los alumnos con estado INSCRITO cuentan con Código QR activo.");
            return "redirect:/inscripcion/listainscripcion";
        }
        CodigoQR qr = serviceQR.buscarPorInscripcion(idInscripcion);
        if (qr == null) {
            qr = serviceQR.generarParaInscripcion(ins);
        }
        model.addAttribute("inscripcion", ins);
        model.addAttribute("qr", qr);
        return "inscripcion/verQR";
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceInscripcion.eliminarLogico(id);
        attributes.addFlashAttribute("msg", "Registro de inscripción dado de baja correctamente.");
        return "redirect:/inscripcion/listainscripcion";
    }
}
