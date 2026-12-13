package itch.tspw.service.jpa;

import java.time.LocalDate;
import java.util.List;

import itch.tspw.model.Reporte;
import itch.tspw.model.Reporte.TipoReporte;
import itch.tspw.util.Grafica;

public interface IReporteServiceJpa {
    // Calcula las métricas con consultas JPA, guarda el reporte en el historial y lo devuelve.
    // Para un día específico, desde y hasta son la misma fecha.
    Reporte generar(TipoReporte tipo, LocalDate desde, LocalDate hasta, Integer categoriaId, Integer eventoId);
    List<Reporte> historial();
    Reporte buscarPorId(Integer id);
    // datosResumen convertido a filas (la primera es el encabezado)
    List<String[]> filas(Reporte reporte);
    // Gráfica de barras con los resultados del reporte
    Grafica grafica(Reporte reporte);
    String comoCsv(Reporte reporte);
    // PDF con logos, filtros, gráfica y tabla de resultados
    byte[] generarPdf(Reporte reporte);
    void eliminarLogico(Integer id);
}
