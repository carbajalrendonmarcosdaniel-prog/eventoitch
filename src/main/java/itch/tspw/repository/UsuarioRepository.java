package itch.tspw.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    List<Usuario> findByEstatusOrderByApellidosAscNombreAsc(Integer estatus);

    List<Usuario> findByTipoUsuarioIdAndEstatusOrderByApellidosAscNombreAsc(Integer tipoUsuarioId, Integer estatus);

    // Activos o inactivos: sirve para detectar duplicados y reactivar
    Optional<Usuario> findByNumeroControlIgnoreCase(String numeroControl);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    long countByTipoUsuarioIdAndEstatus(Integer tipoUsuarioId, Integer estatus);
}
