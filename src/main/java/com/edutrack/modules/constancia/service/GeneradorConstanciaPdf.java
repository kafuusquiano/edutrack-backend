package com.edutrack.modules.constancia.service;
// PDF de la constancia: texto formal, datos de la práctica y QR que lleva a la verificación pública
import com.edutrack.modules.constancia.entity.Constancia;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

@Component
public class GeneradorConstanciaPdf {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", new Locale("es", "PE"));
    private static final Color AZUL = new Color(26, 86, 219);
    private static final Color GRIS = new Color(100, 116, 139);

    private static final Font TITULO      = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, AZUL);
    private static final Font INSTITUCION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, Color.BLACK);
    private static final Font TEXTO       = FontFactory.getFont(FontFactory.HELVETICA, 11.5f, Color.BLACK);
    private static final Font NEGRITA     = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11.5f, Color.BLACK);
    private static final Font ETIQUETA    = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, GRIS);
    private static final Font DATO        = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10.5f, Color.BLACK);
    private static final Font PIE         = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, GRIS);
    private static final Font CODIGO      = FontFactory.getFont(FontFactory.COURIER_BOLD, 12, Color.BLACK);

    public byte[] generar(Constancia c, String urlVerificacion) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 64, 64, 64, 56);
        try {
            PdfWriter.getInstance(doc, salida);
            doc.addTitle("Constancia de prácticas preprofesionales");
            doc.addCreator("EduTrack");
            doc.open();

            Paragraph institucion = new Paragraph(c.getInstitucionNombre().toUpperCase(new Locale("es")), INSTITUCION);
            institucion.setAlignment(Element.ALIGN_CENTER);
            doc.add(institucion);
            Paragraph titulo = new Paragraph("CONSTANCIA DE PRÁCTICAS PREPROFESIONALES", TITULO);
            titulo.setAlignment(Element.ALIGN_CENTER);
            titulo.setSpacingBefore(18);
            titulo.setSpacingAfter(28);
            doc.add(titulo);

            Paragraph cuerpo = new Paragraph();
            cuerpo.setLeading(19);
            cuerpo.setAlignment(Element.ALIGN_JUSTIFIED);
            cuerpo.add(new Chunk("Se deja constancia de que ", TEXTO));
            cuerpo.add(new Chunk(c.getEstudianteNombre(), NEGRITA));
            if (c.getEstudianteCarrera() != null) {
                cuerpo.add(new Chunk(", estudiante de la carrera de ", TEXTO));
                cuerpo.add(new Chunk(c.getEstudianteCarrera(), NEGRITA));
            }
            cuerpo.add(new Chunk(", realizó sus prácticas preprofesionales en ", TEXTO));
            cuerpo.add(new Chunk(c.getEmpresaNombre(), NEGRITA));
            cuerpo.add(new Chunk(", desde el " + FECHA.format(c.getFechaInicio()) + " hasta el "
                    + FECHA.format(c.getFechaFin()) + ", y cumplió un total de ", TEXTO));
            cuerpo.add(new Chunk(c.getHorasAprobadas() + " horas", NEGRITA));
            cuerpo.add(new Chunk(" validadas por la empresa"
                    + (c.getSupervisorNombre() != null ? ", bajo la supervisión de " + c.getSupervisorNombre() : "") + ".", TEXTO));
            doc.add(cuerpo);

            if (c.getPromedioEvaluacion() != null) {
                Paragraph eval = new Paragraph();
                eval.setSpacingBefore(10);
                eval.add(new Chunk("Evaluación de desempeño otorgada por la empresa: ", TEXTO));
                eval.add(new Chunk(c.getPromedioEvaluacion().stripTrailingZeros().toPlainString() + " de 5", NEGRITA));
                doc.add(eval);
            }

            Paragraph uso = new Paragraph("Se expide la presente a solicitud del interesado para los fines que estime convenientes.", TEXTO);
            uso.setSpacingBefore(14);
            doc.add(uso);

            doc.add(tablaDatos(c));
            doc.add(verificacion(c, urlVerificacion));

            Paragraph pie = new Paragraph("Emitida el " + FECHA.format(c.getEmitidaEn().toLocalDate())
                    + " mediante EduTrack. Su autenticidad puede comprobarse con el código de verificación.", PIE);
            pie.setSpacingBefore(14);
            doc.add(pie);
        } catch (DocumentException | IOException | WriterException e) {
            throw new IllegalStateException("No se pudo generar la constancia", e);
        } finally {
            if (doc.isOpen()) doc.close();
        }
        return salida.toByteArray();
    }

    private PdfPTable tablaDatos(Constancia c) throws DocumentException {
        PdfPTable tabla = new PdfPTable(2);
        tabla.setWidthPercentage(100);
        tabla.setSpacingBefore(26);
        tabla.setWidths(new float[]{1, 1});
        var datos = new java.util.LinkedHashMap<String, String>();
        datos.put("Estudiante", c.getEstudianteNombre());
        datos.put("Institución", c.getInstitucionNombre());
        datos.put("Empresa", c.getEmpresaNombre());
        datos.put("Horas validadas", c.getHorasAprobadas().toString());
        datos.put("Inicio", FECHA.format(c.getFechaInicio()));
        datos.put("Fin", FECHA.format(c.getFechaFin()));
        for (Map.Entry<String, String> d : datos.entrySet()) {
            PdfPCell celda = new PdfPCell();
            celda.setBorderColor(new Color(226, 232, 240));
            celda.setPadding(8);
            celda.addElement(new Paragraph(d.getKey(), ETIQUETA));
            celda.addElement(new Paragraph(d.getValue(), DATO));
            tabla.addCell(celda);
        }
        return tabla;
    }

    private PdfPTable verificacion(Constancia c, String url) throws DocumentException, IOException, WriterException {
        PdfPTable tabla = new PdfPTable(2);
        tabla.setWidthPercentage(100);
        tabla.setSpacingBefore(30);
        tabla.setWidths(new float[]{1, 3.2f});

        Image qr = Image.getInstance(qr(url), null);
        qr.scaleAbsolute(96, 96);
        PdfPCell celdaQr = new PdfPCell(qr);
        celdaQr.setBorder(Rectangle.NO_BORDER);
        tabla.addCell(celdaQr);

        PdfPCell texto = new PdfPCell();
        texto.setBorder(Rectangle.NO_BORDER);
        texto.setVerticalAlignment(Element.ALIGN_MIDDLE);
        texto.addElement(new Paragraph("Código de verificación", ETIQUETA));
        texto.addElement(new Paragraph(c.getCodigo(), CODIGO));
        Paragraph enlace = new Paragraph("Verifique su autenticidad escaneando el código QR o en " + url, PIE);
        enlace.setSpacingBefore(6);
        texto.addElement(enlace);
        tabla.addCell(texto);
        return tabla;
    }

    private java.awt.Image qr(String contenido) throws WriterException {
        BitMatrix matriz = new QRCodeWriter().encode(contenido, BarcodeFormat.QR_CODE, 300, 300,
                Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 1));
        BufferedImage img = new BufferedImage(matriz.getWidth(), matriz.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < matriz.getWidth(); x++) {
            for (int y = 0; y < matriz.getHeight(); y++) {
                img.setRGB(x, y, matriz.get(x, y) ? 0x000000 : 0xFFFFFF);
            }
        }
        return img;
    }
}
