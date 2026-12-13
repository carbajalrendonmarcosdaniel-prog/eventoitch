package itch.tspw.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Autenticacion;

public interface AutenticacionRepository extends JpaRepository<Autenticacion, Integer> {

    Optional<Autenticacion> findByUsernameIgnoreCase(String username);

    Optional<Autenticacion> findByUsuarioId(Integer usuarioId);
}
