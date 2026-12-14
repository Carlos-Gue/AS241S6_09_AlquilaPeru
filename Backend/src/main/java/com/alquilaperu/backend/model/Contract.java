package com.alquilaperu.backend.model;

import jakarta.validation.constraints.DecimalMin;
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
@Document(collection = "contracts")
public class Contract {

    @Id
    private String id;

    /** ID visible en la UI, ej: CTR-5678. Generado por el backend. */
    @Indexed(unique = true)
    private String contractId;

    // ── Partes del contrato ────────────────────────────────────────────────
    private String property;          // propertyId referenciado (AP-XXXX)
    private String propertyLabel;     // texto completo para mostrar

    @Pattern(regexp = "^[a-zA-ZáéíóúÁÉÍÓÚüÜñÑ\\s\\-'.]{2,80}$",
             message = "El nombre del propietario solo puede contener letras, acentos, espacios, guion, apóstrofe y punto (2–80 caracteres).")
    private String owner;             // nombre del propietario

    @Pattern(regexp = "^0x[a-fA-F0-9]{40}$",
             message = "La wallet del propietario debe tener el formato 0x + 40 caracteres hexadecimales.")
    private String walletAddress;     // wallet del propietario (minúsculas/checksum)

    @Pattern(regexp = "^[a-zA-ZáéíóúÁÉÍÓÚüÜñÑ\\s\\-'.]{2,80}$",
             message = "El nombre del inquilino/comprador solo puede contener letras, acentos, espacios, guion, apóstrofe y punto (2–80 caracteres).")
    private String counterparty;      // nombre del inquilino / comprador

    @Pattern(regexp = "^(0x[a-fA-F0-9]{40})?$",
             message = "La wallet del inquilino debe tener el formato 0x + 40 caracteres hexadecimales.")
    private String tenantWallet;      // wallet del inquilino firmante (puede ser null al crear)

    // ── Tipo y estado ─────────────────────────────────────────────────────
    private String type;              // "Alquiler" | "Compraventa"

    /**
     * Estado del contrato:
     * PENDING_SIGNATURE → PARTIALLY_SIGNED → ACTIVE → TERMINATED | CANCELLED
     */
    private String status = "PENDING_SIGNATURE";

    // ── Fechas ────────────────────────────────────────────────────────────
    private String start;
    private String end;
    private String due;               // vencimiento del primer cobro (formateado)
    private String endRaw;            // "YYYY-MM-DD"
    private String dueRaw;            // "YYYY-MM-DD"
    private String createdAt;

    // ── Financiero ────────────────────────────────────────────────────────
    private String amount;            // "1200 USDC / mes" (display)

    @DecimalMin(value = "0.01", message = "El monto debe ser mayor que 0.")
    private Double amountNum;

    @DecimalMin(value = "0.0", inclusive = true, message = "El depósito no puede ser negativo.")
    private Double depositAmount = 0.0;

    // ── Blockchain ────────────────────────────────────────────────────────
    /**
     * Hash SHA-256 del mensaje canónico del contrato.
     * NO es un txHash on-chain. Se genera al crear el contrato.
     * Etiquetado en la UI como "Hash del contrato (SHA-256)".
     */
    private String contractHash;

    private String network;           // nombre de la red en que se opera

    // ── Archivo PDF ───────────────────────────────────────────────────────
    /** ID en la colección stored_files. null si no se subió PDF. */
    private String pdfFileId;

    /** SHA-256 del PDF original (calculado en frontend y verificado en backend). */
    private String pdfSha256;

    /**
     * @deprecated Usar pdfFileId. Mantenido para registros anteriores con URL manual.
     */
    private String contractFileUrl;

    // ── Firmas EIP-191 ────────────────────────────────────────────────────
    /** Firma del propietario */
    private PartySignature ownerSignature;

    /** Firma del inquilino/comprador */
    private PartySignature tenantSignature;

    // ── Cronograma de pagos ───────────────────────────────────────────────
    private List<ScheduleEntry> paymentSchedule = new ArrayList<>();

    // ═════════════════════════════════════════════════════════════════════
    // Clases internas
    // ═════════════════════════════════════════════════════════════════════

    /**
     * Una cuota del cronograma de pagos.
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ScheduleEntry {
        /** Número de cuota (1-based) */
        private Integer installment;

        /** Fecha de vencimiento formateada "dd MMM yyyy" (del backend) */
        private String  dueDate;

        /** Fecha ISO "YYYY-MM-DD" para comparaciones (añadido en refactor) */
        private String  dueDateIso;

        private Double  amount;

        /** PENDING | PAID | OVERDUE */
        private String  status;

        /** ID del Payment de MongoDB que pagó esta cuota (null hasta que se cobra) */
        private String  paymentId;

        /** txHash on-chain del pago de esta cuota */
        private String  txHash;

        /** Red en la que se pagó */
        private String  network;

        /** Fecha en que se confirmó el pago */
        private String  paidAt;

        // Constructor legado (compatibilidad con generateSchedule existente)
        public ScheduleEntry(Integer installment, String dueDate, Double amount,
                             String status, String paymentId) {
            this.installment = installment;
            this.dueDate     = dueDate;
            this.amount      = amount;
            this.status      = status;
            this.paymentId   = paymentId;
        }
    }

    /**
     * Firma de una de las partes del contrato (EIP-191 / personal_sign).
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PartySignature {
        /** Mensaje que se firmó (mensaje canónico legible) */
        private String message;

        /** Firma hex devuelta por personal_sign (0x + 130 chars) */
        private String signature;

        /** Dirección recuperada por ecrecover en el backend */
        private String signer;

        /** Timestamp ISO 8601 (UTC) */
        private String signedAt;
    }
}
