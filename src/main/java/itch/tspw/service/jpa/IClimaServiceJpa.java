package itch.tspw.service.jpa;

import java.util.List;

import itch.tspw.model.Clima;
import itch.tspw.model.Evento;

public interface IClimaServiceJpa {

    // Decisiones que puede tomar el organizador ante un evento en riesgo
    enum Decision { MANTENER, CAMBIAR_UBICACION, REPROGRAMAR, CANCELAR }

    // Todos los eventos vigentes (al aire libre o techados): cualquiera puede consultar su clima
    List<Evento> listarEventosVigentes();

    // Al aire libre según el espacio donde se realizará (su próxima agenda o el del evento)
    boolean esAlAireLibre(Evento evento);

    // Escenario 3: consulta la API externa, guarda el resultado y marca EN_RIESGO si aplica
    Clima consultar(Integer eventoId);

    Clima ultimaConsulta(Integer eventoId);

    List<Clima> historial(Integer eventoId);

    // Escenario 4: el organizador decide; el sistema nunca cancela solo. Devuelve el mensaje para la vista.
    String decidir(Integer eventoId, Decision decision);

    int getUmbralLluvia();

    double getUmbralViento();
}
