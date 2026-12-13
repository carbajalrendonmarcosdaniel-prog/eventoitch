package itch.tspw.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.DiaHabilitado;

public interface DiaHabilitadoRepository extends JpaRepository<DiaHabilitado, Integer> {

    List<DiaHabilitado> findByEstatusOrderByFechaAsc(Integer estatus);

    boolean existsByFechaAndEstatus(LocalDate fecha, Integer estatus);

    // Para reactivar si el día ya se había habilitado antes y se dio de baja
    Optional<DiaHabilitado> findByFecha(LocalDate fecha);
}
