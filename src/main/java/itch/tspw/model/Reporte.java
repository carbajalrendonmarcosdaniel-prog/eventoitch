package itch.tspw.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Módulo 13: reporte generado. datosResumen guarda la tabla de resultados como texto
 * (primera línea = encabezados, columnas separadas por tabulador) para poder volver
 * a consultarlo tal como se generó, aunque los datos cambien después.
 */
@Entity
@Table(name = "reporte")
public class Reporte {

    public enum TipoReporte {
        RESUMEN_GENERAL("Resumen general"),
        ASISTENCIA_POR_EVENTO("Asistencia por evento"),
        ASISTENCIA_POR_PARTICIPANTE("Asistencia por participante (estudiantes-eventos)"),
        PARTICIPACION_POR_CATEGORIA("Participación por categoría"),
        OCUPACION_POR_ESPACIO("Ocupación por espacio");

        private final String etiqueta;
        TipoReporte(String etiqueta) { this.etiqueta = etiqueta; }
        public String getEtiqueta() { return etiqueta; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_reporte", nullable = false, length = 40, columnDefinition = "VARCHAR(40)")
    private TipoReporte tipoReporte;

    @Column(name = "parametros_filtro", length = 255)
    private String parametrosFiltro;

    @Column(name = "fecha_generacion", nullable = false)
    private LocalDateTime fechaGeneracion = LocalDateTime.now();

    @Column(name = "datos_resumen", columnDefinition = "TEXT")
    private String datosResumen;

    // 1 = ACTIVO, 0 = INACTIVO (Borrado lógico)
    @Column(nullable = false)
    private Integer estatus = 1;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public TipoReporte getTipoReporte() { return tipoReporte; }
    public void setTipoReporte(TipoReporte tipoReporte) { this.tipoReporte = tipoReporte; }

    public String getParametrosFiltro() { return parametrosFiltro; }
    public void setParametrosFiltro(String parametrosFiltro) { this.parametrosFiltro = parametrosFiltro; }

    public LocalDateTime getFechaGeneracion() { return fechaGeneracion; }
    public void setFechaGeneracion(LocalDateTime fechaGeneracion) { this.fechaGeneracion = fechaGeneracion; }

    public String getDatosResumen() { return datosResumen; }
    public void setDatosResumen(String datosResumen) { this.datosResumen = datosResumen; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }
}
