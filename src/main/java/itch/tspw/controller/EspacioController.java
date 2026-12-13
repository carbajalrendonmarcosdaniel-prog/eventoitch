package itch.tspw.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import itch.tspw.model.Espacio;
import itch.tspw.service.jpa.IEspacioServiceJpa;
import itch.tspw.util.Utileria;

@Controller
@RequestMapping("/espacio")
public class EspacioController {

    @Autowired
    private IEspacioServiceJpa serviceEspacio;

    @Value("${eventoitch.ruta.imagenes}")
    private String rutaImagenes;

    // Lista y búsqueda por nombre: /espacio/listaespacio?nombre=audi
    @GetMapping("/listaespacio")
    public String mostrarListaEspacio(
            @RequestParam(name = "nombre", required = false) String nombre,
            Model model) {

        List<Espacio> lista = serviceEspacio.buscarPorNombre(nombre);
        model.addAttribute("espacios", lista);
        model.addAttribute("filtroNombre", nombre);
        return "espacio/tablaEspacio";
    }

    @GetMapping("/nuevoespacio")
    public String nuevoEspacio(Model model) {
        model.addAttribute("espacio", new Espacio());
        return "espacio/formEspacio";
    }

    @PostMapping("/guardar")
    public String guardarEspacio(Espacio espacio, Model model, RedirectAttributes attributes,
            @RequestParam("archivoImagen") MultipartFile multiPart) {

        if (!multiPart.isEmpty()) {
            // Se subió una foto nueva
            String nombreImagen = Utileria.guardarArchivo(multiPart, rutaImagenes);
            if (nombreImagen != null) {
                // Si es edición, borramos del disco la foto anterior (si no es la default)
                if (espacio.getId() != null) {
                    Espacio anterior = serviceEspacio.buscarPorId(espacio.getId());
                    if (anterior != null && anterior.getFotoLugar() != null
                            && !anterior.getFotoLugar().equals("noImagen.jpg")) {
                        try {
                            java.nio.file.Files.deleteIfExists(
                                    java.nio.file.Paths.get(rutaImagenes + anterior.getFotoLugar()));
                        } catch (java.io.IOException e) {
                            System.out.println("Error al borrar la foto anterior: " + e.getMessage());
                        }
                    }
                }
                espacio.setFotoLugar(nombreImagen);
            }
        } else if (espacio.getId() != null) {
            // Edición sin foto nueva: conservamos la que ya tenía
            Espacio anterior = serviceEspacio.buscarPorId(espacio.getId());
            if (anterior != null) {
                espacio.setFotoLugar(anterior.getFotoLugar());
            }
        }

        if (espacio.getFotoLugar() == null || espacio.getFotoLugar().isBlank()) {
            espacio.setFotoLugar("noImagen.jpg");
        }

        try {
            serviceEspacio.guardar(espacio);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("espacio", espacio);
            model.addAttribute("error", ex.getMessage());
            return "espacio/formEspacio";
        }
        attributes.addFlashAttribute("msg", "El espacio se guardó correctamente.");
        return "redirect:/espacio/listaespacio";
    }

    @GetMapping("/detalle/{id}")
    public String verDetalleEspacio(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Espacio espacio = serviceEspacio.buscarPorId(id);
        if (espacio == null || espacio.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "El espacio no existe.");
            return "redirect:/espacio/listaespacio";
        }
        model.addAttribute("espacio", espacio);
        return "espacio/detalleEspacio";
    }

    @GetMapping("/editaespacio/{id}")
    public String editarEspacio(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Espacio espacio = serviceEspacio.buscarPorId(id);
        if (espacio == null || espacio.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "El espacio no existe.");
            return "redirect:/espacio/listaespacio";
        }
        model.addAttribute("espacio", espacio);
        return "espacio/formEspacio";
    }

    // Borrado lógico. NO se borra la foto del disco, porque el registro se puede reactivar.
    @GetMapping("/eliminar/{id}")
    public String eliminarEspacio(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        try {
            serviceEspacio.eliminar(id);
            attributes.addFlashAttribute("msg", "El espacio fue eliminado correctamente.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/espacio/listaespacio";
    }
}