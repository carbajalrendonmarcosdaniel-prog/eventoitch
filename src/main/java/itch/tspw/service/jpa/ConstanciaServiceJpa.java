package itch.tspw.service.jpa;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;

import org.springframework.core.io.ClassPathResource;

import com.lowagie.text.Document;
import com.lowagie.text.Image;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfWriter;

import itch.tspw.model.Agenda;
import itch.tspw.model.Constancia;
import itch.tspw.model.Evento;
import itch.tspw.model.Inscripcion;
import itch.tspw.model.Inscripcion.EstadoInscripcion;
import itch.tspw.model.Inscripcion.TipoParticipante;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.AsistenciaRepository;
import itch.tspw.repository.ConstanciaRepository;
import itch.tspw.repository.EventoRepository;
import itch.tspw.repository.InscripcionRepository;

/**
 * Módulo 10 - Constancias. Solo se emiten cuando el evento ya terminó y el participante
 * tiene al menos un día con asistencia. El PDF se genera con OpenPDF.
 */
@Service
public class ConstanciaServiceJpa implements IConstanciaServiceJpa {

    private static final Locale ES = Locale.of("es", "MX");
    private static final DateTimeFormatter FMT_LARGO = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES);

    @Autowired
    private ConstanciaRepository repoConstancia;

    @Autowired
    private EventoRepository repoEvento;

    @Autowired
    private AgendaRepository repoAgenda;

    @Autowired
    private InscripcionRepository repoInscripcion;

    @Autowired
    private AsistenciaRepository repoAsistencia;

    @Autowired
    private IAgendaServiceJpa serviceAgenda;

    @Override
    public List<Constancia> listar(Integer eventoId) {
        return eventoId == null
                ? repoConstancia.findByEstatusOrderByFechaEmisionDesc(1)
                : repoConstancia.findByEventoIdAndEstatusOrderByEstudianteAsc(eventoId, 1);
    }

    @Override
    public List<Evento> listarEventosTerminados() {
        return repoEvento.findByEstatus(1).stream()
                .filter(e -> !"CANCELADO".equalsIgnoreCase(e.getEstado()))
                .filter(this::yaTermino)
                .toList();
    }

    // Terminado: marcado como FINALIZADO o su último horario en la Agenda ya pasó
    private boolean yaTermino(Evento e) {
        if ("FINALIZADO".equalsIgnoreCase(e.getEstado())) {
            return true;
        }
        List<Agenda> agendas = repoAgenda.findByEventoIdAndEstatus(e.getId(), 1).stream()
                .filter(a -> a.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.CANCELADO)
                .toList();
        if (agendas.isEmpty()) {
            return false;
        }
        LocalDateTime fin = agendas.stream()
                .map(a -> LocalDateTime.of(a.getFechaFin(), a.getHoraFin()))
                .max(Comparator.naturalOrder()).get();
        return fin.isBefore(LocalDateTime.now());
    }

    private long diasDelEvento(Integer eventoId) {
        return repoAgenda.findByEventoIdAndEstatus(eventoId, 1).stream()
                .filter(a -> a.getEstadoDisponibilidad() != Agenda.EstadoDisponibilidad.CANCELADO)
                .mapToLong(a -> serviceAgenda.contarDiasActivos(a.getFechaInicio(), a.getFechaFin())).sum();
    }

    @Override
    @Transactional
    public String generarParaEvento(Integer eventoId) {
        Evento evento = repoEvento.findById(eventoId)
                .filter(e -> e.getEstatus() == 1)
                .orElseThrow(() -> new IllegalArgumentException("El evento no existe."));
        if ("CANCELADO".equalsIgnoreCase(evento.getEstado())) {
            throw new IllegalArgumentException("El evento '" + evento.getTitulo() + "' fue cancelado; no se emiten constancias.");
        }
        if (!yaTermino(evento)) {
            throw new IllegalArgumentException("El evento '" + evento.getTitulo()
                    + "' todavía no termina; las constancias se emiten al finalizar.");
        }

        long totalDias = Math.max(1, diasDelEvento(eventoId));
        int nuevas = 0, existentes = 0, sinAsistencia = 0;

        for (Inscripcion ins : repoInscripcion.findByEventoIdAndEstadoAndEstatus(eventoId, EstadoInscripcion.INSCRITO, 1)) {
            long asistidos = repoAsistencia.countByInscripcionIdAndAsistioTrueAndEstatus(ins.getId(), 1);
            // Se emite a quien tenga al menos un día con asistencia registrada
            if (asistidos == 0) {
                sinAsistencia++;
                continue;
            }
            Constancia c = repoConstancia.findByInscripcionId(ins.getId()).orElse(null);
            if (c != null && c.getEstatus() == 1) {
                existentes++;
                continue;
            }
            if (c == null) {
                c = new Constancia();
                c.setInscripcion(ins);
                c.setFolioUnico(String.format("ITCH-%d-E%03d-I%05d", LocalDate.now().getYear(), eventoId, ins.getId()));
            }
            // Nueva o reactivada (regla de estatus 0 -> 1)
            c.setEvento(evento);
            c.setEstudiante(ins.getEstudiante());
            c.setFechaEmision(LocalDateTime.now());
            c.setPlantillaUsada(ins.getTipoParticipante() == TipoParticipante.ESTUDIANTE
                    ? "CONSTANCIA_ASISTENCIA" : "CONSTANCIA_PARTICIPACION");
            c.setDiasAsistidos((int) asistidos);
            c.setDiasEvento((int) totalDias);
            c.setUrlDocumentoPDF("/constancia/pdf/" + c.getFolioUnico());
            c.setEstatus(1);
            repoConstancia.save(c);
            nuevas++;
        }

        return "Constancias de '" + evento.getTitulo() + "': " + nuevas + " emitida(s), "
                + existentes + " ya existían y " + sinAsistencia + " inscrito(s) sin asistencia registrada.";
    }

    @Override
    public List<Constancia> listarDe(String numeroControl) {
        return numeroControl == null ? List.of()
                : repoConstancia.findByInscripcion_NumeroControlIgnoreCaseAndEstatusOrderByFechaEmisionDesc(numeroControl, 1);
    }

    @Override
    public Constancia buscarPorFolio(String folio) {
        return repoConstancia.findByFolioUnicoAndEstatus(folio, 1).orElse(null);
    }

    @Override
    public void eliminarLogico(Integer id) {
        repoConstancia.findById(id).ifPresent(c -> {
            c.setEstatus(0);
            repoConstancia.save(c);
        });
    }

    // ---- PDF ----
    @Override
    public byte[] generarPdf(Constancia c) {
        Evento ev = c.getEvento();
        boolean esAsistencia = "CONSTANCIA_ASISTENCIA".equals(c.getPlantillaUsada());

        List<Agenda> agendas = repoAgenda.findByEventoIdAndEstatus(ev.getId(), 1);
        String periodo = agendas.stream().map(Agenda::getFechaInicio).min(Comparator.naturalOrder())
                .map(ini -> {
                    LocalDate fin = agendas.stream().map(Agenda::getFechaFin).max(Comparator.naturalOrder()).get();
                    return ini.equals(fin) ? "el " + ini.format(FMT_LARGO)
                            : "del " + ini.format(FMT_LARGO) + " al " + fin.format(FMT_LARGO);
                }).orElse("");

        Color azul = new Color(0x00, 0x78, 0x97);
        Color gris = new Color(0x47, 0x4e, 0x43);
        Font fInst = new Font(Font.HELVETICA, 16, Font.BOLD, azul);
        Font fTitulo = new Font(Font.HELVETICA, 30, Font.BOLD, azul);
        Font fTexto = new Font(Font.HELVETICA, 13, Font.NORMAL, gris);
        Font fNombre = new Font(Font.TIMES_ROMAN, 28, Font.BOLDITALIC, Color.BLACK);
        Font fEvento = new Font(Font.HELVETICA, 17, Font.BOLD, gris);
        Font fPie = new Font(Font.HELVETICA, 9, Font.NORMAL, gris);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.LETTER.rotate(), 60, 60, 50, 50);
        try {
            PdfWriter writer = PdfWriter.getInstance(doc, out);
            doc.addTitle("Constancia " + c.getFolioUnico());
            doc.addCreator("EventoITCH");
            doc.open();

            // Marco decorativo
            PdfContentByte cb = writer.getDirectContentUnder();
            Rectangle pag = doc.getPageSize();
            cb.setColorStroke(azul);
            cb.setLineWidth(4f);
            cb.rectangle(25, 25, pag.getWidth() - 50, pag.getHeight() - 50);
            cb.stroke();
            cb.setLineWidth(1f);
            cb.rectangle(33, 33, pag.getWidth() - 66, pag.getHeight() - 66);
            cb.stroke();

            // Encabezado: logo del TecNM a la izquierda y del ITCH a la derecha
            PdfPTable encabezado = new PdfPTable(new float[] { 1.6f, 4f, 1.6f });
            encabezado.setWidthPercentage(100);
            encabezado.addCell(celdaLogo("logo-tecnm.png", 125, 55));
            PdfPCell centro = new PdfPCell();
            centro.setBorder(Rectangle.NO_BORDER);
            centro.setVerticalAlignment(Element.ALIGN_MIDDLE);
            centro.addElement(centrado("Tecnológico Nacional de México", fTexto, 0, 2));
            centro.addElement(centrado("Instituto Tecnológico de Chilpancingo", fInst, 0, 2));
            centro.addElement(centrado("Plataforma de gestión de eventos EventoITCH", fTexto, 0, 0));
            encabezado.addCell(centro);
            encabezado.addCell(celdaLogo("logo-itch.png", 65, 65));
            encabezado.setSpacingAfter(16);
            doc.add(encabezado);
            doc.add(centrado("CONSTANCIA", fTitulo, 0, 6));
            doc.add(centrado(esAsistencia ? "de asistencia" : "de participación", fTexto, 0, 24));
            doc.add(centrado("Se otorga la presente a", fTexto, 0, 8));
            doc.add(centrado(c.getEstudiante(), fNombre, 0, 12));

            String rol = switch (c.getInscripcion().getTipoParticipante()) {
                case DOCENTE -> "por su participación como docente en";
                case INVITADO -> "por su participación como invitado(a) en";
                default -> "por su asistencia a";
            };
            doc.add(centrado(rol, fTexto, 0, 6));
            String categoria = ev.getCategoria() != null ? " (" + ev.getCategoria().getNombre() + ")" : "";
            doc.add(centrado("«" + ev.getTitulo() + "»" + categoria, fEvento, 0, 8));

            StringBuilder detalle = new StringBuilder();
            if (!periodo.isEmpty()) {
                detalle.append("realizado ").append(periodo);
            }
            if (ev.getEspacio() != null) {
                detalle.append(detalle.length() > 0 ? ", en " : "en ").append(ev.getEspacio().getNombre());
            }
            if (detalle.length() > 0) {
                doc.add(centrado(detalle + ".", fTexto, 0, 4));
            }
            if (c.getDiasEvento() != null && c.getDiasEvento() > 1) {
                doc.add(centrado("Asistencia registrada: " + c.getDiasAsistidos() + " de " + c.getDiasEvento() + " días.", fTexto, 0, 4));
            }
            if (ev.getOrganizador() != null) {
                doc.add(centrado("Organiza: " + ev.getOrganizador(), fTexto, 0, 4));
            }

            doc.add(centrado("Chilpancingo de los Bravo, Guerrero, a " + c.getFechaEmision().toLocalDate().format(FMT_LARGO) + ".",
                    fTexto, 26, 0));

            // Pie con folio para verificación
            Paragraph pie = centrado("Folio: " + c.getFolioUnico() + "   ·   Verificación: " + c.getUrlDocumentoPDF()
                    + "   ·   Documento generado por EventoITCH", fPie, 30, 0);
            doc.add(pie);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el PDF de la constancia: " + e.getMessage(), e);
        } finally {
            if (doc.isOpen()) {
                doc.close();
            }
        }
        return out.toByteArray();
    }

    // Celda con un logo de static/assets/img/logos (si no existe, queda vacía)
    private static PdfPCell celdaLogo(String archivo, float ancho, float alto) {
        PdfPCell celda = new PdfPCell();
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        ClassPathResource recurso = new ClassPathResource("static/assets/img/logos/" + archivo);
        if (recurso.exists()) {
            try (InputStream in = recurso.getInputStream()) {
                Image logo = Image.getInstance(in.readAllBytes());
                logo.scaleToFit(ancho, alto);
                logo.setAlignment(Element.ALIGN_CENTER);
                celda.addElement(logo);
            } catch (Exception e) {
                System.out.println("No se pudo cargar el logo " + archivo + ": " + e.getMessage());
            }
        }
        return celda;
    }

    private static Paragraph centrado(String texto, Font font, float antes, float despues) {
        Paragraph p = new Paragraph(texto, font);
        p.setAlignment(Element.ALIGN_CENTER);
        p.setSpacingBefore(antes);
        p.setSpacingAfter(despues);
        return p;
    }
}
