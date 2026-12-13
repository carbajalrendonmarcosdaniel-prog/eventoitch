package itch.tspw.service.jpa;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import itch.tspw.model.Agenda;
import itch.tspw.model.Clima;
import itch.tspw.model.Espacio;
import itch.tspw.model.Evento;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.ClimaRepository;
import itch.tspw.repository.EventoRepository;

/**
 * Módulo 12 - Clima. Consume la API pública de Open-Meteo (no requiere llave)
 * para obtener el pronóstico por hora del día del evento y determina si hay riesgo.
 */
@Service
public class ClimaServiceJpa implements IClimaServiceJpa {

    // Open-Meteo pronostica hasta 16 días hacia adelante
    private static final int DIAS_PRONOSTICO = 15;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired
    private ClimaRepository repoClima;

    @Autowired
    private EventoRepository repoEvento;

    @Autowired
    private AgendaRepository repoAgenda;

    @Autowired
    private INotificacionServiceJpa serviceNotificacion;

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    @Value("${eventoitch.clima.url:https://api.open-meteo.com/v1/forecast}")
    private String urlApi;

    @Value("${eventoitch.clima.ciudad:Chilpancingo}")
    private String ciudad;

    @Value("${eventoitch.clima.latitud:17.5506}")
    private double latitud;

    @Value("${eventoitch.clima.longitud:-99.5058}")
    private double longitud;

    // Umbrales definidos por el equipo para considerar riesgo
    @Value("${eventoitch.clima.umbral-lluvia:60}")
    private int umbralLluvia;

    @Value("${eventoitch.clima.umbral-viento:40}")
    private double umbralViento;

    private final RestClient restClient = RestClient.builder()
            .requestFactory(crearFabrica())
            .build();

    private static JdkClientHttpRequestFactory crearFabrica() {
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        JdkClientHttpRequestFactory f = new JdkClientHttpRequestFactory(http);
        f.setReadTimeout(Duration.ofSeconds(10));
        return f;
    }

    @Override
    public int getUmbralLluvia() { return umbralLluvia; }

    @Override
    public double getUmbralViento() { return umbralViento; }

    @Override
    public List<Evento> listarEventosVigentes() {
        return repoEvento.findByEstatus(1).stream()
                .filter(e -> !"CANCELADO".equalsIgnoreCase(e.getEstado()) && !"FINALIZADO".equalsIgnoreCase(e.getEstado()))
                .toList();
    }

    // Próximo horario vigente del evento en la Agenda (null si no tiene)
    private Agenda proximaAgenda(Integer eventoId) {
        LocalDate hoy = LocalDate.now();
        return repoAgenda.findByEventoIdAndEstatus(eventoId, 1).stream()
                .filter(a -> a.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.CANCELADO)
                .filter(a -> !a.getFechaFin().isBefore(hoy))
                .min(Comparator.comparing(Agenda::getFechaInicio))
                .orElse(null);
    }

    // "Al aire libre" lo determina el espacio donde realmente se hará: el de su próxima agenda
    // (puede ser distinto si se cambió de ubicación) o, si aún no se agenda, el del evento.
    @Override
    public boolean esAlAireLibre(Evento e) {
        Agenda ag = proximaAgenda(e.getId());
        Espacio esp = (ag != null && ag.getEspacio() != null) ? ag.getEspacio() : e.getEspacio();
        return esp != null && Boolean.TRUE.equals(esp.getEsAlAireLibre());
    }

    @Override
    public Clima ultimaConsulta(Integer eventoId) {
        return repoClima.findFirstByEventoIdAndEstatusOrderByFechaConsultaDesc(eventoId, 1).orElse(null);
    }

    @Override
    public List<Clima> historial(Integer eventoId) {
        return repoClima.findByEventoIdAndEstatusOrderByFechaConsultaDesc(eventoId, 1);
    }

