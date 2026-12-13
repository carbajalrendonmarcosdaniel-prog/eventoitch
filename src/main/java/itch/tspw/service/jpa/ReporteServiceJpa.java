package itch.tspw.service.jpa;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;

import itch.tspw.model.Agenda;
import itch.tspw.model.Asistencia;
import itch.tspw.model.Categoria;
import itch.tspw.model.Espacio;
import itch.tspw.model.Evento;
import itch.tspw.model.Inscripcion;
import itch.tspw.model.Inscripcion.EstadoInscripcion;
import itch.tspw.model.Reporte;
import itch.tspw.model.Reporte.TipoReporte;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.AsistenciaRepository;
import itch.tspw.repository.CategoriaRepository;
import itch.tspw.repository.ConstanciaRepository;
import itch.tspw.repository.EspacioRepository;
import itch.tspw.repository.EventoRepository;
import itch.tspw.repository.InscripcionRepository;
import itch.tspw.repository.ReporteRepository;
import itch.tspw.util.Grafica;

/**
 * Módulo 13 - Reportes. Todo se obtiene con consultas JPA (métodos derivados de los repositorios),
 * sin SELECT directos. Filtros: rango de fechas o un día específico, categoría y/o evento.
 * El filtro de fechas toma los eventos con algún horario de Agenda dentro del rango y
 * cuenta solo las asistencias registradas en ese rango.
 */
@Service
public class ReporteServiceJpa implements IReporteServiceJpa {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String SEP = "\t";
    private static final String TOTAL = "TOTAL";

    @Autowired private ReporteRepository repoReporte;
    @Autowired private EventoRepository repoEvento;
    @Autowired private AgendaRepository repoAgenda;
    @Autowired private InscripcionRepository repoInscripcion;
    @Autowired private AsistenciaRepository repoAsistencia;
    @Autowired private ConstanciaRepository repoConstancia;
    @Autowired private CategoriaRepository repoCategoria;
    @Autowired private EspacioRepository repoEspacio;
    @Autowired private IAgendaServiceJpa serviceAgenda;

    // Métricas de un evento, calculadas una sola vez
    private record Metricas(Evento evento, long inscritos, long espera, long asistentes,
                            long registrosAsistencia, long constancias) {
        String pctOcupacion() {
            Integer cupo = evento.getCupoMaximo();
            return (cupo == null || cupo == 0) ? "-" : porcentaje(inscritos, cupo);
        }
        String pctAsistencia() {
            return inscritos == 0 ? "-" : porcentaje(asistentes, inscritos);
        }
    }

    @Override
    public Reporte generar(TipoReporte tipo, LocalDate desde, LocalDate hasta, Integer categoriaId, Integer eventoId) {
        if (tipo == null) {
            throw new IllegalArgumentException("Selecciona el tipo de reporte.");
        }
        if (desde != null && hasta != null && hasta.isBefore(desde)) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la inicial.");
        }

        List<Agenda> agendas = agendasEnRango(desde, hasta);
        List<Evento> eventos = eventosFiltrados(agendas, desde, hasta, categoriaId, eventoId);
        List<Metricas> metricas = eventos.stream().map(e -> medir(e, desde, hasta)).toList();

        List<String[]> filas = switch (tipo) {
            case RESUMEN_GENERAL -> resumenGeneral(metricas);
            case ASISTENCIA_POR_EVENTO -> asistenciaPorEvento(metricas);
            case ASISTENCIA_POR_PARTICIPANTE -> asistenciaPorParticipante(eventos, agendas, desde, hasta);
            case PARTICIPACION_POR_CATEGORIA -> participacionPorCategoria(metricas);
            case OCUPACION_POR_ESPACIO -> ocupacionPorEspacio(eventos, agendas, desde, hasta);
        };

