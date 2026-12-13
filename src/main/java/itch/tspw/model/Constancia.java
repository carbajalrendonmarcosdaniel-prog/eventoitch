package itch.tspw.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Módulo 10: constancia de asistencia/participación. El PDF se genera al vuelo a partir
 * de estos datos, así que urlDocumentoPDF apunta a la ruta que lo produce.
 */
@Entity
@Table(name = "constancia")
public class Constancia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    // Una constancia por inscripción
    @ManyToOne
    @JoinColumn(name = "inscripcion_id", nullable = false, unique = true)
    private Inscripcion inscripcion;

    @ManyToOne
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    @Column(nullable = false, length = 150)
    private String estudiante;

    @Column(name = "folio_unico", nullable = false, unique = true, length = 40)
    private String folioUnico;

    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime fechaEmision = LocalDateTime.now();

    @Column(name = "url_documento_pdf", length = 255)
    private String urlDocumentoPDF;

    // CONSTANCIA_ASISTENCIA (estudiantes) o CONSTANCIA_PARTICIPACION (docentes e invitados)
    @Column(name = "plantilla_usada", length = 50)
    private String plantillaUsada;

    // Días con asistencia registrada / días del evento (se muestran en el PDF)
    @Column(name = "dias_asistidos")
    private Integer diasAsistidos;

    @Column(name = "dias_evento")
    private Integer diasEvento;

    // 1 = ACTIVO, 0 = INACTIVO (Borrado lógico)
    @Column(nullable = false)
    private Integer estatus = 1;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Inscripcion getInscripcion() { return inscripcion; }
    public void setInscripcion(Inscripcion inscripcion) { this.inscripcion = inscripcion; }

    public Evento getEvento() { return evento; }
    public void setEvento(Evento evento) { this.evento = evento; }

    public String getEstudiante() { return estudiante; }
    public void setEstudiante(String estudiante) { this.estudiante = estudiante; }

    public String getFolioUnico() { return folioUnico; }
    public void setFolioUnico(String folioUnico) { this.folioUnico = folioUnico; }

    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDateTime fechaEmision) { this.fechaEmision = fechaEmision; }

    public String getUrlDocumentoPDF() { return urlDocumentoPDF; }
    public void setUrlDocumentoPDF(String urlDocumentoPDF) { this.urlDocumentoPDF = urlDocumentoPDF; }

    public String getPlantillaUsada() { return plantillaUsada; }
    public void setPlantillaUsada(String plantillaUsada) { this.plantillaUsada = plantillaUsada; }

    public Integer getDiasAsistidos() { return diasAsistidos; }
    public void setDiasAsistidos(Integer diasAsistidos) { this.diasAsistidos = diasAsistidos; }

    public Integer getDiasEvento() { return diasEvento; }
    public void setDiasEvento(Integer diasEvento) { this.diasEvento = diasEvento; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }
}
