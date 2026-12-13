package itch.tspw.service.jpa;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import itch.tspw.model.Evento;
import itch.tspw.model.Inscripcion;
import itch.tspw.model.Inscripcion.EstadoInscripcion;
import itch.tspw.model.TipoUsuario;
import itch.tspw.model.Usuario;
import itch.tspw.model.Agenda;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.EventoRepository;
import itch.tspw.repository.InscripcionRepository;
import itch.tspw.repository.UsuarioRepository;

@Service
public class InscripcionServiceJpa implements IInscripcionServiceJpa {

    @Autowired
    private InscripcionRepository repoInscripcion;

    @Autowired
    private EventoRepository repoEvento;

    @Autowired
    private UsuarioRepository repoUsuario;

    @Autowired
    private AgendaRepository repoAgenda;

    @Autowired
    private ICodigoQRServiceJpa serviceQR;

    @Autowired
    private INotificacionServiceJpa serviceNotificacion;

    @Override
    public List<Inscripcion> listarActivas() {
        return repoInscripcion.findByEstatusOrderByFechaInscripcionDesc(1);
    }

    @Override
    public List<Inscripcion> listarPorEvento(Integer eventoId) {
        return repoInscripcion.findByEventoIdAndEstatusOrderByFechaInscripcionAsc(eventoId, 1);
    }

    @Override
    public Inscripcion buscarPorId(Integer id) {
        return repoInscripcion.findById(id).orElse(null);
    }

    @Override
    public long contarInscritosConfirmados(Integer eventoId) {
        return repoInscripcion.countByEventoIdAndEstadoAndEstatus(eventoId, EstadoInscripcion.INSCRITO, 1);
    }

    @Override
    public long contarEnListaEspera(Integer eventoId) {
        return repoInscripcion.countByEventoIdAndEstadoAndEstatus(eventoId, EstadoInscripcion.EN_LISTA_ESPERA, 1);
    }

    // Escenario 2: valida que el evento exista, esté disponible y aún tenga lugares.
    // Si el cupo está lleno, el alumno pasa automáticamente a LISTA DE ESPERA.
    @Override
    public List<Inscripcion> listarDe(String numeroControl) {
        if (numeroControl == null) {
            return List.of();
        }
        // No se muestran las inscripciones de eventos dados de baja (estatus 0)
        return repoInscripcion.findByNumeroControlIgnoreCaseAndEstatusOrderByFechaInscripcionDesc(numeroControl, 1).stream()
                .filter(i -> i.getEvento() != null && i.getEvento().getEstatus() != null && i.getEvento().getEstatus() == 1)
                .toList();
    }

    // Escenario 2 desde el portal: el estudiante consulta un evento y solicita su inscripción
    @Override
    @Transactional
    public Inscripcion inscribirUsuario(Usuario usuario, Integer eventoId) {
        if (usuario == null || !usuario.esTipo(TipoUsuario.ESTUDIANTE)) {
            throw new IllegalArgumentException("Solo los estudiantes se inscriben por su cuenta; a docentes e invitados los inscribe el organizador.");
        }
        Inscripcion ins = new Inscripcion();
        Evento ev = new Evento();
        ev.setId(eventoId);
        ins.setEvento(ev);
        ins.setUsuario(usuario);
        return registrarInscripcion(ins);
    }

