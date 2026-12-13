package itch.tspw.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.TipoUsuario;

public interface TipoUsuarioRepository extends JpaRepository<TipoUsuario, Integer> {

    List<TipoUsuario> findByEstatusOrderByIdAsc(Integer estatus);

    Optional<TipoUsuario> findByNombre(String nombre);
}
