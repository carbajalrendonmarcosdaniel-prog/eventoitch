package itch.tspw.service.jpa;

import itch.tspw.model.CodigoQR;
import itch.tspw.model.Inscripcion;

public interface ICodigoQRServiceJpa {
    CodigoQR generarParaInscripcion(Inscripcion inscripcion);
    CodigoQR buscarPorInscripcion(Integer inscripcionId);
    CodigoQR buscarPorHash(String codigoHash);
}
