package itch.tspw.service.jpa;

import java.util.List;
import itch.tspw.model.Espacio;

public interface IEspacioServiceJpa {
    List<Espacio> buscarTodos();
    Espacio buscarPorId(Integer id);
    void guardar(Espacio espacio);
    void eliminar(Integer id);
    List<Espacio> buscarPorNombre(String nombre);
}