package itch.tspw.service.jpa;

import java.util.List;

import itch.tspw.model.Inscripcion;
import itch.tspw.model.Notificacion;
import itch.tspw.model.Notificacion.TipoNotificacion;

public interface INotificacionServiceJpa {
    List<Notificacion> listarActivas();
    void crearNotificacion(String usuario, String titulo, String mensaje, TipoNotificacion tipo);
    // Notificación dirigida al participante de una inscripción (queda ligada a su número de control/RFC)
    void notificar(Inscripcion inscripcion, String titulo, String mensaje);
    // Notificación dirigida a un usuario registrado (por ejemplo, la respuesta a su solicitud)
    void notificarUsuario(itch.tspw.model.Usuario usuario, String titulo, String mensaje);
    void marcarComoLeida(Integer id);
    void eliminarLogico(Integer id);
    long contarNoLeidas();
    // Avisa a todos los inscritos (INSCRITO o EN_LISTA_ESPERA) de un evento; devuelve cuántos fueron
    int notificarInscritos(Integer eventoId, String titulo, String mensaje);
    // Portal del estudiante
    List<Notificacion> listarDe(String numeroControl);
    long contarNoLeidasDe(String numeroControl);
    Notificacion buscarPorId(Integer id);
}
