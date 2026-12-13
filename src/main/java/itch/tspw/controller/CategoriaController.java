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
import itch.tspw.service.jpa.ICategoriaServiceJpa;

@Controller
@RequestMapping("/categoria")
public class CategoriaController {

    @Autowired
    private ICategoriaServiceJpa serviceCategoria;

    // Lista y búsqueda por id o nombre: /categoria/listacategoria?id=1  o  ?nombre=acad
    @GetMapping("/listacategoria")
    public String mostrarListaCategoria(
            @RequestParam(name = "id", required = false) Integer id,
            @RequestParam(name = "nombre", required = false) String nombre,
            Model model) {

        List<Categoria> lista = serviceCategoria.buscarPorIdONombre(id, nombre);
        model.addAttribute("categorias", lista);
        model.addAttribute("filtroId", id);
        model.addAttribute("filtroNombre", nombre);
        return "categoria/tablaCategoria";
    }

    @GetMapping("/nuevacategoria")
    public String nuevaCategoria(Model model) {
        model.addAttribute("categoria", new Categoria());
        return "categoria/formCategoria";
    }

    @PostMapping("/guardar")
    public String guardarCategoria(Categoria categoria, Model model, RedirectAttributes attributes) {
        try {
            serviceCategoria.guardar(categoria);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("categoria", categoria);
            model.addAttribute("error", ex.getMessage());
            return "categoria/formCategoria";
        }
        attributes.addFlashAttribute("msg", "La categoría se guardó correctamente.");
        return "redirect:/categoria/listacategoria";
    }

    @GetMapping("/detalle/{id}")
    public String verDetalleCategoria(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Categoria categoria = serviceCategoria.buscarPorId(id);
        if (categoria == null || categoria.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "La categoría no existe.");
            return "redirect:/categoria/listacategoria";
        }
        model.addAttribute("categoria", categoria);
        return "categoria/detalleCategoria";
    }

    @GetMapping("/editacategoria/{id}")
    public String editarCategoria(@PathVariable("id") Integer id, Model model,
            RedirectAttributes attributes) {
        Categoria categoria = serviceCategoria.buscarPorId(id);
        if (categoria == null || categoria.getEstatus() != 1) {
            attributes.addFlashAttribute("msg", "La categoría no existe.");
            return "redirect:/categoria/listacategoria";
        }
        model.addAttribute("categoria", categoria);
        return "categoria/formCategoria";
    }

    // Borrado lógico: el servicio cambia estatus a 0
    @GetMapping("/eliminar/{id}")
    public String eliminarCategoria(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        try {
            serviceCategoria.eliminar(id);
            attributes.addFlashAttribute("msg", "La categoría fue eliminada correctamente.");
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/categoria/listacategoria";
    }
}