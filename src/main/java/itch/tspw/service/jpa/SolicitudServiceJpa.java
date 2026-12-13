package itch.tspw.service.jpa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import itch.tspw.model.Categoria;
import itch.tspw.model.Espacio;
import itch.tspw.model.Evento;
import itch.tspw.model.Inscripcion;
import itch.tspw.model.Solicitud;
import itch.tspw.model.Solicitud.EstadoSolicitud;
import itch.tspw.model.Solicitud.TipoSolicitud;
import itch.tspw.model.TipoUsuario;
import itch.tspw.model.Usuario;
import itch.tspw.repository.CategoriaRepository;
import itch.tspw.repository.EspacioRepository;
import itch.tspw.repository.EventoRepository;
import itch.tspw.repository.SolicitudRepository;

@Service
public class SolicitudServiceJpa implements ISolicitudServiceJpa {

    @Autowired
    private SolicitudRepository repoSolicitud;

    @Autowired
    private EventoRepository repoEvento;

    @Autowired
    private CategoriaRepository repoCategoria;

    @Autowired
    private EspacioRepository repoEspacio;

    @Autowired
    private IEventoServiceJpa serviceEvento;

    @Autowired
    private IInscripcionServiceJpa serviceInscripcion;

    @Autowired
    private INotificacionServiceJpa serviceNotificacion;

    // ---- Administrador ----
    @Override
    public List<Solicitud> buscarTodas(String estado) {
        if (estado != null && !estado.isBlank()) {
            return repoSolicitud.findByEstadoAndEstatusOrderByFechaSolicitudAsc(EstadoSolicitud.valueOf(estado), 1);
        }
        return repoSolicitud.findByEstatusOrderByFechaSolicitudDesc(1);
    }

    @Override
    public Solicitud buscarPorId(Integer id) {
        return repoSolicitud.findById(id).filter(s -> s.getEstatus() == 1).orElse(null);
    }

    @Override
    public long contarPendientes() {
        return repoSolicitud.countByEstadoAndEstatus(EstadoSolicitud.PENDIENTE, 1);
    }

    private Solicitud pendiente(Integer id) {
        Solicitud s = buscarPorId(id);
        if (s == null) {
            throw new IllegalArgumentException("La solicitud no existe.");
        }
        if (s.getEstado() != EstadoSolicitud.PENDIENTE) {
            throw new IllegalArgumentException("La solicitud ya fue " + s.getEstado().name().toLowerCase() + ".");
        }
        return s;
    }

    @Override
    @Transactional
    public String aprobar(Integer id, String respuesta) {
        Solicitud s = pendiente(id);
        String mensaje;
        if (s.getTipo() == TipoSolicitud.ORGANIZAR_EVENTO) {
            // Se crea el evento con los datos propuestos; el solicitante queda como organizador
            Espacio espacio = s.getEspacio();
            if (espacio == null || espacio.getEstatus() != 1) {
                throw new IllegalArgumentException("El espacio propuesto ya no está disponible; rechaza la solicitud o pide otro.");
            }
            if (s.getCupoMaximo() != null && espacio.getCapacidad() != null && s.getCupoMaximo() > espacio.getCapacidad()) {
                throw new IllegalArgumentException("El cupo propuesto (" + s.getCupoMaximo() + ") rebasa la capacidad de '"
                        + espacio.getNombre() + "' (" + espacio.getCapacidad() + ").");
            }
            Evento ev = new Evento();
            ev.setTitulo(s.getTitulo().trim());
            ev.setDescripcion(s.getDescripcion());
            ev.setCategoria(s.getCategoria());
            ev.setEspacio(espacio);
            ev.setOrganizador(s.getUsuario().getNombreCompleto());
            ev.setCupoMaximo(s.getCupoMaximo());
            ev.setEsAlAireLibre(Boolean.TRUE.equals(espacio.getEsAlAireLibre()));
            ev.setEstado("PROGRAMADO");
            serviceEvento.guardar(ev); // valida que no exista otro evento activo con el mismo título
            s.setEvento(repoEvento.findByTituloIgnoreCase(ev.getTitulo()).orElse(null));
            mensaje = "Se aprobó y se creó el evento '" + ev.getTitulo() + "'. Ahora prográmale fecha y hora en la Agenda.";
            serviceNotificacion.notificarUsuario(s.getUsuario(), "Solicitud aprobada - " + ev.getTitulo(),
                    "Tu propuesta de evento '" + ev.getTitulo() + "' fue aprobada. Pronto aparecerá con su fecha en la cartelera."
                            + textoRespuesta(respuesta));
        } else {
            // Se inscribe al docente / invitado como si lo hiciera el organizador
            Inscripcion ins = new Inscripcion();
            ins.setEvento(s.getEvento());
            ins.setUsuario(s.getUsuario());
            Inscripcion guardada = serviceInscripcion.registrarInscripcion(ins);
            mensaje = "Se aprobó: '" + guardada.getEstudiante() + "' quedó "
                    + (guardada.getEstado() == Inscripcion.EstadoInscripcion.INSCRITO ? "INSCRITO (con su código QR)" : "en LISTA DE ESPERA")
                    + " en '" + s.getEvento().getTitulo() + "'.";
        }
        s.setEstado(EstadoSolicitud.APROBADA);
        s.setRespuesta(respuesta);
        s.setFechaRespuesta(LocalDateTime.now());
        repoSolicitud.save(s);
        return mensaje;
    }

