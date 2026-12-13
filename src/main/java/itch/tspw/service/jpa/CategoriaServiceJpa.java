package itch.tspw.service.jpa;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import itch.tspw.model.Categoria;
import itch.tspw.repository.CategoriaRepository;
import itch.tspw.repository.EventoRepository;

@Service
public class CategoriaServiceJpa implements ICategoriaServiceJpa {

    @Autowired
    private CategoriaRepository repoCategoria;

    @Autowired
    private EventoRepository repoEvento;

    @Override
    public List<Categoria> buscarTodas() {
        return repoCategoria.findByEstatus(1);
    }

    @Override
    public Categoria buscarPorId(Integer id) {
        return repoCategoria.findById(id).orElse(null);
    }

    @Override
    public void guardar(Categoria categoria) {
        // Edición: no puede repetir el nombre de otra categoría activa
        if (categoria.getId() != null && categoria.getNombre() != null) {
            Optional<Categoria> otra = repoCategoria.findByNombreIgnoreCase(categoria.getNombre().trim());
            if (otra.isPresent() && !otra.get().getId().equals(categoria.getId())
                    && otra.get().getEstatus() != null && otra.get().getEstatus() == 1) {
                throw new IllegalArgumentException("Ya existe otra categoría activa con el nombre '" + otra.get().getNombre() + "'.");
            }
        }
        // Si es nuevo registro, verificamos si ya existe en la BD (para reactivarlo a estatus = 1)
        if (categoria.getId() == null && categoria.getNombre() != null) {
            Optional<Categoria> existente = repoCategoria.findByNombreIgnoreCase(categoria.getNombre().trim());
            if (existente.isPresent()) {
                Categoria catReactivar = existente.get();
                // Si la que existe está ACTIVA no se reemplaza: sería un duplicado
                if (catReactivar.getEstatus() != null && catReactivar.getEstatus() == 1) {
                    throw new IllegalArgumentException("Ya existe una categoría activa con el nombre '"
                            + catReactivar.getNombre() + "'.");
                }
                catReactivar.setDescripcion(categoria.getDescripcion());
                catReactivar.setColorIdentificador(categoria.getColorIdentificador());
                catReactivar.setEstatus(1);
                repoCategoria.save(catReactivar);
                return;
            }
        }
        categoria.setEstatus(1);
        repoCategoria.save(categoria);
    }

    @Override
    public void eliminar(Integer id) {
        // Borrado lógico: cambia estatus a 0
        Categoria cat = buscarPorId(id);
        if (cat != null) {
            long enUso = repoEvento.countByCategoriaIdAndEstatus(id, 1);
            if (enUso > 0) {
                throw new IllegalArgumentException("No se puede eliminar la categoría '" + cat.getNombre()
                        + "' porque la usan " + enUso + " evento(s) activo(s).");
            }
            cat.setEstatus(0);
            repoCategoria.save(cat);
        }
    }

    @Override
    public List<Categoria> buscarPorIdONombre(Integer id, String nombre) {
        if (id != null) {
            List<Categoria> resultado = new ArrayList<>();
            repoCategoria.findByIdAndEstatus(id, 1).ifPresent(resultado::add);
            return resultado;
        }
        if (nombre != null && !nombre.trim().isEmpty()) {
            return repoCategoria.findByNombreContainingIgnoreCaseAndEstatus(nombre.trim(), 1);
        }
        return buscarTodas();
    }
}