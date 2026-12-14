package com.alquilaperu.backend.controller;

import com.alquilaperu.backend.model.StoredFile;
import com.alquilaperu.backend.service.FileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Base64;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * FileController — gestión de archivos almacenados en Base64 en MongoDB.
 *
 * POST /api/files          — sube un archivo (body JSON con Base64)
 * GET  /api/files/{id}     — sirve el binario con Content-Type + ETag + Cache-Control
 */
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    /**
     * POST /api/files
     *
     * Body (JSON):
     * {
     *   "filename":    "imagen.webp",
     *   "contentType": "image/webp",
     *   "size":        45678,
     *   "sha256":      "abc123...",
     *   "data":        "<base64 sin prefijo data:...>",
     *   "uploadedBy":  "0x..." (opcional, puede venir del header)
     * }
     *
     * Respuesta (sin el campo data):
     * {
     *   "id":          "6650abc...",
     *   "filename":    "imagen.webp",
     *   "contentType": "image/webp",
     *   "size":        45678,
     *   "sha256":      "abc123...",
     *   "url":         "/api/files/6650abc..."
     * }
     */
    @PostMapping
    public ResponseEntity<?> upload(@RequestBody Map<String, Object> body) {
        try {
            String filename    = (String) body.get("filename");
            String contentType = (String) body.get("contentType");
            Long   size        = body.get("size") != null
                ? ((Number) body.get("size")).longValue() : null;
            String sha256      = (String) body.get("sha256");
            String data        = (String) body.get("data");
            String uploadedBy  = (String) body.get("uploadedBy");

            if (data == null || data.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "El campo 'data' es obligatorio."));
            }

            StoredFile saved = fileService.save(filename, contentType, size, sha256, data, uploadedBy);

            // Añadir campo url a la respuesta
            return ResponseEntity.ok(Map.of(
                "id",          saved.getId(),
                "filename",    saved.getFilename() != null ? saved.getFilename() : "",
                "contentType", saved.getContentType() != null ? saved.getContentType() : "",
                "size",        saved.getSize() != null ? saved.getSize() : 0,
                "sha256",      saved.getSha256() != null ? saved.getSha256() : "",
                "url",         "/api/files/" + saved.getId(),
                "createdAt",   saved.getCreatedAt() != null ? saved.getCreatedAt().toString() : ""
            ));

        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Error interno al procesar el archivo."));
        }
    }

    /**
     * GET /api/files/{id}
     *
     * Sirve el archivo binario con:
     *   - Content-Type correcto
     *   - ETag basado en SHA-256
     *   - Cache-Control: max-age=1 año (los archivos son inmutables una vez guardados)
     *   - Content-Disposition: inline para imágenes, attachment para PDFs
     */
    @GetMapping("/{id}")
    public ResponseEntity<byte[]> serve(
            @PathVariable String id,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch
    ) {
        java.util.Optional<StoredFile> opt = fileService.findById(id);
        if (opt.isEmpty()) {
            return ResponseEntity.<byte[]>notFound().build();
        }

        StoredFile file = opt.get();
        if (file.getData() == null) {
            return ResponseEntity.<byte[]>notFound().build();
        }

        // ETag basado en SHA-256
        String etag = file.getSha256() != null
            ? "\"" + file.getSha256() + "\""
            : "\"" + id + "\"";

        // 304 Not Modified si el cliente ya tiene el recurso en caché
        if (etag.equals(ifNoneMatch)) {
            return ResponseEntity.<byte[]>status(304).build();
        }

        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(file.getData());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.<byte[]>internalServerError().build();
        }

        String contentType = file.getContentType() != null
            ? file.getContentType()
            : "application/octet-stream";

        // Inline para imágenes y PDFs, attachment para el resto
        String filename    = file.getFilename() != null ? file.getFilename() : "archivo";
        String disposition = (contentType.startsWith("image/") || "application/pdf".equals(contentType))
            ? "inline; filename=\"" + filename + "\""
            : "attachment; filename=\"" + filename + "\"";

        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(contentType);
        } catch (Exception e) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }

        // Anti content-sniffing / XSS
        return ResponseEntity.ok()
            .contentType(mediaType)
            .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
            .header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.ETAG, etag)
            .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).immutable())
            .body(bytes);
    }
}
