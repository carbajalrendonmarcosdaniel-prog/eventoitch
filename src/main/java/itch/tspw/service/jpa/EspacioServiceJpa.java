package itch.tspw.service.jpa;

import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import itch.tspw.model.Espacio;
import itch.tspw.model.Evento;
import itch.tspw.repository.EspacioRepository;
import itch.tspw.repository.EventoRepository;

@Service
public class EspacioServiceJpa implements IEspacioServiceJpa {

    @Autowired
    private EspacioRepository repoEspacio;

    @Autowired
    private EventoRepository repoEvento;

    @Autowired
    private itch.tspw.repository.AgendaRepository repoAgenda;

    @Override
    public List<Espacio> buscarTodos() {
        return repoEspacio.findByEstatus(1);
    }

    @Override
    public Espacio buscarPorId(Integer id) {
        return repoEspacio.findById(id).orElse(null);
    }

    @Override
    public void guardar(Espacio espacio) {
        if (espacio.getId() != null) {
            // Edición: no puede repetir el nombre de otro espacio activo
            if (espacio.getNombre() != null) {
                Optional<Espacio> otro = repoEspacio.findByNombreIgnoreCase(espacio.getNombre().trim());
                if (otro.isPresent() && !otro.get().getId().equals(espacio.getId())
                        && otro.get().getEstatus() != null && otro.get().getEstatus() == 1) {
                    throw new IllegalArgumentException("Ya existe otro espacio activo con el nombre '" + otro.get().getNombre() + "'.");
                }
            }
            // La capacidad no puede quedar por debajo del cupo de los eventos que usan este espacio
            if (espacio.getCapacidad() != null) {
                for (Evento ev : repoEvento.findByEspacioIdAndEstatus(espacio.getId(), 1)) {
                    if (ev.getCupoMaximo() != null && ev.getCupoMaximo() > espacio.getCapacidad()) {
                        throw new IllegalArgumentException("La capacidad (" + espacio.getCapacidad()
                                + ") es menor que el cupo del evento '" + ev.getTitulo() + "' (" + ev.getCupoMaximo() + ").");
                    }
                }
            }
        }
        if (espacio.getId() == null && espacio.getNombre() != null) {
            Optional<Espacio> existente = repoEspacio.findByNombreIgnoreCase(espacio.getNombre().trim());
            if (existente.isPresent()) {
                Espacio espReactivar = existente.get();
                if (espReactivar.getEstatus() != null && espReactivar.getEstatus() == 1) {
                    throw new IllegalArgumentException("Ya existe un espacio activo con el nombre '"
                            + espReactivar.getNombre() + "'.");
                }
                espReactivar.setTipo(espacio.getTipo());
                espReactivar.setCapacidad(espacio.getCapacidad());
                espReactivar.setEsAlAireLibre(espacio.getEsAlAireLibre());
                espReactivar.setUbicacionFisica(espacio.getUbicacionFisica());
                espReactivar.setEstado(espacio.getEstado());
                if (espacio.getFotoLugar() != null) {
                    espReactivar.setFotoLugar(espacio.getFotoLugar());
                }
                espReactivar.setEstatus(1);
                repoEspacio.save(espReactivar);
                return;
            }
        }
        espacio.setEstatus(1);
        Espacio guardado = repoEspacio.save(espacio);

        // Si cambió "al aire libre", los eventos de este espacio lo heredan
        boolean aireLibre = Boolean.TRUE.equals(guardado.getEsAlAireLibre());
        for (Evento ev : repoEvento.findByEspacioIdAndEstatus(guardado.getId(), 1)) {
            if (!Boolean.valueOf(aireLibre).equals(ev.getEsAlAireLibre())) {
                ev.setEsAlAireLibre(aireLibre);
                repoEvento.save(ev);
            }
        }
    }

    @Override
    public void eliminar(Integer id) {
        Espacio esp = buscarPorId(id);
        if (esp != null) {
            long enUso = repoEvento.countByEspacioIdAndEstatus(id, 1);
            if (enUso > 0) {
                throw new IllegalArgumentException("No se puede eliminar el espacio '" + esp.getNombre()
                        + "' porque está asignado a " + enUso + " evento(s) activo(s).");
            }
            // Tampoco si una agenda vigente lo usa (la agenda puede tener un espacio distinto al del evento)
            long agendas = repoAgenda.findByEstatus(1).stream()
                    .filter(a -> a.getEspacio() != null && id.equals(a.getEspacio().getId()))
                    .filter(a -> a.getEstadoDisponibilidad() != itch.tspw.model.Agenda.EstadoDisponibilidad.CANCELADO)
                    .filter(a -> !a.getFechaFin().isBefore(java.time.LocalDate.now()))
                    .count();
            if (agendas > 0) {
                throw new IllegalArgumentException("No se puede eliminar el espacio '" + esp.getNombre()
                        + "' porque tiene " + agendas + " horario(s) vigente(s) en la Agenda.");
            }
            esp.setEstatus(0);
            repoEspacio.save(esp);
        }
    }

    @Override
    public List<Espacio> buscarPorNombre(String nombre) {
        if (nombre != null && !nombre.trim().isEmpty()) {
            return repoEspacio.findByNombreContainingIgnoreCaseAndEstatus(nombre.trim(), 1);
        }
        return buscarTodos();
    }
}