    @Override
    @Transactional
    public Clima consultar(Integer eventoId) {
        Evento evento = repoEvento.findById(eventoId)
                .filter(e -> e.getEstatus() == 1)
                .orElseThrow(() -> new IllegalArgumentException("El evento no existe."));

        // Todos los eventos pueden consultar el clima; el riesgo solo se marca si es al aire libre
        boolean aireLibre = esAlAireLibre(evento);

        // Próximo día del evento según la Agenda
        LocalDate hoy = LocalDate.now();
        Agenda agenda = proximaAgenda(eventoId);
        if (agenda == null) {
            throw new IllegalArgumentException("El evento '" + evento.getTitulo()
                    + "' no tiene fechas próximas en la Agenda.");
        }

        // Próximo día en que el evento realmente se realiza (se saltan sábados/domingos no habilitados)
        LocalDate desde = agenda.getFechaInicio().isBefore(hoy) ? hoy : agenda.getFechaInicio();
        LocalDate fecha = serviceAgenda.primerDiaActivo(desde, agenda.getFechaFin());
        if (fecha == null) {
            throw new IllegalArgumentException("El evento '" + evento.getTitulo() + "' ya no tiene días hábiles por realizarse.");
        }
        long dias = ChronoUnit.DAYS.between(hoy, fecha);
        if (dias > DIAS_PRONOSTICO) {
            throw new IllegalArgumentException("El evento es el " + fecha.format(FMT)
                    + ": el pronóstico solo está disponible con " + DIAS_PRONOSTICO
                    + " días de anticipación. Consulta de nuevo a partir del "
                    + fecha.minusDays(DIAS_PRONOSTICO).format(FMT) + ".");
        }

        Map<?, ?> respuesta = llamarApi(fecha);
        Clima clima = analizar(respuesta, agenda.getHoraInicio(), agenda.getHoraFin());
        clima.setEvento(evento);
        clima.setFechaEvento(fecha);
        clima.setCiudad(ciudad);
        clima.setLatitud(latitud);
        clima.setLongitud(longitud);
        clima.setFechaConsulta(LocalDateTime.now());
        clima.setEstatus(1);
        // Espacio techado: el pronóstico es informativo y no pone el evento en riesgo
        if (!aireLibre) {
            if (clima.getAlertaRiesgo()) {
                clima.setMotivoRiesgo("Solo informativo (espacio techado): " + clima.getMotivoRiesgo());
            }
            clima.setAlertaRiesgo(false);
        }
        repoClima.save(clima);

        // El sistema NO cancela: solo marca el riesgo para que decida el organizador
        String estado = evento.getEstado() == null ? "PROGRAMADO" : evento.getEstado().toUpperCase();
        if (clima.getAlertaRiesgo()) {
            if (!estado.equals("MANTENIDO") && !estado.equals("EN_RIESGO")) {
                evento.setEstado("EN_RIESGO");
                repoEvento.save(evento);
            }
        } else if (estado.equals("EN_RIESGO")) {
            // Las condiciones mejoraron antes de que se tomara una decisión
            evento.setEstado("PROGRAMADO");
            repoEvento.save(evento);
        }
        return clima;
    }

    @Override
    @Transactional
    public String decidir(Integer eventoId, Decision decision) {
        Evento evento = repoEvento.findById(eventoId)
                .filter(e -> e.getEstatus() == 1)
                .orElseThrow(() -> new IllegalArgumentException("El evento no existe."));
        if (!"EN_RIESGO".equalsIgnoreCase(evento.getEstado())) {
            throw new IllegalArgumentException("Solo se puede tomar una decisión cuando el evento está EN_RIESGO (estado actual: "
                    + evento.getEstado() + ").");
        }

        String titulo = evento.getTitulo();
        switch (decision) {
            case MANTENER -> {
                evento.setEstado("MANTENIDO");
                repoEvento.save(evento);
                return "Se mantiene el evento '" + titulo + "' pese al pronóstico.";
            }
            case CANCELAR -> {
                evento.setEstado("CANCELADO");
                repoEvento.save(evento);
                for (Agenda a : repoAgenda.findByEventoIdAndEstatus(eventoId, 1)) {
                    a.setEstadoDisponibilidad(Agenda.EstadoDisponibilidad.CANCELADO);
                    repoAgenda.save(a);
                }
                int n = serviceNotificacion.notificarInscritos(eventoId,
                        "Evento cancelado - " + titulo,
                        "El evento '" + titulo + "' fue CANCELADO por condiciones meteorológicas desfavorables.");
                return "Se canceló el evento '" + titulo + "' y se notificó a " + n + " participante(s).";
            }
            case REPROGRAMAR -> {
                evento.setEstado("REPROGRAMADO");
                repoEvento.save(evento);
                int n = serviceNotificacion.notificarInscritos(eventoId,
                        "Evento reprogramado - " + titulo,
                        "El evento '" + titulo + "' se REPROGRAMARÁ por condiciones meteorológicas. "
                                + "Consulta la nueva fecha en la cartelera de eventos.");
                return "El evento '" + titulo + "' quedó REPROGRAMADO y se notificó a " + n
                        + " participante(s). Ahora edita su horario en la Agenda.";
            }
            case CAMBIAR_UBICACION -> {
                evento.setEstado("CAMBIO_UBICACION");
                repoEvento.save(evento);
                int n = serviceNotificacion.notificarInscritos(eventoId,
                        "Cambio de ubicación - " + titulo,
                        "El evento '" + titulo + "' cambiará de ubicación por condiciones meteorológicas. "
                                + "Consulta el nuevo lugar en la cartelera de eventos.");
                return "El evento '" + titulo + "' quedó en CAMBIO_UBICACION y se notificó a " + n
                        + " participante(s). Ahora elige un espacio techado en la Agenda.";
            }
        }
        throw new IllegalArgumentException("Decisión no válida.");
    }