    @Override
    @Transactional
    public Inscripcion registrarInscripcion(Inscripcion inscripcion) {
        if (inscripcion.getEvento() == null || inscripcion.getEvento().getId() == null) {
            throw new IllegalArgumentException("Debes seleccionar un evento.");
        }
        // El participante se elige de los usuarios registrados: sus datos se toman del perfil,
        // así no hay que volver a escribirlos cada vez que se inscribe a otro evento
        if (inscripcion.getUsuario() == null || inscripcion.getUsuario().getId() == null) {
            throw new IllegalArgumentException("Selecciona al participante registrado.");
        }
        Usuario u = repoUsuario.findById(inscripcion.getUsuario().getId())
                .filter(x -> x.getEstatus() == 1)
                .orElseThrow(() -> new IllegalArgumentException("El participante no existe o está dado de baja."));
        if (u.esTipo(TipoUsuario.DOCENTE)) {
            inscripcion.setTipoParticipante(Inscripcion.TipoParticipante.DOCENTE);
        } else if (u.esTipo(TipoUsuario.INVITADO)) {
            inscripcion.setTipoParticipante(Inscripcion.TipoParticipante.INVITADO);
        } else if (u.esTipo(TipoUsuario.ESTUDIANTE)) {
            inscripcion.setTipoParticipante(Inscripcion.TipoParticipante.ESTUDIANTE);
        } else {
            throw new IllegalArgumentException("Solo se inscriben estudiantes, docentes o invitados (no administradores ni organizadores).");
        }
        inscripcion.setUsuario(u);
        inscripcion.setEstudiante(u.getNombreCompleto());
        inscripcion.setNumeroControl(u.getNumeroControl());
        inscripcion.setEmail(u.getEmail());

        Evento evento = repoEvento.findById(inscripcion.getEvento().getId())
                .orElseThrow(() -> new IllegalArgumentException("El evento seleccionado no existe."));

        // Evento.estado es String: PROGRAMADO, EN_RIESGO, MANTENIDO, REPROGRAMADO, CAMBIO_UBICACION, CANCELADO, FINALIZADO
        if (evento.getEstatus() == null || evento.getEstatus() == 0
                || "CANCELADO".equalsIgnoreCase(evento.getEstado())
                || "FINALIZADO".equalsIgnoreCase(evento.getEstado())) {
            throw new IllegalArgumentException("El evento no se encuentra disponible para inscripciones.");
        }

        // No se puede inscribir a un evento cuyo horario en la Agenda ya terminó
        List<Agenda> agendas = repoAgenda.findByEventoIdAndEstatus(evento.getId(), 1).stream()
                .filter(a -> a.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.CANCELADO)
                .toList();
        LocalDateTime ahora = LocalDateTime.now();
        if (!agendas.isEmpty() && agendas.stream()
                .allMatch(a -> LocalDateTime.of(a.getFechaFin(), a.getHoraFin()).isBefore(ahora))) {
            throw new IllegalArgumentException("El evento '" + evento.getTitulo() + "' ya terminó; no admite inscripciones.");
        }

        String nombre = inscripcion.getEstudiante().trim();

        // Verificar si el participante ya tenía registro previo en este evento (relación con su usuario)
        Optional<Inscripcion> existente = repoInscripcion.findFirstByEventoIdAndUsuarioId(evento.getId(), u.getId());
        if (existente.isEmpty()) {
            // Registros anteriores sin id_usuario: se buscan por número de control
            existente = repoInscripcion.findFirstByEventoIdAndNumeroControlIgnoreCase(evento.getId(), u.getNumeroControl());
        }

        if (existente.isPresent()) {
            Inscripcion previa = existente.get();
            if (previa.getEstatus() == 1 && previa.getEstado() != EstadoInscripcion.CANCELADO) {
                throw new IllegalArgumentException("'" + nombre + "' ya está registrado(a) en este evento.");
            }
            // Reactivar registro previo (regla de estatus 0 -> 1) en lugar de duplicarlo
            inscripcion.setId(previa.getId());
        }

        long inscritosActuales = contarInscritosConfirmados(evento.getId());
        int cupo = evento.getCupoMaximo() != null ? evento.getCupoMaximo() : 0;

        inscripcion.setEvento(evento);
        inscripcion.setEstudiante(nombre);
        inscripcion.setFechaInscripcion(LocalDateTime.now());
        inscripcion.setEstatus(1);

        if (inscritosActuales < cupo) {
            inscripcion.setEstado(EstadoInscripcion.INSCRITO);
            Inscripcion guardada = repoInscripcion.save(inscripcion);

            // Generar el Código QR inmediatamente
            serviceQR.generarParaInscripcion(guardada);

            serviceNotificacion.notificar(guardada,
                    "Inscripción Confirmada - " + evento.getTitulo(),
                    "Tu inscripción al evento '" + evento.getTitulo() + "' ha sido confirmada y tu código QR de acceso ya está disponible.");
            return guardada;
        } else {
            // Cupo lleno: pasa a Lista de Espera
            inscripcion.setEstado(EstadoInscripcion.EN_LISTA_ESPERA);
            Inscripcion enEspera = repoInscripcion.save(inscripcion);

            serviceNotificacion.notificar(enEspera,
                    "En Lista de Espera - " + evento.getTitulo(),
                    "El cupo máximo (" + cupo + ") del evento '" + evento.getTitulo()
                            + "' está lleno. Quedaste registrado en Lista de Espera y subirás automáticamente si se libera un lugar.");
            return enEspera;
        }
    }

