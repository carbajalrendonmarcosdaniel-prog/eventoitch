package itch.tspw.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Módulo 2 - Autenticación: credenciales y rol de acceso de cada usuario.
 * La contraseña se guarda cifrada con BCrypt (nunca en texto plano).
 */
@Entity
@Table(name = "autenticacion")
public class Autenticacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @OneToOne
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    // Rol de acceso: corresponde al tipo de usuario
    @ManyToOne
    @JoinColumn(name = "rol_id", nullable = false)
    private TipoUsuario rol;

    @Column(name = "ultimo_acceso")
    private LocalDateTime ultimoAcceso;

    // 1 = ACTIVO, 0 = INACTIVO (Borrado lógico)
    @Column(nullable = false)
    private Integer estatus = 1;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Usuario getUsuario() { return usuario; }
    public void setUsuario(Usuario usuario) { this.usuario = usuario; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public TipoUsuario getRol() { return rol; }
    public void setRol(TipoUsuario rol) { this.rol = rol; }

    public LocalDateTime getUltimoAcceso() { return ultimoAcceso; }
    public void setUltimoAcceso(LocalDateTime ultimoAcceso) { this.ultimoAcceso = ultimoAcceso; }

    public Integer getEstatus() { return estatus; }
    public void setEstatus(Integer estatus) { this.estatus = estatus; }
}
