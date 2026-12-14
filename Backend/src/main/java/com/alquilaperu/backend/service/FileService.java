package com.alquilaperu.backend.service;

import com.alquilaperu.backend.model.StoredFile;
import com.alquilaperu.backend.repository.StoredFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class FileService {

    private final StoredFileRepository storedFileRepository;

    // Límites en bytes
    private static final long MAX_IMAGE_BYTES = 8L * 1024 * 1024;  // 8 MB original
    private static final long MAX_PDF_BYTES   = 5L * 1024 * 1024;  // 5 MB
    // Límite real del documento almacenado (tras compresión)
    private static final long MAX_STORED_BYTES = 2L * 1024 * 1024; // 2 MB (imagen comprimida)

    // Lista blanca de MIME types permitidos (bloquea image/svg+xml y otros activos)
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final String PDF_TYPE = "application/pdf";

    /**
     * Guarda un archivo recibido en Base64 desde el frontend.
     *
     * @param filename    nombre del archivo
     * @param contentType MIME type
     * @param size        tamaño en bytes declarado por el cliente
     * @param sha256      hash SHA-256 declarado por el cliente
     * @param base64Data  contenido en Base64
     * @param uploadedBy  wallet del usuario
     * @return el documento guardado (sin el campo data en la respuesta)
     */
    public StoredFile save(String filename, String contentType, Long size,
                           String sha256, String base64Data, String uploadedBy) {

        // ── Validar MIME (lista blanca; bloquea svg/activos) ───────────────────
        String ct = contentType == null ? "" : contentType.trim().toLowerCase(Locale.ROOT);
        boolean isImage = ALLOWED_IMAGE_TYPES.contains(ct);
        boolean isPdf   = PDF_TYPE.equals(ct);
        if (!isImage && !isPdf) {
            throw new IllegalArgumentException(
                "Tipo de archivo no permitido. Solo imagen (JPG/PNG/WebP) o PDF.");
        }

        // ── Decodificar Base64 (integridad) ───────────────────────────────────
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(base64Data);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("El contenido Base64 no es válido.");
        }

        // ── Tamaño REAL (no el declarado por el cliente) ──────────────────────
        if (size != null) {
            if (isImage && size > MAX_IMAGE_BYTES) throw new IllegalArgumentException("La imagen supera 8 MB.");
            if (isPdf   && size > MAX_PDF_BYTES)   throw new IllegalArgumentException("El PDF supera 5 MB.");
        }
        if (isImage && bytes.length > MAX_IMAGE_BYTES)   throw new IllegalArgumentException("La imagen supera 8 MB.");
        if (isPdf   && bytes.length > MAX_PDF_BYTES)     throw new IllegalArgumentException("El PDF supera 5 MB.");
        if (isImage && bytes.length > MAX_STORED_BYTES)  throw new IllegalArgumentException(
            "La imagen comprimida supera 2 MB. Por favor comprime más el archivo.");
        if (bytes.length == 0) throw new IllegalArgumentException("El archivo está vacío.");

        // ── SHA-256 REAL calculado en servidor (no confiar en el cliente) ─────
        String realSha256 = sha256Hex(bytes);

        // Deduplicación por SHA-256 real
        Optional<StoredFile> existing = storedFileRepository.findBySha256(realSha256);
        if (existing.isPresent()) return withoutData(existing.get());

        StoredFile file = new StoredFile();
        file.setFilename(sanitizeFilename(filename));
        file.setContentType(ct);
        file.setSize((long) bytes.length);
        file.setSha256(realSha256);            // ignora el sha256 declarado por el cliente
        file.setData(base64Data);
        file.setUploadedBy(uploadedBy != null ? uploadedBy.toLowerCase() : null);
        file.setCreatedAt(Instant.now());

        StoredFile saved = storedFileRepository.save(file);
        return withoutData(saved);
    }

    /** Sanitiza el nombre de archivo (anti header-injection / path traversal). */
    private String sanitizeFilename(String name) {
        if (name == null || name.isBlank()) return "archivo";
        String n = name.replace("\r", "").replace("\n", "").replace("\\", "/").trim();
        int slash = Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\'));
        if (slash >= 0) n = n.substring(slash + 1);
        n = n.replace("..", "").replaceAll("[\\\\/:*?\"<>|\\x00-\\x1F\\x7F]", "").trim();
        if (n.isBlank()) n = "archivo";
        return n.length() > 120 ? n.substring(0, 120) : n;
    }

    private String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(data));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo calcular SHA-256.");
        }
    }

    /**
     * Obtiene un archivo por su ID con su contenido Base64.
     * Solo este método devuelve el campo data.
     */
    public Optional<StoredFile> findById(String id) {
        return storedFileRepository.findById(id);
    }

    /**
     * Verifica que un fileId exista.
     */
    public boolean exists(String id) {
        return id != null && storedFileRepository.existsById(id);
    }

    /**
     * Copia el documento sin el campo data (para respuestas de listado/upload).
     */
    private StoredFile withoutData(StoredFile f) {
        StoredFile copy = new StoredFile();
        copy.setId(f.getId());
        copy.setFilename(f.getFilename());
        copy.setContentType(f.getContentType());
        copy.setSize(f.getSize());
        copy.setSha256(f.getSha256());
        copy.setUploadedBy(f.getUploadedBy());
        copy.setCreatedAt(f.getCreatedAt());
        copy.setData(null); // nunca en listados
        return copy;
    }
}
