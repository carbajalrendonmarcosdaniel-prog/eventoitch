package itch.tspw.service.jpa;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import itch.tspw.model.Agenda;
import itch.tspw.model.CodigoQR;
import itch.tspw.model.Inscripcion;
import itch.tspw.repository.AgendaRepository;
import itch.tspw.repository.CodigoQRRepository;

@Service
public class CodigoQRServiceJpa implements ICodigoQRServiceJpa {

    @Autowired
    private CodigoQRRepository repoQR;

    @Autowired
    private AgendaRepository repoAgenda;

    @Override
    public CodigoQR generarParaInscripcion(Inscripcion inscripcion) {
        // Si la inscripción ya tenía QR (por ejemplo, se reactivó), se reutiliza el registro
        Optional<CodigoQR> existente = repoQR.findByInscripcionId(inscripcion.getId());
        CodigoQR qr = existente.orElseGet(CodigoQR::new);

        String hash = "ITCH-EV" + inscripcion.getEvento().getId()
                    + "-INS" + inscripcion.getId()
                    + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        qr.setInscripcion(inscripcion);
        qr.setCodigoHash(hash);
        qr.setQrImagenBase64(generarImagenQRBase64(hash));
        qr.setFechaGeneracion(LocalDateTime.now());
        qr.setFueUsado(false);
        qr.setEstatus(1);

        // Expiración: fin del último día programado del evento en la Agenda
        List<Agenda> agendas = repoAgenda.findByEventoIdAndEstatus(inscripcion.getEvento().getId(), 1);
        Optional<LocalDateTime> finEvento = agendas.stream()
                .map(ag -> LocalDateTime.of(ag.getFechaFin(), ag.getHoraFin()))
                .max(Comparator.naturalOrder());
        qr.setFechaExpiracion(finEvento.orElse(LocalDateTime.now().plusDays(7)));

        return repoQR.save(qr);
    }

    @Override
    public CodigoQR buscarPorInscripcion(Integer inscripcionId) {
        CodigoQR qr = repoQR.findByInscripcionIdAndEstatus(inscripcionId, 1).orElse(null);
        // QR cargados desde el script SQL: traen el código pero no la imagen; se dibuja la primera vez que se ve
        if (qr != null && (qr.getQrImagenBase64() == null || qr.getQrImagenBase64().isBlank())) {
            qr.setQrImagenBase64(generarImagenQRBase64(qr.getCodigoHash()));
            qr = repoQR.save(qr);
        }
        return qr;
    }

    @Override
    public CodigoQR buscarPorHash(String codigoHash) {
        return repoQR.findByCodigoHashAndEstatus(codigoHash, 1).orElse(null);
    }

    // Genera la imagen PNG del QR con ZXing y la devuelve en Base64
    private String generarImagenQRBase64(String texto) {
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix bitMatrix = writer.encode(texto, BarcodeFormat.QR_CODE, 260, 260);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            throw new RuntimeException("Error al generar imagen del código QR: " + e.getMessage(), e);
        }
    }
}
