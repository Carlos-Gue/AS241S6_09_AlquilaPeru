package com.alquilaperu.backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.time.Instant;

/**
 * Colección: stored_files
 *
 * Guarda archivos (imágenes WebP, PDFs) en Base64 dentro de MongoDB.
 * Los documentos de Propiedad y Contrato solo guardan el `id` del archivo.
 * Los endpoints de listado NUNCA devuelven el campo `data`.
 *
 * Límites:
 *   - Imágenes: comprimidas a WebP ≤500 KB (originales ≤8 MB)
 *   - PDFs: ≤5 MB originales
 *   - MongoDB: límite de 16 MB por documento → bien cubierto con estos límites
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "stored_files")
public class StoredFile {

    @Id
    private String id;

    /** Nombre original del archivo (ej: "contrato-2024.pdf") */
    private String filename;

    /** MIME type (ej: "image/webp", "application/pdf") */
    private String contentType;

    /** Tamaño en bytes del archivo (tras compresión si aplica) */
    private Long size;

    /** SHA-256 del contenido (hex string de 64 chars) */
    @Indexed
    private String sha256;

    /**
     * Contenido del archivo en Base64.
     * Solo se devuelve en GET /api/files/{id}.
     * NUNCA se incluye en listados.
     */
    private String data;

    /** Wallet del usuario que subió el archivo */
    @Indexed
    private String uploadedBy;

    /** Fecha de creación (UTC) */
    private Instant createdAt = Instant.now();
}
