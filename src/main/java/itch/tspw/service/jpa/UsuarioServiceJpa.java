package itch.tspw.service.jpa;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import itch.tspw.model.Autenticacion;
import itch.tspw.model.TipoUsuario;
import itch.tspw.model.Usuario;
import itch.tspw.repository.AutenticacionRepository;
import itch.tspw.repository.TipoUsuarioRepository;
import itch.tspw.repository.UsuarioRepository;

/** Módulos 1 y 2: usuarios y sus credenciales de acceso. */
@Service
public class UsuarioServiceJpa implements IUsuarioServiceJpa {

    private static final int MIN_PASSWORD = 6;

    @Autowired private UsuarioRepository repoUsuario;
    @Autowired private AutenticacionRepository repoAuth;
    @Autowired private TipoUsuarioRepository repoTipo;
    @Autowired private PasswordEncoder passwordEncoder;

    @Override
    public List<Usuario> listar(String texto, Integer tipoId) {
        List<Usuario> base = tipoId == null
                ? repoUsuario.findByEstatusOrderByApellidosAscNombreAsc(1)
                : repoUsuario.findByTipoUsuarioIdAndEstatusOrderByApellidosAscNombreAsc(tipoId, 1);
        if (texto == null || texto.isBlank()) {
            return base;
        }
        String t = texto.trim().toLowerCase();
        return base.stream().filter(u -> u.getNombreCompleto().toLowerCase().contains(t)
                || u.getNumeroControl().toLowerCase().contains(t)
                || u.getEmail().toLowerCase().contains(t)).toList();
    }

    @Override
    public Usuario buscarPorId(Integer id) {
        return id == null ? null : repoUsuario.findById(id).filter(u -> u.getEstatus() == 1).orElse(null);
    }

    @Override
    public Autenticacion buscarCredenciales(Integer usuarioId) {
        return usuarioId == null ? null : repoAuth.findByUsuarioId(usuarioId).orElse(null);
    }

    @Override
    @Transactional
    public Usuario guardar(Usuario u, String username, String password) {
        if (vacio(u.getNombre()) || vacio(u.getApellidos())) {
            throw new IllegalArgumentException("Captura el nombre y los apellidos.");
        }
        if (vacio(u.getNumeroControl())) {
            throw new IllegalArgumentException("Captura el número de control o RFC.");
        }
        if (vacio(u.getEmail()) || !u.getEmail().contains("@")) {
            throw new IllegalArgumentException("Captura un correo electrónico válido.");
        }
        if (u.getTipoUsuario() == null || u.getTipoUsuario().getId() == null) {
            throw new IllegalArgumentException("Selecciona el tipo de usuario.");
        }
        TipoUsuario tipo = repoTipo.findById(u.getTipoUsuario().getId())
                .orElseThrow(() -> new IllegalArgumentException("El tipo de usuario no existe."));

        u.setNombre(u.getNombre().trim());
        u.setApellidos(u.getApellidos().trim());
        u.setNumeroControl(u.getNumeroControl().trim().toUpperCase());
        u.setEmail(u.getEmail().trim().toLowerCase());
        u.setTipoUsuario(tipo);

        // Número de control / RFC repetido: si estaba dado de baja se reactiva (estatus 0 -> 1)
        Optional<Usuario> mismoNumero = repoUsuario.findByNumeroControlIgnoreCase(u.getNumeroControl());
        if (mismoNumero.isPresent() && !mismoNumero.get().getId().equals(u.getId())) {
            if (mismoNumero.get().getEstatus() == 1) {
                throw new IllegalArgumentException("Ya existe un usuario activo con el número de control o RFC '"
                        + u.getNumeroControl() + "'.");
            }
            if (u.getId() != null) {
                throw new IllegalArgumentException("El número de control o RFC '" + u.getNumeroControl()
                        + "' pertenece a un usuario dado de baja; regístralo como nuevo para reactivarlo.");
            }
            u.setId(mismoNumero.get().getId());
        }
        Optional<Usuario> mismoCorreo = repoUsuario.findByEmailIgnoreCase(u.getEmail());
        if (mismoCorreo.isPresent() && !mismoCorreo.get().getId().equals(u.getId())) {
            throw new IllegalArgumentException("El correo '" + u.getEmail() + "' ya lo usa otro usuario"
                    + (mismoCorreo.get().getEstatus() == 1 ? "." : " (dado de baja)."));
        }

        // Credenciales
        Autenticacion auth = u.getId() != null ? repoAuth.findByUsuarioId(u.getId()).orElse(null) : null;
        String user = vacio(username) ? u.getNumeroControl() : username.trim();
        Optional<Autenticacion> mismoUser = repoAuth.findByUsernameIgnoreCase(user);
        if (mismoUser.isPresent() && (auth == null || !mismoUser.get().getId().equals(auth.getId()))) {
            throw new IllegalArgumentException("El nombre de usuario '" + user + "' ya está ocupado.");
        }
        boolean nuevaPassword = !vacio(password);
        if (auth == null && !nuevaPassword) {
            throw new IllegalArgumentException("Captura una contraseña para el nuevo usuario.");
        }
        if (nuevaPassword && password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("La contraseña debe tener al menos " + MIN_PASSWORD + " caracteres.");
        }

        if (u.getId() != null && vacio(u.getFotografia())) {
            repoUsuario.findById(u.getId()).ifPresent(prev -> u.setFotografia(prev.getFotografia()));
        }
        u.setEstatus(1);
        Usuario guardado = repoUsuario.save(u);

        if (auth == null) {
            auth = new Autenticacion();
            auth.setUsuario(guardado);
        }
        auth.setUsername(user);
        if (nuevaPassword) {
            auth.setPasswordHash(passwordEncoder.encode(password));
        }
        auth.setRol(tipo);
        auth.setEstatus(1);
        repoAuth.save(auth);
        return guardado;
    }

