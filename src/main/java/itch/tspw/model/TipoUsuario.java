package itch.tspw.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Catálogo de tipos de usuario (y roles de acceso):
 * ESTUDIANTE, DOCENTE, ADMINISTRADOR, ORGANIZADOR, INVITADO.
 */
@Entity
@Table(name = "tipo_usuario")
public class TipoUsuario {

    public static final String ESTUDIANTE = "ESTUDIANTE";
    public static final String DOCENTE = "DOCENTE";
    public static final String ADMINISTRADOR = "ADMINISTRADOR";
    public static final String ORGANIZADOR = "ORGANIZADOR";
    public static final String INVITADO = "INVITADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 30)
    private String nombre;

    @Column(length = 255)
    private String descripcion;

    // 1 = ACTIVO, 0 = INACTIVO (Borrado lógico)
    @Column(nullable = false)
    private Integer estatus = 1;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }
}
