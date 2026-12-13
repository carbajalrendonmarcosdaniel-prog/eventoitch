package itch.tspw.service.jpa;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import itch.tspw.model.Agenda;
import itch.tspw.model.Evento;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.EventoRepository;
import itch.tspw.repository.InscripcionRepository;
import itch.tspw.model.Inscripcion.EstadoInscripcion;

@Service
public class EventoServiceJpa implements IEventoServiceJpa {

    @Autowired
    private EventoRepository repoEvento;

    @Autowired
    private AgendaRepository repoAgenda;

    @Autowired
    private InscripcionRepository repoInscripcion;

    @Autowired
    private INotificacionServiceJpa serviceNotificacion;

    @Override
    public List<Evento> buscarTodos() {
        return repoEvento.findByEstatus(1);
    }

    @Override
    public Evento buscarPorId(Integer id) {
        return repoEvento.findById(id).orElse(null);
    }

    @Override
    public void guardar(Evento evento) {
        // Edición: no puede repetir el título de otro evento activo
        if (evento.getId() != null && evento.getTitulo() != null) {
            Optional<Evento> otro = repoEvento.findByTituloIgnoreCase(evento.getTitulo().trim());
            if (otro.isPresent() && !otro.get().getId().equals(evento.getId())
                    && otro.get().getEstatus() != null && otro.get().getEstatus() == 1) {
                throw new IllegalArgumentException("Ya existe otro evento activo con el título '" + otro.get().getTitulo() + "'.");
            }
            // El cupo no puede quedar por debajo de los participantes ya inscritos
            long inscritos = repoInscripcion.countByEventoIdAndEstadoAndEstatus(evento.getId(), EstadoInscripcion.INSCRITO, 1);
            if (evento.getCupoMaximo() != null && evento.getCupoMaximo() < inscritos) {
                throw new IllegalArgumentException("El cupo máximo (" + evento.getCupoMaximo()
                        + ") no puede ser menor que los " + inscritos + " participantes ya inscritos.");
            }
        }
        if (evento.getId() == null && evento.getTitulo() != null) {
            Optional<Evento> existente = repoEvento.findByTituloIgnoreCase(evento.getTitulo().trim());
            if (existente.isPresent()) {
                Evento evReactivar = existente.get();
                if (evReactivar.getEstatus() != null && evReactivar.getEstatus() == 1) {
                    throw new IllegalArgumentException("Ya existe un evento activo con el título '"
                            + evReactivar.getTitulo() + "'.");
                }
                evReactivar.setDescripcion(evento.getDescripcion());
                evReactivar.setCategoria(evento.getCategoria());
                evReactivar.setEspacio(evento.getEspacio());
                evReactivar.setOrganizador(evento.getOrganizador());
                evReactivar.setCupoMaximo(evento.getCupoMaximo());
                evReactivar.setEsAlAireLibre(evento.getEsAlAireLibre());
                evReactivar.setEstado(evento.getEstado());
                evReactivar.setEstatus(1);
                repoEvento.save(evReactivar);
                return;
            }
        }
        evento.setEstatus(1);
        repoEvento.save(evento);
    }

    @Override
    public void eliminar(Integer id) {
        Evento ev = buscarPorId(id);
        if (ev != null) {
            // Se avisa a los inscritos antes de dar de baja el evento
            serviceNotificacion.notificarInscritos(id, "Evento dado de baja - " + ev.getTitulo(),
                    "El evento '" + ev.getTitulo() + "' fue dado de baja por el organizador y ya no se realizará.");
            ev.setEstatus(0);
            repoEvento.save(ev);
            // Sus horarios en la Agenda también se dan de baja para liberar el espacio
            for (Agenda ag : repoAgenda.findByEventoIdAndEstatus(id, 1)) {
                ag.setEstatus(0);
                repoAgenda.save(ag);
            }
        }
    }

    @Override
    public List<Evento> buscarEventos(Integer id, String nombre, String lugar) {
        if (id != null) {
            List<Evento> lista = new ArrayList<>();
            repoEvento.findByIdAndEstatus(id, 1).ifPresent(lista::add);
            return lista;
        }
        if (nombre != null && !nombre.trim().isEmpty()) {
            return repoEvento.findByTituloContainingIgnoreCaseAndEstatus(nombre.trim(), 1);
        }
        if (lugar != null && !lugar.trim().isEmpty()) {
            return repoEvento.findByEspacioNombreContainingIgnoreCaseAndEstatus(lugar.trim(), 1);
        }
        return buscarTodos();
    }
}