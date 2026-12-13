package itch.tspw.service.jpa;

import java.util.List;

import itch.tspw.model.Autenticacion;
import itch.tspw.model.TipoUsuario;
import itch.tspw.model.Usuario;

public interface IUsuarioServiceJpa {
    List<Usuario> listar(String texto, Integer tipoId);
    Usuario buscarPorId(Integer id);
    Autenticacion buscarCredenciales(Integer usuarioId);
    // Crea o actualiza el usuario y sus credenciales. En edición, password vacío conserva el anterior.
    Usuario guardar(Usuario usuario, String username, String password);
    void eliminar(Integer id, String usernameActual);
    Usuario buscarPorUsername(String username);
    // Usuario activo con ese número de control o RFC (null si no existe)
    Usuario buscarPorNumeroControl(String numeroControl);
    void registrarAcceso(String username);
    void cambiarPassword(String username, String actual, String nueva);
    List<TipoUsuario> listarTipos();
    // Estudiantes, docentes e invitados activos (los que se pueden inscribir a eventos)
    List<Usuario> listarParticipantes();
    long contarPorTipo(Integer tipoId);
}