    // Cuando un alumno INSCRITO cancela, el primero en LISTA DE ESPERA (FIFO) sube a INSCRITO
    @Override
    @Transactional
    public String cancelarInscripcionYPromoverEspera(Integer idInscripcion) {
        Inscripcion actual = repoInscripcion.findById(idInscripcion)
                .orElseThrow(() -> new IllegalArgumentException("Inscripción no encontrada."));

        if (actual.getEstado() == EstadoInscripcion.CANCELADO) {
            throw new IllegalArgumentException("La inscripción de '" + actual.getEstudiante() + "' ya estaba cancelada.");
        }

        boolean estabaInscrito = (actual.getEstado() == EstadoInscripcion.INSCRITO);
        actual.setEstado(EstadoInscripcion.CANCELADO);
        repoInscripcion.save(actual);

        serviceNotificacion.notificar(actual,
                "Cancelación de Inscripción - " + actual.getEvento().getTitulo(),
                "Se ha cancelado tu inscripción al evento '" + actual.getEvento().getTitulo() + "'.");

        if (estabaInscrito) {
            Optional<Inscripcion> siguienteEnEspera = repoInscripcion
                    .findFirstByEventoIdAndEstadoAndEstatusOrderByFechaInscripcionAsc(
                            actual.getEvento().getId(), EstadoInscripcion.EN_LISTA_ESPERA, 1);

            if (siguienteEnEspera.isPresent()) {
                Inscripcion promovido = siguienteEnEspera.get();
                promovido.setEstado(EstadoInscripcion.INSCRITO);
                repoInscripcion.save(promovido);

                // Generar su Código QR al subir a INSCRITO
                serviceQR.generarParaInscripcion(promovido);

                serviceNotificacion.notificar(promovido,
                        "¡Lugar Asignado desde Lista de Espera! - " + promovido.getEvento().getTitulo(),
                        "Se liberó un cupo en '" + promovido.getEvento().getTitulo()
                                + "'. Pasaste automáticamente de Lista de Espera a INSCRITO y tu Código QR ya fue generado.");

                return "Se canceló la inscripción de '" + actual.getEstudiante()
                        + "' y subió automáticamente '" + promovido.getEstudiante() + "' de Lista de Espera a INSCRITO.";
            }
        }

        return "La inscripción de '" + actual.getEstudiante() + "' fue cancelada correctamente.";
    }

    // Borrado lógico: estatus = 0 (si estaba INSCRITO, primero libera el cupo y promueve a la lista de espera)
    @Override
    @Transactional
    public void eliminarLogico(Integer idInscripcion) {
        repoInscripcion.findById(idInscripcion).ifPresent(ins -> {
            if (ins.getEstado() == EstadoInscripcion.INSCRITO) {
                cancelarInscripcionYPromoverEspera(idInscripcion);
            }
            ins.setEstatus(0);
            repoInscripcion.save(ins);
        });
    }
}
