package itch.tspw.service.jpa;

import java.util.List;

import itch.tspw.model.Constancia;
import itch.tspw.model.Evento;

public interface IConstanciaServiceJpa {
    List<Constancia> listar(Integer eventoId);
    // Eventos que ya terminaron (se les pueden emitir constancias)
    List<Evento> listarEventosTerminados();
    // Emite constancias a los inscritos que asistieron; devuelve el resumen para la vista
    String generarParaEvento(Integer eventoId);
    Constancia buscarPorFolio(String folio);
    byte[] generarPdf(Constancia constancia);
    void eliminarLogico(Integer id);
    // Portal del participante
    List<Constancia> listarDe(String numeroControl);
}
