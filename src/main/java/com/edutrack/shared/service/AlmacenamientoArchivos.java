package com.edutrack.shared.service;

import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.incidencias.Incidencias;// Único punto de acceso a Cloudinary: foto de perfil (pública) y archivos con datos personales (privados)
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.edutrack.shared.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlmacenamientoArchivos {

    private static final byte[] ZIP = {'P', 'K', 3, 4};

    /** Formatos aceptados, detectados por su contenido (firma de bytes), no por la extensión. */
    public enum TipoArchivo {
        PDF("pdf", "application/pdf", "image", new byte[]{'%', 'P', 'D', 'F', '-'}),
        JPG("jpg", "image/jpeg",      "image", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
        PNG("png", "image/png",       "image", new byte[]{(byte) 0x89, 'P', 'N', 'G'}),
        WEBP("webp", "image/webp",    "image", new byte[]{'R', 'I', 'F', 'F'}),
        // Office moderno: un ZIP con estructura propia (Cloudinary los guarda como recurso "raw")
        DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "raw", ZIP),
        XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",       "raw", ZIP),
        // Video (solo adjuntos de avisos): MP4 y MOV se reconocen por la caja "ftyp"; WebM por su cabecera EBML
        MP4("mp4", "video/mp4",       "video", null),
        MOV("mov", "video/quicktime", "video", null),
        WEBM("webm", "video/webm",    "video", new byte[]{0x1A, 0x45, (byte) 0xDF, (byte) 0xA3});

        public final String extension;
        public final String mime;
        final String recurso;
        private final byte[] firma;

        TipoArchivo(String extension, String mime, String recurso, byte[] firma) {
            this.extension = extension;
            this.mime = mime;
            this.recurso = recurso;
            this.firma = firma;
        }

        public boolean esImagen() {
            return this == JPG || this == PNG || this == WEBP;
        }

        public boolean esVideo() {
            return recurso.equals("video");
        }

        public static final Set<TipoArchivo> VIDEOS = Set.of(MP4, MOV, WEBM);

        static TipoArchivo detectar(byte[] contenido) {
            TipoArchivo video = detectarVideo(contenido);
            if (video != null) return video;
            TipoArchivo tipo = Arrays.stream(values())
                    .filter(t -> t.firma != null && contenido.length >= t.firma.length
                            && Arrays.equals(Arrays.copyOf(contenido, t.firma.length), t.firma))
                    // RIFF también lo usan WAV/AVI: un WEBP lleva "WEBP" en los bytes 8-11
                    .filter(t -> t != WEBP || (contenido.length >= 12
                            && new String(contenido, 8, 4).equals("WEBP")))
                    .findFirst().orElse(null);
            if (tipo == WEBM) {
                // EBML también es Matroska (.mkv): solo se acepta si declara el tipo "webm"
                String cabecera = new String(contenido, 0, Math.min(contenido.length, 64), StandardCharsets.ISO_8859_1);
                return cabecera.contains("webm") ? WEBM : null;
            }
            return tipo == DOCX ? detectarOffice(contenido) : tipo;
        }

        /** MP4/MOV: bytes 4-7 = "ftyp" y la marca en 8-11. HEIC y AVIF usan la misma caja pero son imágenes. */
        private static TipoArchivo detectarVideo(byte[] contenido) {
            if (contenido.length < 12) return null;
            if (!new String(contenido, 4, 4, StandardCharsets.ISO_8859_1).equals("ftyp")) return null;
            String marca = new String(contenido, 8, 4, StandardCharsets.ISO_8859_1);
            if (Set.of("heic", "heix", "hevc", "mif1", "msf1", "avif", "avis").contains(marca)) return null;
            return marca.equals("qt  ") ? MOV : MP4;
        }

        /** Un ZIP solo es Word o Excel si tiene su estructura interna, y se rechaza si trae macros. */
        private static TipoArchivo detectarOffice(byte[] contenido) {
            boolean word = false, excel = false;
            try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(contenido))) {
                ZipEntry entrada;
                int vistas = 0;
                while ((entrada = zip.getNextEntry()) != null && vistas++ < 500) {
                    String nombre = entrada.getName();
                    if (nombre.toLowerCase().endsWith("vbaproject.bin")) return null;
                    if (nombre.equals("word/document.xml")) word = true;
                    if (nombre.equals("xl/workbook.xml"))   excel = true;
                }
            } catch (IOException e) {
                return null;
            }
            return word ? DOCX : excel ? XLSX : null;
        }

        public static TipoArchivo deExtension(String extension) {
            return Arrays.stream(values()).filter(t -> t.extension.equalsIgnoreCase(extension))
                    .findFirst().orElse(PDF);
        }
    }

    /** Referencia a un archivo privado guardado en Cloudinary. */
    public record ArchivoPrivado(String publicId, String formato) {}

    /** Bytes de un archivo listos para enviar al navegador. */
    public record Contenido(byte[] bytes, String mime) {}

    // PDF e imágenes se guardan como recurso "image" de Cloudinary; Word y Excel como "raw"; los videos como "video"
    private static final String RECURSO = "image";
    private static final String PRIVADO = "private";
    private static final String CARPETA_FOTOS = "edutrack/perfiles/usuario_";

    private final Cloudinary cloudinary;
    private final Incidencias incidencias;
    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // ─── Archivos privados (documentos, CV) ──────────────────────────────────

    /**
     * Sube un archivo como PRIVADO: no tiene URL pública y solo el backend puede descargarlo.
     * Valida tamaño y formato real del contenido.
     */
    public ArchivoPrivado subirPrivado(MultipartFile archivo, String publicId,
                                       Set<TipoArchivo> permitidos, long maxBytes) {
        return subirPrivado(archivo, publicId, permitidos, maxBytes, maxBytes);
    }

    /** Igual, con un límite distinto para los videos (pesan más que un documento). */
    public ArchivoPrivado subirPrivado(MultipartFile archivo, String publicId,
                                       Set<TipoArchivo> permitidos, long maxBytes, long maxBytesVideo) {
        TipoArchivo tipo = validar(archivo, permitidos, maxBytes, maxBytesVideo);
        // En "raw" la extensión forma parte del identificador (así se descarga con su nombre correcto)
        if (tipo.recurso.equals("raw")) publicId = publicId + "." + tipo.extension;
        try {
            cloudinary.uploader().upload(archivo.getBytes(), ObjectUtils.asMap(
                    "public_id",     publicId,
                    "resource_type", tipo.recurso,
                    "type",          PRIVADO,
                    "overwrite",     true,
                    "invalidate",    true));
            log.info("Archivo privado subido: {}", publicId);
            return new ArchivoPrivado(publicId, tipo.extension);
        } catch (IOException e) {
            log.error("Error subiendo archivo privado {}: {}", publicId, e.getMessage());
            throw new BadRequestException("No se pudo subir el archivo");
        }
    }

    /** Descarga un archivo privado con una URL firmada de corta duración (no sale del backend). */
    public Contenido descargarPrivado(String publicId, String formato) {
        TipoArchivo tipo = TipoArchivo.deExtension(formato);
        try {
            String firmada = cloudinary.privateDownload(publicId, tipo.recurso.equals("raw") ? "" : formato,
                    new java.util.HashMap<String, Object>(Map.of(
                    "resource_type", tipo.recurso,
                    "type",          PRIVADO,
                    "expires_at",    System.currentTimeMillis() / 1000 + 60)));
            return new Contenido(descargar(firmada), tipo.mime);
        } catch (Exception e) {
            log.error("Error descargando archivo privado {}: {}", publicId, e.getMessage());
            throw new BadRequestException("No se pudo obtener el archivo");
        }
    }

    /** Descarga un archivo antiguo subido con URL pública (documentos anteriores a los privados). */
    public Contenido descargarPublico(String url, String formato) {
        try {
            return new Contenido(descargar(url), TipoArchivo.deExtension(formato).mime);
        } catch (Exception e) {
            log.error("Error descargando {}: {}", url, e.getMessage());
            throw new BadRequestException("No se pudo obtener el archivo");
        }
    }

    public void eliminarPrivado(String publicId) {
        eliminar(publicId, RECURSO, PRIVADO);
    }

    /** Elimina un archivo privado de cualquier formato (Word y Excel viven en otro tipo de recurso). */
    public void eliminarPrivado(String publicId, String formato) {
        eliminar(publicId, TipoArchivo.deExtension(formato).recurso, PRIVADO);
    }

    /** Elimina un archivo antiguo público indicando su tipo de recurso real ("image" o "raw"). */
    public void eliminarPublico(String publicId, String recursoTipo) {
        eliminar(publicId, recursoTipo, "upload");
    }

    // ─── Foto de perfil (pública: se muestra como avatar) ────────────────────

    public String subirFotoPerfil(MultipartFile file, Long usuarioId) {
        long max = 2 * 1024 * 1024;
        validar(file, Set.of(TipoArchivo.JPG, TipoArchivo.PNG, TipoArchivo.WEBP), max, max);
        try {
            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                    "public_id",     CARPETA_FOTOS + usuarioId,
                    "overwrite",     true,
                    "resource_type", RECURSO,
                    "width",         300,
                    "height",        300,
                    "crop",          "fill",
                    "gravity",       "face"));
            String url = (String) result.get("secure_url");
            log.info("Foto de perfil subida para usuario {}: {}", usuarioId, url);
            return url;
        } catch (IOException e) {
            log.error("Error subiendo foto a Cloudinary: {}", e.getMessage());
            throw new BadRequestException("No se pudo subir la imagen");
        }
    }

    public void eliminarFotoPerfil(Long usuarioId) {
        eliminar(CARPETA_FOTOS + usuarioId, RECURSO, "upload");
    }

    // ─── Internos ────────────────────────────────────────────────────────────

    private TipoArchivo validar(MultipartFile archivo, Set<TipoArchivo> permitidos, long maxBytes, long maxBytesVideo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new BadRequestException("El archivo está vacío");
        }
        long maximo = Math.max(maxBytes, maxBytesVideo);
        if (archivo.getSize() > maximo) {
            throw new BadRequestException("El archivo no debe superar " + (maximo / (1024 * 1024)) + " MB");
        }
        TipoArchivo tipo;
        try {
            tipo = TipoArchivo.detectar(archivo.getBytes());
        } catch (IOException e) {
            throw new BadRequestException("No se pudo leer el archivo");
        }
        if (tipo == null || !permitidos.contains(tipo)) {
            String lista = permitidos.stream().map(t -> t.name()).sorted().collect(Collectors.joining(", "));
            throw new BadRequestException("Formato no permitido. Solo se aceptan: " + lista);
        }
        long limite = tipo.esVideo() ? maxBytesVideo : maxBytes;
        if (archivo.getSize() > limite) {
            throw new BadRequestException((tipo.esVideo() ? "El video" : "El archivo") + " no debe superar "
                    + (limite / (1024 * 1024)) + " MB");
        }
        return tipo;
    }

    private byte[] descargar(String url) throws IOException, InterruptedException {
        HttpResponse<byte[]> resp = http.send(
                HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(120)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() != 200) {
            throw new IOException("Cloudinary respondió HTTP " + resp.statusCode());
        }
        return resp.body();
    }

    private void eliminar(String publicId, String recursoTipo, String tipo) {
        try {
            Map<?, ?> r = cloudinary.uploader().destroy(publicId, ObjectUtils.asMap(
                    "resource_type", recursoTipo, "type", tipo, "invalidate", true));
            // destroy no lanza error si no existe: hay que mirar el resultado
            if ("ok".equals(r.get("result"))) {
                log.info("Archivo eliminado de Cloudinary: {}", publicId);
            } else if ("not found".equals(r.get("result"))) {
                log.info("Archivo ya no estaba en Cloudinary: {}", publicId);
            } else {
                log.warn("Cloudinary no eliminó {} ({}/{}): {}", publicId, recursoTipo, tipo, r.get("result"));
                // Puede ser un dato personal que debía borrarse (CV, documento): incidencia operativa
                incidencias.registrar(TipoIncidencia.ARCHIVO_NO_ELIMINADO, "eliminar archivo " + recursoTipo,
                        "ARCHIVO|" + r.get("result"), "Cloudinary respondió: " + r.get("result"), Map.of("publicId", publicId));
            }
        } catch (Exception e) {
            log.warn("No se pudo eliminar {} de Cloudinary: {}", publicId, e.getMessage());
            incidencias.registrar(TipoIncidencia.ARCHIVO_NO_ELIMINADO, "eliminar archivo " + recursoTipo,
                    "ARCHIVO|" + Incidencias.causa(e), e, Map.of("publicId", publicId));
        }
    }
}
