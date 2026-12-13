package itch.tspw.service.jpa;

import java.util.List;
import itch.tspw.model.Evento;

public interface IEventoServiceJpa {
    List<Evento> buscarTodos();
    Evento buscarPorId(Integer id);
    void guardar(Evento evento);
    void eliminar(Integer id);
    List<Evento> buscarEventos(Integer id, String nombre, String lugar);
}