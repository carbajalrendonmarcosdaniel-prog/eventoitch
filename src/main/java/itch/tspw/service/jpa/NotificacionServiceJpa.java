package itch.tspw.service.jpa;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import itch.tspw.model.Inscripcion;
import itch.tspw.model.Notificacion;
import itch.tspw.model.Notificacion.TipoNotificacion;
import itch.tspw.repository.InscripcionRepository;
import itch.tspw.repository.NotificacionRepository;

@Service
public class NotificacionServiceJpa implements INotificacionServiceJpa {

    @Autowired
    private NotificacionRepository repoNotificacion;

    @Autowired
    private InscripcionRepository repoInscripcion;

    @Override
    public List<Notificacion> listarActivas() {
        return repoNotificacion.findByEstatusOrderByFechaEnvioDesc(1);
    }

    @Override
    public void crearNotificacion(String usuario, String titulo, String mensaje, TipoNotificacion tipo) {
        Notificacion notif = new Notificacion();
        notif.setUsuario(usuario);
        notif.setTitulo(titulo);
        notif.setMensaje(mensaje);
        notif.setTipo(tipo != null ? tipo : TipoNotificacion.SISTEMA);
        notif.setFechaEnvio(LocalDateTime.now());
        notif.setLeido(false);
        notif.setEstatus(1);
        repoNotificacion.save(notif);
    }

    @Override
    public void notificar(Inscripcion ins, String titulo, String mensaje) {
        Notificacion notif = new Notificacion();
        notif.setUsuario(ins.getEstudiante());
        notif.setNumeroControl(ins.getNumeroControl());
        notif.setTitulo(titulo);
        notif.setMensaje(mensaje);
        notif.setTipo(TipoNotificacion.SISTEMA);
        notif.setFechaEnvio(LocalDateTime.now());
        notif.setLeido(false);
        notif.setEstatus(1);
        repoNotificacion.save(notif);
    }

    @Override
    public void notificarUsuario(itch.tspw.model.Usuario usuario, String titulo, String mensaje) {
        Notificacion notif = new Notificacion();
        notif.setUsuario(usuario.getNombreCompleto());
        notif.setNumeroControl(usuario.getNumeroControl());
        notif.setTitulo(titulo.length() > 150 ? titulo.substring(0, 150) : titulo);
        notif.setMensaje(mensaje);
        notif.setTipo(TipoNotificacion.SISTEMA);
        notif.setFechaEnvio(LocalDateTime.now());
        notif.setLeido(false);
        notif.setEstatus(1);
        repoNotificacion.save(notif);
    }

    @Override
    public List<Notificacion> listarDe(String numeroControl) {
        return numeroControl == null ? List.of()
                : repoNotificacion.findByNumeroControlIgnoreCaseAndEstatusOrderByFechaEnvioDesc(numeroControl, 1);
    }

    @Override
    public long contarNoLeidasDe(String numeroControl) {
        return numeroControl == null ? 0 : repoNotificacion.countByNumeroControlIgnoreCaseAndLeidoFalseAndEstatus(numeroControl, 1);
    }

    @Override
    public Notificacion buscarPorId(Integer id) {
        return repoNotificacion.findById(id).filter(n -> n.getEstatus() == 1).orElse(null);
    }

    @Override
    public void marcarComoLeida(Integer id) {
        repoNotificacion.findById(id).ifPresent(n -> {
            n.setLeido(true);
            repoNotificacion.save(n);
        });
    }

    // Borrado lógico: estatus = 0
    @Override
    public void eliminarLogico(Integer id) {
        repoNotificacion.findById(id).ifPresent(n -> {
            n.setEstatus(0);
            repoNotificacion.save(n);
        });
    }

    @Override
    public int notificarInscritos(Integer eventoId, String titulo, String mensaje) {
        int total = 0;
        for (Inscripcion ins : repoInscripcion.findByEventoIdAndEstatusOrderByFechaInscripcionAsc(eventoId, 1)) {
            if (ins.getEstado() == Inscripcion.EstadoInscripcion.CANCELADO) {
                continue;
            }
            notificar(ins, titulo, mensaje);
            total++;
        }
        return total;
    }

    @Override
    public long contarNoLeidas() {
        return repoNotificacion.countByLeidoFalseAndEstatus(1);
    }
}
