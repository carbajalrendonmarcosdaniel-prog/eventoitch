package itch.tspw.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.Reporte;

public interface ReporteRepository extends JpaRepository<Reporte, Integer> {

    List<Reporte> findByEstatusOrderByFechaGeneracionDesc(Integer estatus);
}
