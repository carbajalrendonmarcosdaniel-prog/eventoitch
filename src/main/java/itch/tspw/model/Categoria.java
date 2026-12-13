package itch.tspw.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "Categorias")
public class Categoria {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String nombre; // Académico, Deportivo, etc.
    private String descripcion;
    private String colorIdentificador; // Ej: #FF5733 o nombre de color
    private Integer estatus = 1; // 1 = ACTIVO, 0 = INACTIVO

    public Categoria() {
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getColorIdentificador() { return colorIdentificador; }
    public void setColorIdentificador(String colorIdentificador) { this.colorIdentificador = colorIdentificador; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }
}