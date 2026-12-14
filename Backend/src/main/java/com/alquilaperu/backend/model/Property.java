package com.alquilaperu.backend.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "properties")
public class Property {

    @Id
    private String id;

    /** ID visible en la UI, ej: AP-1234. Generado por el backend. */
    @Indexed(unique = true)
    private String propertyId;

    // ── Datos básicos ──────────────────────────────────────────────────────
    @NotBlank(message = "El título es obligatorio.")
    private String title;      // 5–120 chars
    @NotBlank(message = "El distrito es obligatorio.")
    private String district;   // ubicación

    /** Departamento, Casa, Terreno, Oficina, Local Comercial */
    private String type;

    /**
     * Estados válidos:
     *   available    — Disponible
     *   reserved     — Reservado
     *   rented       — Alquilado    (asignado por sistema al crear contrato de alquiler)
     *   sold         — Vendido      (asignado por sistema al crear contrato de compraventa)
     *   repairing    — En reparación
     *   remodeling   — En remodelación
     *   paused       — Pausada (no publicada)
     *
     * "rented" y "sold" solo los asigna el sistema desde contratos.
     */
    private String status;

    private String price;      // display: "1200 USDC / mes"

    @DecimalMin(value = "0.0", inclusive = true, message = "El precio no puede ser negativo.")
    private Double priceUsd;   // precio numérico (alquiler mensual o venta)

    /** Precio de venta (para modalidad Compraventa o Ambos) */
    @DecimalMin(value = "0.0", inclusive = true, message = "El precio de venta no puede ser negativo.")
    private Double salePriceUsd;

    /**
     * Modalidad de la propiedad: "Alquiler" | "Compraventa" | "Ambos"
     * Determina qué tipo de contratos se pueden crear.
     */
    private String modalidad;

    private String owner;      // nombre del propietario
    private String area;       // "118 m²"

    @NotNull(message = "La wallet es obligatoria.")
    @Pattern(regexp = "^0x[a-fA-F0-9]{40}$",
             message = "La wallet debe tener el formato 0x + 40 caracteres hexadecimales.")
    private String walletAddress;

    // ── Imágenes ──────────────────────────────────────────────────────────
    /**
     * Lista de IDs de stored_files. El primer elemento es la portada.
     * Para compatibilidad: si el elemento empieza por "http", es una URL legacy.
     */
    private List<String> images = new ArrayList<>();

    /** @deprecated usar images.get(0). Mantenido para compatibilidad. */
    private String image;

    // ── Características técnicas ──────────────────────────────────────────
    private PropertyFeatures features = new PropertyFeatures();

    // ── Amenidades ────────────────────────────────────────────────────────
    private List<String> amenities = new ArrayList<>();

    // ── Financiero ────────────────────────────────────────────────────────
    @DecimalMin(value = "0.0", inclusive = true, message = "El depósito no puede ser negativo.")
    private Double securityDeposit = 0.0;

    // ── Clases internas ───────────────────────────────────────────────────
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PropertyFeatures {
        private Integer bedrooms      = 0;
        private Integer bathrooms     = 0;
        private Integer parkingSpaces = 0;
        private Integer floor         = 0;
    }
}
