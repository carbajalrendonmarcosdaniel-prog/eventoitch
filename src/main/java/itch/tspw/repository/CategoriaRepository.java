package itch.tspw.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import itch.tspw.model.Categoria;

public interface CategoriaRepository extends JpaRepository<Categoria, Integer> {

    List<Categoria> findByEstatus(Integer estatus);

    Optional<Categoria> findByIdAndEstatus(Integer id, Integer estatus);

    List<Categoria> findByNombreContainingIgnoreCaseAndEstatus(String nombre, Integer estatus);

    // Para verificar si ya existe al guardar y reactivarla si tenía estatus 0
    Optional<Categoria> findByNombreIgnoreCase(String nombre);
}