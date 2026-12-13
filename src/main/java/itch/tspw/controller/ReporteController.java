package itch.tspw.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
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

import itch.tspw.model.Reporte;
import itch.tspw.model.Reporte.TipoReporte;
import itch.tspw.service.jpa.ICategoriaServiceJpa;
import itch.tspw.service.jpa.IEventoServiceJpa;
import itch.tspw.service.jpa.IReporteServiceJpa;

@Controller
@RequestMapping("/reporte")
public class ReporteController {

    @Autowired
    private IReporteServiceJpa serviceReporte;

    @Autowired
    private ICategoriaServiceJpa serviceCategoria;

    @Autowired
    private IEventoServiceJpa serviceEvento;

    // Formulario + historial; si llega ?id=, muestra ese reporte (tabla, gráfica y PDF incrustado)
    @GetMapping("/listareporte")
    public String listar(@RequestParam(name = "id", required = false) Integer id, Model model) {
        model.addAttribute("tipos", TipoReporte.values());
        model.addAttribute("categorias", serviceCategoria.buscarTodas());
        model.addAttribute("eventos", serviceEvento.buscarTodos());
        model.addAttribute("historial", serviceReporte.historial());
        if (id != null) {
            Reporte r = serviceReporte.buscarPorId(id);
            if (r != null) {
                model.addAttribute("reporte", r);
                model.addAttribute("filas", serviceReporte.filas(r));
                model.addAttribute("grafica", serviceReporte.grafica(r));
            }
        }
        return "reporte/tablaReporte";
    }

    @PostMapping("/generar")
    public String generar(@RequestParam("tipo") TipoReporte tipo,
                          @RequestParam(name = "modo", defaultValue = "rango") String modo,
                          @RequestParam(name = "dia", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
                          @RequestParam(name = "desde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                          @RequestParam(name = "hasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                          @RequestParam(name = "categoriaId", required = false) Integer categoriaId,
                          @RequestParam(name = "eventoId", required = false) Integer eventoId,
                          RedirectAttributes attributes) {
        try {
            // Un día específico = rango de un solo día
            if ("dia".equals(modo)) {
                if (dia == null) {
                    throw new IllegalArgumentException("Selecciona el día del reporte.");
                }
                desde = dia;
                hasta = dia;
            }
            Reporte r = serviceReporte.generar(tipo, desde, hasta, categoriaId, eventoId);
            return "redirect:/reporte/listareporte?id=" + r.getId();
        } catch (IllegalArgumentException ex) {
            attributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/reporte/listareporte";
        }
    }

    // PDF: se ve incrustado en la página y con ?descargar=true se descarga
    @GetMapping("/pdf/{id}")
    public ResponseEntity<byte[]> pdf(@PathVariable("id") Integer id,
                                      @RequestParam(name = "descargar", required = false) boolean descargar) {
        Reporte r = serviceReporte.buscarPorId(id);
        if (r == null) {
            return ResponseEntity.notFound().build();
        }
        String nombre = "reporte-" + r.getTipoReporte().name().toLowerCase() + "-" + r.getId() + ".pdf";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        (descargar ? ContentDisposition.attachment() : ContentDisposition.inline())
                                .filename(nombre).build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(serviceReporte.generarPdf(r));
    }

    // Descarga en CSV (se abre en Excel)
    @GetMapping("/csv/{id}")
    public ResponseEntity<byte[]> csv(@PathVariable("id") Integer id) {
        Reporte r = serviceReporte.buscarPorId(id);
        if (r == null) {
            return ResponseEntity.notFound().build();
        }
        // BOM para que Excel respete los acentos
        byte[] cuerpo = ("﻿" + serviceReporte.comoCsv(r)).getBytes(StandardCharsets.UTF_8);
        String nombre = "reporte-" + r.getTipoReporte().name().toLowerCase() + "-" + r.getId() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(nombre).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(cuerpo);
    }

    // Borrado lógico: estatus = 0
    @GetMapping("/eliminar/{id}")
    public String eliminar(@PathVariable("id") Integer id, RedirectAttributes attributes) {
        serviceReporte.eliminarLogico(id);
        attributes.addFlashAttribute("msg", "Reporte eliminado del historial.");
        return "redirect:/reporte/listareporte";
    }
}
