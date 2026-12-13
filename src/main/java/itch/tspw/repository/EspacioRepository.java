package itch.tspw.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import itch.tspw.model.Espacio;

public interface EspacioRepository extends JpaRepository<Espacio, Integer> {

    List<Espacio> findByEstatus(Integer estatus);

    List<Espacio> findByNombreContainingIgnoreCaseAndEstatus(String nombre, Integer estatus);

    // Para reactivar si ya existía con estatus 0
    Optional<Espacio> findByNombreIgnoreCase(String nombre);
}