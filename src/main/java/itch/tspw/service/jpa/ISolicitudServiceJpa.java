package itch.tspw.service.jpa;

import java.util.List;

import itch.tspw.model.Solicitud;
import itch.tspw.model.Usuario;

public interface ISolicitudServiceJpa {
    // Administrador
    List<Solicitud> buscarTodas(String estado);
    Solicitud buscarPorId(Integer id);
    long contarPendientes();
    // Aprueba: ORGANIZAR_EVENTO crea el evento; INSCRIPCION inscribe al participante. Devuelve el mensaje.
    String aprobar(Integer id, String respuesta);
    String rechazar(Integer id, String respuesta);
    void eliminar(Integer id);
    // Participante
    List<Solicitud> buscarPorUsuario(Integer usuarioId);
    void proponerEvento(Usuario usuario, Solicitud solicitud);
    void solicitarInscripcion(Usuario usuario, Integer eventoId, String comentario);
    void cancelar(Integer id, Usuario usuario);
}
