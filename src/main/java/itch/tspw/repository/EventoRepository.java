package itch.tspw.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import itch.tspw.model.Evento;

public interface EventoRepository extends JpaRepository<Evento, Integer> {

    List<Evento> findByEstatus(Integer estatus);

    Optional<Evento> findByIdAndEstatus(Integer id, Integer estatus);

    // Buscar por nombre (título del evento)
    List<Evento> findByTituloContainingIgnoreCaseAndEstatus(String titulo, Integer estatus);

    // Buscar por lugar (nombre del espacio o ubicación física)
    List<Evento> findByEspacioNombreContainingIgnoreCaseAndEstatus(String lugar, Integer estatus);

    // Para impedir borrar una categoría o un espacio que siguen en uso
    long countByCategoriaIdAndEstatus(Integer categoriaId, Integer estatus);

    long countByEspacioIdAndEstatus(Integer espacioId, Integer estatus);

    // Para propagar "al aire libre" cuando se edita el espacio
    List<Evento> findByEspacioIdAndEstatus(Integer espacioId, Integer estatus);

    // Para reactivar si ya existía con estatus 0
    Optional<Evento> findByTituloIgnoreCase(String titulo);
}