    @Override
    @Transactional
    public void eliminar(Integer id, String usernameActual) {
        Usuario u = buscarPorId(id);
        if (u == null) {
            throw new IllegalArgumentException("El usuario no existe.");
        }
        Autenticacion auth = repoAuth.findByUsuarioId(id).orElse(null);
        if (auth != null && auth.getUsername().equalsIgnoreCase(usernameActual)) {
            throw new IllegalArgumentException("No puedes dar de baja tu propia cuenta.");
        }
        u.setEstatus(0);
        repoUsuario.save(u);
        if (auth != null) {
            auth.setEstatus(0);
            repoAuth.save(auth);
        }
    }

    @Override
    public Usuario buscarPorUsername(String username) {
        if (vacio(username)) {
            return null;
        }
        return repoAuth.findByUsernameIgnoreCase(username)
                .filter(a -> a.getEstatus() == 1)
                .map(Autenticacion::getUsuario)
                .filter(u -> u.getEstatus() == 1)
                .orElse(null);
    }

    @Override
    public Usuario buscarPorNumeroControl(String numeroControl) {
        if (vacio(numeroControl)) {
            return null;
        }
        return repoUsuario.findByNumeroControlIgnoreCase(numeroControl.trim())
                .filter(u -> u.getEstatus() == 1)
                .orElse(null);
    }

    @Override
    @Transactional
    public void registrarAcceso(String username) {
        repoAuth.findByUsernameIgnoreCase(username).ifPresent(a -> {
            a.setUltimoAcceso(LocalDateTime.now());
            repoAuth.save(a);
        });
    }

    @Override
    @Transactional
    public void cambiarPassword(String username, String actual, String nueva) {
        Autenticacion a = repoAuth.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new IllegalArgumentException("La cuenta no existe."));
        if (actual == null || !passwordEncoder.matches(actual, a.getPasswordHash())) {
            throw new IllegalArgumentException("La contraseña actual no es correcta.");
        }
        if (nueva == null || nueva.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("La nueva contraseña debe tener al menos " + MIN_PASSWORD + " caracteres.");
        }
        a.setPasswordHash(passwordEncoder.encode(nueva));
        repoAuth.save(a);
    }

    @Override
    public List<TipoUsuario> listarTipos() {
        return repoTipo.findByEstatusOrderByIdAsc(1);
    }

    @Override
    public List<Usuario> listarParticipantes() {
        return repoUsuario.findByEstatusOrderByApellidosAscNombreAsc(1).stream()
                .filter(u -> u.esTipo(TipoUsuario.ESTUDIANTE) || u.esTipo(TipoUsuario.DOCENTE)
                        || u.esTipo(TipoUsuario.INVITADO))
                .toList();
    }

    @Override
    public long contarPorTipo(Integer tipoId) {
        return repoUsuario.countByTipoUsuarioIdAndEstatus(tipoId, 1);
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }
}
