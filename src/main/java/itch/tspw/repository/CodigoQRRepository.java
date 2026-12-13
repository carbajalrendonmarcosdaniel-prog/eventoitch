package itch.tspw.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import itch.tspw.model.CodigoQR;

public interface CodigoQRRepository extends JpaRepository<CodigoQR, Integer> {

    Optional<CodigoQR> findByInscripcionIdAndEstatus(Integer inscripcionId, Integer estatus);

    Optional<CodigoQR> findByInscripcionId(Integer inscripcionId);

    Optional<CodigoQR> findByCodigoHashAndEstatus(String codigoHash, Integer estatus);
}
