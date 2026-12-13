package itch.tspw.service.jpa;

import java.util.List;
import itch.tspw.model.Categoria;

public interface ICategoriaServiceJpa {
    List<Categoria> buscarTodas();
    Categoria buscarPorId(Integer id);
    void guardar(Categoria categoria);
    void eliminar(Integer id);
    List<Categoria> buscarPorIdONombre(Integer id, String nombre);
}