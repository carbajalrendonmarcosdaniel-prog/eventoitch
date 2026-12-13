package itch.tspw.controller;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.model.Autenticacion;
import itch.tspw.model.TipoUsuario;
import itch.tspw.model.Usuario;
import itch.tspw.service.jpa.IUsuarioServiceJpa;
import itch.tspw.util.Utileria;

/** Módulo 1 - Usuarios (solo ADMINISTRADOR). */
@Controller
@RequestMapping("/usuario")
public class UsuarioController {

    @Autowired
    private IUsuarioServiceJpa serviceUsuario;

    @Value("${eventoitch.ruta.imagenes}")
    private String rutaImagenes;

    @GetMapping("/listausuario")
    public String listar(@RequestParam(name = "texto", required = false) String texto,
                         @RequestParam(name = "tipoId", required = false) Integer tipoId,
                         Model model) {
        model.addAttribute("usuarios", serviceUsuario.listar(texto, tipoId));
        model.addAttribute("tipos", serviceUsuario.listarTipos());
        model.addAttribute("filtroTexto", texto);
        model.addAttribute("filtroTipo", tipoId);
        return "usuario/tablaUsuario";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        Usuario u = new Usuario();
        u.setTipoUsuario(new TipoUsuario());
        return formulario(u, null, model);
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable("id") Integer id, Model model, RedirectAttributes attributes) {
        Usuario u = serviceUsuario.buscarPorId(id);
        if (u == null) {
            attributes.addFlashAttribute("error", "El usuario no existe.");
            return "redirect:/usuario/listausuario";
        }
        Autenticacion a = serviceUsuario.buscarCredenciales(id);
        return formulario(u, a != null ? a.getUsername() : null, model);
    }

    private String formulario(Usuario u, String username, Model model) {
        model.addAttribute("usuario", u);
        model.addAttribute("username", username);
        model.addAttribute("tipos", serviceUsuario.listarTipos());
        return "usuario/formUsuario";
    }

    @PostMapping("/guardar")
    public String guardar(@ModelAttribute("usuario") Usuario usuario,
                          @RequestParam(name = "username", required = false) String username,
                          @RequestParam(name = "password", required = false) String password,
                          @RequestParam(name = "archivoImagen", required = false) MultipartFile foto,
                          Model model, RedirectAttributes attributes) {
        if (foto != null && !foto.isEmpty()) {
            String nombre = Utileria.guardarArchivo(foto, rutaImagenes);
            if (nombre != null) {
                usuario.setFotografia(nombre);
            }
        }
        try {
            Usuario g = serviceUsuario.guardar(usuario, username, password);
            attributes.addFlashAttribute("msg", "Se guardó el usuario '" + g.getNombreCompleto() + "'.");
            return "redirect:/usuario/listausuario";
        } catch (IllegalArgumentException ex) {
            if (usuario.getTipoUsuario() == null) {
                usuario.setTipoUsuario(new TipoUsuario());
            }
            model.addAttribute("error", ex.getMessage());
            return formulario(usuario, username, model);
        }
    }

    // Borrado lógico: usuario y credenciales pasan a estatus 0
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, Principal principal, RedirectAttributes attributes) {
        try {
            serviceUsuario.eliminar(id, principal.getName());
            attributes.addFlashAttribute("msg", "Usuario dado de baja. Si se vuelve a registrar con el mismo número de control o RFC, se reactiva.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/usuario/listausuario";
    }

    // Catálogo de tipos de usuario (roles) con cuántos usuarios tiene cada uno
    @GetMapping("/tipos")
    public String tipos(Model model) {
        Map<TipoUsuario, Long> conteo = new LinkedHashMap<>();
        for (TipoUsuario t : serviceUsuario.listarTipos()) {
            conteo.put(t, serviceUsuario.contarPorTipo(t.getId()));
        }
        model.addAttribute("conteo", conteo);
        return "usuario/tiposUsuario";
    }
}
