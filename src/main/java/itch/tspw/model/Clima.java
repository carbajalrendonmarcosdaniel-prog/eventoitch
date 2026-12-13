package itch.tspw.model;

import java.time.LocalDate;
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
 * Módulo 12: resultado de una consulta a la API meteorológica para un evento al aire libre.
 * Cada consulta se guarda (historial); la más reciente es la que se usa para decidir.
 */
@Entity
@Table(name = "clima")
public class Clima {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "evento_id", nullable = false)
    private Evento evento;

    // Día del evento al que corresponde el pronóstico
    @Column(name = "fecha_evento", nullable = false)
    private LocalDate fechaEvento;

    @Column(nullable = false, length = 100)
    private String ciudad;

    private Double latitud;
    private Double longitud;

    // Promedio en el horario del evento (°C)
    private Double temperatura;

    // Máxima en el horario del evento (%)
    @Column(name = "probabilidad_lluvia")
    private Integer probabilidadLluvia;

    @Column(name = "condicion_climatica", length = 100)
    private String condicionClimatica;

    // Máxima en el horario del evento (km/h)
    @Column(name = "velocidad_viento")
    private Double velocidadViento;

    @Column(name = "fecha_consulta", nullable = false)
    private LocalDateTime fechaConsulta = LocalDateTime.now();

    @Column(name = "alerta_riesgo", nullable = false)
    private Boolean alertaRiesgo = false;

    // Por qué se marcó el riesgo (lluvia, viento, tormenta)
    @Column(name = "motivo_riesgo", length = 255)
    private String motivoRiesgo;

    // 1 = ACTIVO, 0 = INACTIVO (Borrado lógico)
    @Column(nullable = false)
    private Integer estatus = 1;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Evento getEvento() { return evento; }
    public void setEvento(Evento evento) { this.evento = evento; }

    public LocalDate getFechaEvento() { return fechaEvento; }
    public void setFechaEvento(LocalDate fechaEvento) { this.fechaEvento = fechaEvento; }

    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }

    public Double getLatitud() { return latitud; }
    public void setLatitud(Double latitud) { this.latitud = latitud; }

    public Double getLongitud() { return longitud; }
    public void setLongitud(Double longitud) { this.longitud = longitud; }

    public Double getTemperatura() { return temperatura; }
    public void setTemperatura(Double temperatura) { this.temperatura = temperatura; }

    public Integer getProbabilidadLluvia() { return probabilidadLluvia; }
    public void setProbabilidadLluvia(Integer probabilidadLluvia) { this.probabilidadLluvia = probabilidadLluvia; }

    public String getCondicionClimatica() { return condicionClimatica; }
    public void setCondicionClimatica(String condicionClimatica) { this.condicionClimatica = condicionClimatica; }

    public Double getVelocidadViento() { return velocidadViento; }
    public void setVelocidadViento(Double velocidadViento) { this.velocidadViento = velocidadViento; }

    public LocalDateTime getFechaConsulta() { return fechaConsulta; }
    public void setFechaConsulta(LocalDateTime fechaConsulta) { this.fechaConsulta = fechaConsulta; }

    public Boolean getAlertaRiesgo() { return alertaRiesgo; }
    public void setAlertaRiesgo(Boolean alertaRiesgo) { this.alertaRiesgo = alertaRiesgo; }

    public String getMotivoRiesgo() { return motivoRiesgo; }
    public void setMotivoRiesgo(String motivoRiesgo) { this.motivoRiesgo = motivoRiesgo; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }
}
