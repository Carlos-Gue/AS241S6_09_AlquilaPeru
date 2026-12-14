package com.alquilaperu.backend.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "payments")
public class Payment {

    @Id
    private String id;

    /** ID visible en la UI, ej: PAY-3421. Generado por el backend. */
    @Indexed(unique = true)
    private String paymentId;

    private String property;        // propertyId referenciado
    private String from;            // nombre del inquilino

    private String due;             // fecha de vencimiento formateada (display)
    private String dueIso;          // fecha de vencimiento "YYYY-MM-DD" (para comparaciones)

    @DecimalMin(value = "0.01", message = "El monto debe ser mayor que 0.")
    private Double amount;

    private String status;          // pending | paid | overdue

    private String network;
    private String txHash;

    private String contractId;

    @Pattern(regexp = "^(0x[a-fA-F0-9]{40})?$",
             message = "La wallet del propietario debe tener el formato 0x + 40 hex.")
    private String walletAddress;   // wallet del propietario

    @Pattern(regexp = "^(0x[a-fA-F0-9]{40})?$",
             message = "La wallet del inquilino debe tener el formato 0x + 40 hex.")
    private String tenantWallet;    // wallet del inquilino (para filtrar por inquilino)

    /**
     * Índice de la cuota en el cronograma (0-based internamente, 1-based en la UI).
     * Vincula este Payment con Contract.paymentSchedule[installmentIndex].
     * null para pagos legacy sin vínculo.
     */
    private Integer installmentIndex;

    private String paidAt;          // timestamp ISO cuando se confirmó el pago
}