        Reporte r = new Reporte();
        r.setTipoReporte(tipo);
        r.setParametrosFiltro(describirFiltro(desde, hasta, categoriaId, eventoId));
        r.setFechaGeneracion(LocalDateTime.now());
        r.setDatosResumen(filas.stream()
                .map(f -> Arrays.stream(f).map(ReporteServiceJpa::limpiar).collect(Collectors.joining(SEP)))
                .collect(Collectors.joining("\n")));
        r.setEstatus(1);
        return repoReporte.save(r);
    }

    // ---- Datos base ----
    private List<Agenda> agendasEnRango(LocalDate desde, LocalDate hasta) {
        return repoAgenda.findByEstatus(1).stream()
                .filter(a -> a.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.CANCELADO)
                .filter(a -> desde == null || !a.getFechaFin().isBefore(desde))
                .filter(a -> hasta == null || !a.getFechaInicio().isAfter(hasta))
                .toList();
    }

    private List<Evento> eventosFiltrados(List<Agenda> agendas, LocalDate desde, LocalDate hasta,
                                          Integer categoriaId, Integer eventoId) {
        boolean hayRango = desde != null || hasta != null;
        List<Integer> conAgenda = agendas.stream().map(a -> a.getEvento().getId()).distinct().toList();
        return repoEvento.findByEstatus(1).stream()
                .filter(e -> eventoId == null || eventoId.equals(e.getId()))
                .filter(e -> !hayRango || conAgenda.contains(e.getId()))
                .filter(e -> categoriaId == null
                        || (e.getCategoria() != null && categoriaId.equals(e.getCategoria().getId())))
                .toList();
    }

    private static boolean enRango(LocalDate f, LocalDate desde, LocalDate hasta) {
        return f != null && (desde == null || !f.isBefore(desde)) && (hasta == null || !f.isAfter(hasta));
    }

    // Asistencias efectivas (asistió = sí) del evento dentro del rango pedido
    private List<Asistencia> asistenciasEnRango(Integer eventoId, LocalDate desde, LocalDate hasta) {
        return repoAsistencia.findByEventoIdAndEstatusOrderByFechaAsistenciaAscFechaHoraEntradaAsc(eventoId, 1).stream()
                .filter(a -> Boolean.TRUE.equals(a.getAsistio()))
                .filter(a -> enRango(a.getFechaAsistencia(), desde, hasta))
                .toList();
    }

    private Metricas medir(Evento e, LocalDate desde, LocalDate hasta) {
        List<Asistencia> asis = asistenciasEnRango(e.getId(), desde, hasta);
        long asistentes = asis.stream().map(a -> a.getInscripcion().getId()).distinct().count();
        return new Metricas(e,
                repoInscripcion.countByEventoIdAndEstadoAndEstatus(e.getId(), EstadoInscripcion.INSCRITO, 1),
                repoInscripcion.countByEventoIdAndEstadoAndEstatus(e.getId(), EstadoInscripcion.EN_LISTA_ESPERA, 1),
                asistentes,
                asis.size(),
                repoConstancia.findByEventoIdAndEstatusOrderByEstudianteAsc(e.getId(), 1).size());
    }

    // Días del evento (hábiles o habilitados) que caen dentro del rango
    private long diasEnRango(List<Agenda> agendas, Integer eventoId, LocalDate desde, LocalDate hasta) {
        long dias = 0;
        for (Agenda a : agendas) {
            if (!a.getEvento().getId().equals(eventoId)) {
                continue;
            }
            LocalDate ini = (desde != null && a.getFechaInicio().isBefore(desde)) ? desde : a.getFechaInicio();
            LocalDate fin = (hasta != null && a.getFechaFin().isAfter(hasta)) ? hasta : a.getFechaFin();
            dias += serviceAgenda.contarDiasActivos(ini, fin);
        }
        return dias;
    }

    // ---- Tipos de reporte ----
    private List<String[]> resumenGeneral(List<Metricas> m) {
        long inscritos = m.stream().mapToLong(Metricas::inscritos).sum();
        long asistentes = m.stream().mapToLong(Metricas::asistentes).sum();
        Map<String, Long> porEstado = m.stream()
                .collect(Collectors.groupingBy(x -> Objects.toString(x.evento().getEstado(), "SIN ESTADO"),
                        LinkedHashMap::new, Collectors.counting()));

        List<String[]> f = new ArrayList<>();
        f.add(new String[] { "Métrica", "Valor" });
        f.add(new String[] { "Eventos", String.valueOf(m.size()) });
        porEstado.forEach((estado, n) -> f.add(new String[] { "  Eventos " + estado, String.valueOf(n) }));
        f.add(new String[] { "Eventos al aire libre", String.valueOf(m.stream()
                .filter(x -> Boolean.TRUE.equals(x.evento().getEsAlAireLibre())).count()) });
        f.add(new String[] { "Cupo total ofertado", String.valueOf(m.stream()
                .mapToLong(x -> x.evento().getCupoMaximo() == null ? 0 : x.evento().getCupoMaximo()).sum()) });
        f.add(new String[] { "Participantes inscritos", String.valueOf(inscritos) });
        f.add(new String[] { "En lista de espera", String.valueOf(m.stream().mapToLong(Metricas::espera).sum()) });
        f.add(new String[] { "Participantes que asistieron", String.valueOf(asistentes) });
        f.add(new String[] { "Registros de asistencia (por día)", String.valueOf(m.stream().mapToLong(Metricas::registrosAsistencia).sum()) });
        f.add(new String[] { "Porcentaje de asistencia", inscritos == 0 ? "-" : porcentaje(asistentes, inscritos) });
        f.add(new String[] { "Constancias emitidas", String.valueOf(m.stream().mapToLong(Metricas::constancias).sum()) });
        return f;
    }

    private List<String[]> asistenciaPorEvento(List<Metricas> m) {
        List<String[]> f = new ArrayList<>();
        f.add(new String[] { "Evento", "Categoría", "Estado", "Cupo", "Inscritos", "En espera",
                "Ocupación", "Asistieron", "% asistencia", "Constancias" });
        for (Metricas x : m) {
            Evento e = x.evento();
            f.add(new String[] { e.getTitulo(), e.getCategoria() != null ? e.getCategoria().getNombre() : "-",
                    Objects.toString(e.getEstado(), "-"), Objects.toString(e.getCupoMaximo(), "-"),
                    String.valueOf(x.inscritos()), String.valueOf(x.espera()), x.pctOcupacion(),
                    String.valueOf(x.asistentes()), x.pctAsistencia(), String.valueOf(x.constancias()) });
        }
        if (!m.isEmpty()) {
            long ins = m.stream().mapToLong(Metricas::inscritos).sum();
            long asi = m.stream().mapToLong(Metricas::asistentes).sum();
            long cupo = m.stream().mapToLong(x -> x.evento().getCupoMaximo() == null ? 0 : x.evento().getCupoMaximo()).sum();
            f.add(new String[] { TOTAL, "", "", String.valueOf(cupo), String.valueOf(ins),
                    String.valueOf(m.stream().mapToLong(Metricas::espera).sum()),
                    cupo == 0 ? "-" : porcentaje(ins, cupo), String.valueOf(asi),
                    ins == 0 ? "-" : porcentaje(asi, ins),
                    String.valueOf(m.stream().mapToLong(Metricas::constancias).sum()) });
        }
        return f;
    }

    // Estudiantes-eventos: cuántos días asistió cada participante a cada evento
    private List<String[]> asistenciaPorParticipante(List<Evento> eventos, List<Agenda> agendas,
                                                     LocalDate desde, LocalDate hasta) {
        List<String[]> f = new ArrayList<>();
        f.add(new String[] { "Participante", "No. control / RFC", "Tipo", "Evento", "Días asistidos",
                "Días del evento", "% asistencia" });
        long participantes = 0, conAsistencia = 0, totalDias = 0;
        for (Evento e : eventos) {
            long dias = diasEnRango(agendas, e.getId(), desde, hasta);
            Map<Integer, Long> porInscripcion = asistenciasEnRango(e.getId(), desde, hasta).stream()
                    .collect(Collectors.groupingBy(a -> a.getInscripcion().getId(), Collectors.counting()));
            List<Inscripcion> inscritos = new ArrayList<>(
                    repoInscripcion.findByEventoIdAndEstadoAndEstatus(e.getId(), EstadoInscripcion.INSCRITO, 1));
            inscritos.sort((a, b) -> a.getEstudiante().compareToIgnoreCase(b.getEstudiante()));
            for (Inscripcion ins : inscritos) {
                long asistidos = porInscripcion.getOrDefault(ins.getId(), 0L);
                participantes++;
                totalDias += asistidos;
                if (asistidos > 0) {
                    conAsistencia++;
                }
                f.add(new String[] { ins.getEstudiante(), Objects.toString(ins.getNumeroControl(), "-"),
                        ins.getTipoParticipante().name(), e.getTitulo(), String.valueOf(asistidos), String.valueOf(dias),
                        dias == 0 ? "-" : porcentaje(asistidos, dias) });
            }
        }
        if (participantes > 0) {
            f.add(new String[] { TOTAL, participantes + " participante(s)", "", conAsistencia + " con asistencia",
                    String.valueOf(totalDias), "", porcentaje(conAsistencia, participantes) });
        }
        return f;
    }

    private List<String[]> participacionPorCategoria(List<Metricas> m) {
        List<String[]> f = new ArrayList<>();
        f.add(new String[] { "Categoría", "Eventos", "Inscritos", "Asistieron", "% asistencia" });
        for (Categoria c : repoCategoria.findByEstatus(1)) {
            List<Metricas> deCat = m.stream()
                    .filter(x -> x.evento().getCategoria() != null && c.getId().equals(x.evento().getCategoria().getId()))
                    .toList();
            if (deCat.isEmpty()) {
                continue;
            }
            long ins = deCat.stream().mapToLong(Metricas::inscritos).sum();
            long asi = deCat.stream().mapToLong(Metricas::asistentes).sum();
            f.add(new String[] { c.getNombre(), String.valueOf(deCat.size()), String.valueOf(ins),
                    String.valueOf(asi), ins == 0 ? "-" : porcentaje(asi, ins) });
        }
        if (f.size() > 1) {
            long ins = m.stream().mapToLong(Metricas::inscritos).sum();
            long asi = m.stream().mapToLong(Metricas::asistentes).sum();
            f.add(new String[] { TOTAL, String.valueOf(m.size()), String.valueOf(ins), String.valueOf(asi),
                    ins == 0 ? "-" : porcentaje(asi, ins) });
        }
        return f;
    }

    private List<String[]> ocupacionPorEspacio(List<Evento> eventos, List<Agenda> agendas, LocalDate desde, LocalDate hasta) {
        List<Integer> idsEventos = eventos.stream().map(Evento::getId).toList();
        List<String[]> f = new ArrayList<>();
        f.add(new String[] { "Espacio", "Tipo", "Capacidad", "Eventos", "Reservas", "Días reservados", "Horas reservadas" });
        for (Espacio s : repoEspacio.findByEstatus(1)) {
            List<Agenda> deEspacio = agendas.stream()
                    .filter(a -> a.getEspacio() != null && s.getId().equals(a.getEspacio().getId()))
                    .filter(a -> idsEventos.contains(a.getEvento().getId()))
                    .toList();
            long dias = 0;
            double horas = 0;
            for (Agenda a : deEspacio) {
                // Solo cuentan los días hábiles (o habilitados) que caen dentro del rango pedido
                LocalDate ini = (desde != null && a.getFechaInicio().isBefore(desde)) ? desde : a.getFechaInicio();
                LocalDate fin = (hasta != null && a.getFechaFin().isAfter(hasta)) ? hasta : a.getFechaFin();
                long d = serviceAgenda.contarDiasActivos(ini, fin);
                dias += d;
                horas += d * Duration.between(a.getHoraInicio(), a.getHoraFin()).toMinutes() / 60.0;
            }
            long nEventos = deEspacio.stream().map(a -> a.getEvento().getId()).distinct().count();
            f.add(new String[] { s.getNombre(), Objects.toString(s.getTipo(), "-"), Objects.toString(s.getCapacidad(), "-"),
                    String.valueOf(nEventos), String.valueOf(deEspacio.size()), String.valueOf(dias),
                    String.format("%.1f", horas) });
        }
        return f;
    }

    // ---- Gráfica ----
    @Override
    public Grafica grafica(Reporte r) {
        List<String[]> filas = filas(r);
        if (filas.size() <= 1) {
            return new Grafica("Sin datos");
        }
        List<String> enc = Arrays.asList(filas.get(0));
        List<String[]> datos = filas.subList(1, filas.size()).stream()
                .filter(f -> !TOTAL.equals(f[0].trim())).toList();
        Grafica g;
        switch (r.getTipoReporte()) {
            case RESUMEN_GENERAL -> {
                g = new Grafica("Participación", "Total");
                List<String> mostrar = List.of("Participantes inscritos", "En lista de espera",
                        "Participantes que asistieron", "Constancias emitidas");
                for (String[] f : datos) {
                    if (mostrar.contains(f[0].trim())) {
                        g.agregar(f[0].trim(), numero(f[1]));
                    }
                }
            }
            case ASISTENCIA_POR_EVENTO -> {
                g = new Grafica("Inscritos vs. asistentes por evento", "Inscritos", "Asistieron");
                int i = enc.indexOf("Inscritos"), a = enc.indexOf("Asistieron");
                datos.forEach(f -> g.agregar(f[0], numero(f[i]), numero(f[a])));
            }
            case ASISTENCIA_POR_PARTICIPANTE -> {
                // Cuántos asistieron según el evento (y cuántos estaban inscritos)
                g = new Grafica("Participantes que asistieron por evento", "Inscritos", "Asistieron");
                int ev = enc.indexOf("Evento"), d = enc.indexOf("Días asistidos");
                Map<String, long[]> porEvento = new LinkedHashMap<>();
                for (String[] f : datos) {
                    long[] c = porEvento.computeIfAbsent(f[ev], k -> new long[2]);
                    c[0]++;
                    if (numero(f[d]) > 0) {
                        c[1]++;
                    }
                }
                porEvento.forEach((k, c) -> g.agregar(k, c[0], c[1]));
            }
            case PARTICIPACION_POR_CATEGORIA -> {
                g = new Grafica("Participación por categoría", "Inscritos", "Asistieron");
                int i = enc.indexOf("Inscritos"), a = enc.indexOf("Asistieron");
                datos.forEach(f -> g.agregar(f[0], numero(f[i]), numero(f[a])));
            }
            default -> {
                g = new Grafica("Horas reservadas por espacio", "Horas").unidad(" h");
                int h = enc.indexOf("Horas reservadas");
                datos.forEach(f -> g.agregar(f[0], numero(f[h])));
            }
        }
        return g;
    }

    private static double numero(String v) {
        try {
            return Double.parseDouble(v.replace("%", "").replace(",", ".").trim());
        } catch (NumberFormatException | NullPointerException e) {
            return 0;
        }
    }

    // ---- Historial, lectura y exportación ----
    @Override
    public List<Reporte> historial() {
        return repoReporte.findByEstatusOrderByFechaGeneracionDesc(1);
    }

    @Override
    public Reporte buscarPorId(Integer id) {
        return repoReporte.findById(id).filter(r -> r.getEstatus() == 1).orElse(null);
    }

    @Override
    public List<String[]> filas(Reporte reporte) {
        List<String[]> filas = new ArrayList<>();
        if (reporte.getDatosResumen() == null || reporte.getDatosResumen().isBlank()) {
            return filas;
        }
        for (String linea : reporte.getDatosResumen().split("\n")) {
            filas.add(linea.split(SEP, -1));
        }
        return filas;
    }

    @Override
    public String comoCsv(Reporte reporte) {
        StringBuilder sb = new StringBuilder();
        sb.append("Reporte: ").append(reporte.getTipoReporte().getEtiqueta()).append("\n");
        sb.append("Filtro: ").append(Objects.toString(reporte.getParametrosFiltro(), "")).append("\n");
        sb.append("Generado: ").append(reporte.getFechaGeneracion().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))).append("\n\n");
        for (String[] fila : filas(reporte)) {
            sb.append(Arrays.stream(fila)
                    .map(v -> "\"" + v.trim().replace("\"", "\"\"") + "\"")
                    .collect(Collectors.joining(","))).append("\n");
        }
        return sb.toString();
    }

    @Override
    public void eliminarLogico(Integer id) {
        repoReporte.findById(id).ifPresent(r -> {
            r.setEstatus(0);
            repoReporte.save(r);
        });
    }

    // ---- PDF ----
    private static final Color AZUL = new Color(0x00, 0x78, 0x97);
    private static final Color AZUL_CLARO = new Color(0x7f, 0xc4, 0xd6);
    private static final Color GRIS = new Color(0x47, 0x4e, 0x43);
    private static final Color FONDO = new Color(0xf2, 0xf6, 0xf7);

    @Override
    public byte[] generarPdf(Reporte r) {
        List<String[]> filas = filas(r);
        int columnas = filas.isEmpty() ? 1 : filas.get(0).length;
        boolean horizontal = columnas > 5;

        Font fInst = new Font(Font.HELVETICA, 14, Font.BOLD, AZUL);
        Font fSub = new Font(Font.HELVETICA, 10, Font.NORMAL, GRIS);
        Font fTitulo = new Font(Font.HELVETICA, 16, Font.BOLD, Color.BLACK);
        Font fSeccion = new Font(Font.HELVETICA, 11, Font.BOLD, AZUL);
        Font fEnc = new Font(Font.HELVETICA, 8.5f, Font.BOLD, Color.WHITE);
        Font fCelda = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, Color.BLACK);
        Font fCeldaB = new Font(Font.HELVETICA, 8.5f, Font.BOLD, Color.BLACK);
        Font fPie = new Font(Font.HELVETICA, 7.5f, Font.NORMAL, GRIS);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(horizontal ? PageSize.LETTER.rotate() : PageSize.LETTER, 36, 36, 36, 50);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter w, Document d) {
                    ColumnText.showTextAligned(w.getDirectContent(), Element.ALIGN_CENTER,
                            new Phrase("Página " + w.getPageNumber() + "  ·  Reporte #" + r.getId()
                                    + "  ·  EventoITCH - Instituto Tecnológico de Chilpancingo", fPie),
                            (d.left() + d.right()) / 2, d.bottom() - 25, 0);
                }
            });
            doc.addTitle("Reporte " + r.getTipoReporte().getEtiqueta());
            doc.addCreator("EventoITCH");
            doc.open();

            // Encabezado con logos (si existen en static/assets/img/logos)
            PdfPTable enc = new PdfPTable(new float[] { 1.2f, 5f, 1.2f });
            enc.setWidthPercentage(100);
            enc.addCell(celdaLogo("logo-tecnm.png"));
            PdfPCell centro = new PdfPCell();
            centro.setBorder(Rectangle.NO_BORDER);
            centro.setHorizontalAlignment(Element.ALIGN_CENTER);
            centro.addElement(centrado("Tecnológico Nacional de México", fSub, 0));
            centro.addElement(centrado("Instituto Tecnológico de Chilpancingo", fInst, 2));
            centro.addElement(centrado("Plataforma de gestión de eventos EventoITCH", fSub, 0));
            enc.addCell(centro);
            enc.addCell(celdaLogo("logo-itch.png"));
            doc.add(enc);

            PdfPTable linea = new PdfPTable(1);
            linea.setWidthPercentage(100);
            PdfPCell l = new PdfPCell();
            l.setBorder(Rectangle.BOTTOM);
            l.setBorderColor(AZUL);
            l.setBorderWidth(2f);
            l.setFixedHeight(6);
            linea.addCell(l);
            doc.add(linea);

            Paragraph titulo = centrado("Reporte: " + r.getTipoReporte().getEtiqueta(), fTitulo, 10);
            doc.add(titulo);
            doc.add(centrado(Objects.toString(r.getParametrosFiltro(), ""), fSub, 2));
            doc.add(centrado("Generado el " + r.getFechaGeneracion().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'a las' HH:mm")),
                    fSub, 10));

            // Gráfica
            Grafica g = grafica(r);
            if (!g.isVacia()) {
                doc.add(new Paragraph("Gráfica: " + g.getTitulo(), fSeccion));
                PdfPTable tg = new PdfPTable(new float[] { 3f, 6f, 1.2f });
                tg.setWidthPercentage(horizontal ? 80 : 100);
                tg.setHorizontalAlignment(Element.ALIGN_LEFT);
                tg.setSpacingBefore(4);
                tg.setSpacingAfter(4);
                Color[] colores = { AZUL, AZUL_CLARO };
                for (Grafica.Barra b : g.getBarras()) {
                    for (int s = 0; s < g.getSeries().size(); s++) {
                        PdfPCell et = new PdfPCell(new Phrase(s == 0 ? b.getEtiqueta() : "", fCelda));
                        et.setBorder(Rectangle.NO_BORDER);
                        et.setPaddingBottom(s == g.getSeries().size() - 1 ? 5 : 1);
                        tg.addCell(et);
                        tg.addCell(celdaBarra(b.ancho(s), colores[s % 2]));
                        PdfPCell v = new PdfPCell(new Phrase(b.texto(s) + g.getUnidad(), fCelda));
                        v.setBorder(Rectangle.NO_BORDER);
                        tg.addCell(v);
                    }
                }
                doc.add(tg);
                if (g.getSeries().size() > 1) {
                    Paragraph ley = new Paragraph();
                    ley.add(new Chunk("     ", fCelda).setBackground(AZUL));
                    ley.add(new Phrase(" " + g.getSeries().get(0) + "        ", fCelda));
                    ley.add(new Chunk("     ", fCelda).setBackground(AZUL_CLARO));
                    ley.add(new Phrase(" " + g.getSeries().get(1), fCelda));
                    ley.setSpacingAfter(10);
                    doc.add(ley);
                }
            }

            // Tabla de resultados
            doc.add(new Paragraph("Resultados", fSeccion));
            PdfPTable t = new PdfPTable(columnas);
            t.setWidthPercentage(100);
            t.setSpacingBefore(4);
            t.setHeaderRows(1);
            if (filas.size() <= 1) {
                PdfPCell c = new PdfPCell(new Phrase("Sin datos para los filtros seleccionados.", fCelda));
                c.setColspan(columnas);
                t.addCell(c);
            }
            for (int i = 0; i < filas.size(); i++) {
                String[] f = filas.get(i);
                boolean esTotal = i > 0 && TOTAL.equals(f[0].trim());
                for (int c = 0; c < columnas; c++) {
                    String v = c < f.length ? f[c].trim() : "";
                    PdfPCell celda = new PdfPCell(new Phrase(v, i == 0 ? fEnc : (esTotal || c == 0 ? fCeldaB : fCelda)));
                    celda.setPadding(4);
                    celda.setBorderColor(new Color(0xd5, 0xdd, 0xe0));
                    if (i == 0) {
                        celda.setBackgroundColor(AZUL);
                    } else if (esTotal) {
                        celda.setBackgroundColor(new Color(0xdd, 0xee, 0xf2));
                    } else if (i % 2 == 0) {
                        celda.setBackgroundColor(FONDO);
                    }
                    t.addCell(celda);
                }
            }
            doc.add(t);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el PDF del reporte: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
        return out.toByteArray();
    }

    private static PdfPCell celdaLogo(String archivo) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        ClassPathResource res = new ClassPathResource("static/assets/img/logos/" + archivo);
        if (res.exists()) {
            try (InputStream in = res.getInputStream()) {
                Image img = Image.getInstance(in.readAllBytes());
                img.scaleToFit(70, 60);
                img.setAlignment(Element.ALIGN_CENTER);
                c.addElement(img);
            } catch (Exception e) {
                // Sin logo: el encabezado se muestra solo con texto
            }
        }
        return c;
    }

    private static PdfPCell celdaBarra(double ancho, Color color) {
        PdfPCell cont;
        double w = Math.min(100, Math.max(0, ancho));
        if (w < 0.5) {
            cont = new PdfPCell(new Phrase(""));
        } else if (w > 99.5) {
            cont = new PdfPCell(new Phrase(""));
            cont.setBackgroundColor(color);
        } else {
            PdfPTable barra = new PdfPTable(new float[] { (float) w, (float) (100 - w) });
            barra.setWidthPercentage(100);
            PdfPCell lleno = new PdfPCell(new Phrase(""));
            lleno.setBackgroundColor(color);
            lleno.setBorder(Rectangle.NO_BORDER);
            lleno.setFixedHeight(10);
            PdfPCell vacio = new PdfPCell(new Phrase(""));
            vacio.setBorder(Rectangle.NO_BORDER);
            barra.addCell(lleno);
            barra.addCell(vacio);
            cont = new PdfPCell(barra);
        }
        cont.setBorder(Rectangle.NO_BORDER);
        cont.setFixedHeight(12);
        cont.setPadding(1);
        return cont;
    }

    private static Paragraph centrado(String texto, Font font, float despues) {
        Paragraph p = new Paragraph(texto, font);
        p.setAlignment(Element.ALIGN_CENTER);
        p.setSpacingAfter(despues);
        return p;
    }

    // ---- Utilidades ----
    private String describirFiltro(LocalDate desde, LocalDate hasta, Integer categoriaId, Integer eventoId) {
        List<String> p = new ArrayList<>();
        if (desde != null && desde.equals(hasta)) {
            p.add("Día: " + desde.format(FMT));
        } else {
            p.add("Desde: " + (desde != null ? desde.format(FMT) : "sin límite"));
            p.add("Hasta: " + (hasta != null ? hasta.format(FMT) : "sin límite"));
        }
        p.add("Categoría: " + (categoriaId == null ? "todas"
                : repoCategoria.findById(categoriaId).map(Categoria::getNombre).orElse("#" + categoriaId)));
        p.add("Evento: " + (eventoId == null ? "todos"
                : repoEvento.findById(eventoId).map(Evento::getTitulo).orElse("#" + eventoId)));
        String texto = String.join(" · ", p);
        return texto.length() > 255 ? texto.substring(0, 252) + "..." : texto;
    }

    private static String porcentaje(long parte, long total) {
        return String.format("%.1f%%", parte * 100.0 / total);
    }

    private static String limpiar(String v) {
        return v == null ? "" : v.replace("\t", " ").replace("\n", " ").replace("\r", " ");
    }
}