    // ---- Consumo de la API externa ----
    private Map<?, ?> llamarApi(LocalDate fecha) {
        String url = urlApi + "?latitude=" + latitud + "&longitude=" + longitud
                + "&hourly=temperature_2m,precipitation_probability,weather_code,wind_speed_10m"
                + "&timezone=America%2FMexico_City"
                + "&start_date=" + fecha + "&end_date=" + fecha;
        try {
            Map<?, ?> r = restClient.get().uri(java.net.URI.create(url)).retrieve().body(Map.class);
            if (r == null || !(r.get("hourly") instanceof Map)) {
                throw new IllegalArgumentException("La API del clima respondió sin datos de pronóstico.");
            }
            return r;
        } catch (RestClientException ex) {
            throw new IllegalArgumentException("No se pudo consultar el servicio del clima. Revisa la conexión a Internet e inténtalo de nuevo.");
        }
    }

    // Toma solo las horas del evento y resume: temperatura promedio, lluvia y viento máximos, peor condición
    private Clima analizar(Map<?, ?> respuesta, LocalTime horaInicio, LocalTime horaFin) {
        Map<?, ?> hourly = (Map<?, ?>) respuesta.get("hourly");
        List<?> horas = (List<?>) hourly.get("time");
        List<?> temps = (List<?>) hourly.get("temperature_2m");
        List<?> lluvia = (List<?>) hourly.get("precipitation_probability");
        List<?> codigos = (List<?>) hourly.get("weather_code");
        List<?> viento = (List<?>) hourly.get("wind_speed_10m");

        LocalTime desde = horaInicio.truncatedTo(ChronoUnit.HOURS);
        double sumaTemp = 0;
        int nTemp = 0;
        int maxLluvia = 0;
        double maxViento = 0;
        int peorCodigo = -1;

        for (int i = 0; i < horas.size(); i++) {
            LocalTime h = LocalDateTime.parse(String.valueOf(horas.get(i))).toLocalTime();
            if (h.isBefore(desde) || !h.isBefore(horaFin)) {
                continue;
            }
            Double t = numero(temps, i);
            if (t != null) { sumaTemp += t; nTemp++; }
            Double p = numero(lluvia, i);
            if (p != null) { maxLluvia = Math.max(maxLluvia, p.intValue()); }
            Double v = numero(viento, i);
            if (v != null) { maxViento = Math.max(maxViento, v); }
            Double c = numero(codigos, i);
            if (c != null) { peorCodigo = Math.max(peorCodigo, c.intValue()); }
        }
        if (nTemp == 0) {
            throw new IllegalArgumentException("La API no devolvió datos para el horario del evento.");
        }

        Clima clima = new Clima();
        clima.setTemperatura(Math.round(sumaTemp / nTemp * 10) / 10.0);
        clima.setProbabilidadLluvia(maxLluvia);
        clima.setVelocidadViento(Math.round(maxViento * 10) / 10.0);
        clima.setCondicionClimatica(describirCodigo(peorCodigo));

        List<String> motivos = new ArrayList<>();
        if (maxLluvia >= umbralLluvia) {
            motivos.add("probabilidad de lluvia de " + maxLluvia + "% (umbral " + umbralLluvia + "%)");
        }
        if (maxViento >= umbralViento) {
            motivos.add("viento de " + clima.getVelocidadViento() + " km/h (umbral " + umbralViento + " km/h)");
        }
        if (peorCodigo >= 95) {
            motivos.add("pronóstico de tormenta eléctrica");
        }
        clima.setAlertaRiesgo(!motivos.isEmpty());
        clima.setMotivoRiesgo(motivos.isEmpty() ? null : String.join("; ", motivos));
        return clima;
    }

    private static Double numero(List<?> lista, int i) {
        if (lista == null || i >= lista.size() || lista.get(i) == null) {
            return null;
        }
        return ((Number) lista.get(i)).doubleValue();
    }

    // Códigos WMO que usa Open-Meteo
    private static String describirCodigo(int c) {
        if (c < 0) return "Sin dato";
        if (c == 0) return "Despejado";
        if (c <= 2) return "Parcialmente nublado";
        if (c == 3) return "Nublado";
        if (c <= 48) return "Niebla";
        if (c <= 57) return "Llovizna";
        if (c <= 67) return "Lluvia";
        if (c <= 77) return "Nieve";
        if (c <= 82) return "Chubascos";
        if (c <= 86) return "Chubascos de nieve";
        return "Tormenta eléctrica";
    }
}
