package itch.tspw.service.jpa;

import java.util.List;

import itch.tspw.model.Inscripcion;

public interface IInscripcionServiceJpa {
    List<Inscripcion> listarActivas();
    List<Inscripcion> listarPorEvento(Integer eventoId);
    Inscripcion buscarPorId(Integer id);
    Inscripcion registrarInscripcion(Inscripcion inscripcion);
    String cancelarInscripcionYPromoverEspera(Integer idInscripcion);
    void eliminarLogico(Integer idInscripcion);
    long contarInscritosConfirmados(Integer eventoId);
    long contarEnListaEspera(Integer eventoId);
    // Portal del participante: sus inscripciones (por número de control o RFC)
    List<Inscripcion> listarDe(String numeroControl);
    // El estudiante se inscribe a sí mismo
    Inscripcion inscribirUsuario(itch.tspw.model.Usuario usuario, Integer eventoId);
}