    @Override
    @Transactional
    public String rechazar(Integer id, String respuesta) {
        Solicitud s = pendiente(id);
        s.setEstado(EstadoSolicitud.RECHAZADA);
        s.setRespuesta(respuesta);
        s.setFechaRespuesta(LocalDateTime.now());
        repoSolicitud.save(s);
        String sobre = s.getTipo() == TipoSolicitud.ORGANIZAR_EVENTO ? s.getTitulo() : s.getEvento().getTitulo();
        serviceNotificacion.notificarUsuario(s.getUsuario(), "Solicitud rechazada - " + sobre,
                "Tu solicitud (" + s.getTipo().getEtiqueta().toLowerCase() + ": '" + sobre + "') fue rechazada." + textoRespuesta(respuesta));
        return "Se rechazó la solicitud de '" + s.getUsuario().getNombreCompleto() + "'.";
    }

    // Borrado lógico: estatus = 0
    @Override
    public void eliminar(Integer id) {
        repoSolicitud.findById(id).ifPresent(s -> {
            s.setEstatus(0);
            repoSolicitud.save(s);
        });
    }

    // ---- Participante ----
    @Override
    public List<Solicitud> buscarPorUsuario(Integer usuarioId) {
        return repoSolicitud.findByUsuarioIdAndEstatusOrderByFechaSolicitudDesc(usuarioId, 1);
    }

    @Override
    public void proponerEvento(Usuario usuario, Solicitud datos) {
        if (datos.getTitulo() == null || datos.getTitulo().isBlank()) {
            throw new IllegalArgumentException("Escribe el nombre del evento que propones.");
        }
        if (datos.getCupoMaximo() == null || datos.getCupoMaximo() < 1) {
            throw new IllegalArgumentException("Indica el cupo (cuántas personas esperas).");
        }
        if (datos.getFechaPropuesta() != null && datos.getFechaPropuesta().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("La fecha propuesta no puede ser pasada.");
        }
        Categoria categoria = datos.getCategoria() != null && datos.getCategoria().getId() != null
                ? repoCategoria.findById(datos.getCategoria().getId()).orElse(null) : null;
        Espacio espacio = datos.getEspacio() != null && datos.getEspacio().getId() != null
                ? repoEspacio.findById(datos.getEspacio().getId()).orElse(null) : null;
        if (categoria == null || espacio == null) {
            throw new IllegalArgumentException("Elige la categoría y el espacio que propones.");
        }
        Solicitud s = new Solicitud();
        s.setTipo(TipoSolicitud.ORGANIZAR_EVENTO);
        s.setUsuario(usuario);
        s.setTitulo(datos.getTitulo().trim());
        s.setDescripcion(datos.getDescripcion());
        s.setCategoria(categoria);
        s.setEspacio(espacio);
        s.setCupoMaximo(datos.getCupoMaximo());
        s.setFechaPropuesta(datos.getFechaPropuesta());
        s.setComentario(datos.getComentario());
        s.setEstado(EstadoSolicitud.PENDIENTE);
        s.setFechaSolicitud(LocalDateTime.now());
        s.setEstatus(1);
        repoSolicitud.save(s);
    }

    @Override
    public void solicitarInscripcion(Usuario usuario, Integer eventoId, String comentario) {
        // El estudiante se inscribe solo; docentes e invitados lo piden y el administrador lo aprueba
        if (!usuario.esTipo(TipoUsuario.DOCENTE) && !usuario.esTipo(TipoUsuario.INVITADO)) {
            throw new IllegalArgumentException("Los estudiantes se inscriben directamente con el botón «Inscribirme».");
        }
        Evento evento = repoEvento.findById(eventoId).filter(e -> e.getEstatus() == 1)
                .orElseThrow(() -> new IllegalArgumentException("El evento no existe."));
        if (repoSolicitud.existsByUsuarioIdAndEventoIdAndTipoAndEstadoAndEstatus(usuario.getId(), eventoId,
                TipoSolicitud.INSCRIPCION, EstadoSolicitud.PENDIENTE, 1)) {
            throw new IllegalArgumentException("Ya tienes una solicitud pendiente para '" + evento.getTitulo() + "'.");
        }
        Solicitud s = new Solicitud();
        s.setTipo(TipoSolicitud.INSCRIPCION);
        s.setUsuario(usuario);
        s.setEvento(evento);
        s.setComentario(comentario);
        s.setEstado(EstadoSolicitud.PENDIENTE);
        s.setFechaSolicitud(LocalDateTime.now());
        s.setEstatus(1);
        repoSolicitud.save(s);
    }

    // El participante puede retirar una solicitud que siga pendiente
    @Override
    public void cancelar(Integer id, Usuario usuario) {
        Solicitud s = pendiente(id);
        if (!s.getUsuario().getId().equals(usuario.getId())) {
            throw new IllegalArgumentException("La solicitud no es tuya.");
        }
        s.setEstatus(0);
        repoSolicitud.save(s);
    }

    private static String textoRespuesta(String respuesta) {
        return (respuesta == null || respuesta.isBlank()) ? "" : " Comentario: " + respuesta.trim();
    }
}
