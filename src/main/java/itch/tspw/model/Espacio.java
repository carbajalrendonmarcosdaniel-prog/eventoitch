package itch.tspw.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "Espacios")
public class Espacio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String nombre; // Auditorio, Cancha, Lab. Cómputo
    private String fotoLugar = "noImagen.jpg";
    private String tipo; // AULA, AUDITORIO, CANCHA, LABORATORIO
    private Integer capacidad;
    private Boolean esAlAireLibre = false;
    private String ubicacionFisica;
    private String estado = "DISPONIBLE"; // DISPONIBLE, MANTENIMIENTO
    private Integer estatus = 1; // 1 = ACTIVO, 0 = INACTIVO

    public Espacio() {
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getFotoLugar() { return fotoLugar; }
    public void setFotoLugar(String fotoLugar) { this.fotoLugar = fotoLugar; }

    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }

    public Integer getCapacidad() { return capacidad; }
    public void setCapacidad(Integer capacidad) { this.capacidad = capacidad; }

    public Boolean getEsAlAireLibre() { return esAlAireLibre; }
    public void setEsAlAireLibre(Boolean esAlAireLibre) { this.esAlAireLibre = esAlAireLibre; }

    public String getUbicacionFisica() { return ubicacionFisica; }
    public void setUbicacionFisica(String ubicacionFisica) { this.ubicacionFisica = ubicacionFisica; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }
}