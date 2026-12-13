package itch.tspw.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Clima;

public interface ClimaRepository extends JpaRepository<Clima, Integer> {

    // Consulta más reciente de un evento
    Optional<Clima> findFirstByEventoIdAndEstatusOrderByFechaConsultaDesc(Integer eventoId, Integer estatus);

    // Historial de consultas de un evento
    List<Clima> findByEventoIdAndEstatusOrderByFechaConsultaDesc(Integer eventoId, Integer estatus);
}
