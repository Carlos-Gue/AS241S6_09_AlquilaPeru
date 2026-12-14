package com.alquilaperu.backend.controller;

import com.alquilaperu.backend.model.Payment;
import com.alquilaperu.backend.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /**
     * GET /api/payments?wallet=0x...
     * Retorna todos los pagos de una wallet.
     */
    @GetMapping
    public List<Payment> getPayments(@RequestParam String wallet) {
        return paymentService.getByWallet(wallet);
    }

    /**
     * POST /api/payments
     * Crea un nuevo pago (generalmente lo hace el backend al crear un contrato).
     */
    @PostMapping
    public ResponseEntity<Payment> createPayment(@Valid @RequestBody Payment payment) {
        Payment saved = paymentService.save(payment);
        return ResponseEntity.ok(saved);
    }

    /**
     * PATCH /api/payments/{paymentId}/status
     * Actualiza el estado de un pago y vincula la cuota del cronograma.
     * Body: { "status": "paid", "txHash": "0x...", "network": "Sepolia", "installmentIndex": 0 }
     */
    @PatchMapping("/{paymentId}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable String paymentId,
            @RequestBody Map<String, Object> body) {
        String status  = (String) body.get("status");
        String txHash  = (String) body.get("txHash");
        String network = (String) body.get("network");
        // installmentIndex (0-based) opcional en el body: vincula el pago a la cuota del contrato
        Integer installmentIndex = null;
        if (body.get("installmentIndex") != null) {
            try {
                installmentIndex = ((Number) body.get("installmentIndex")).intValue();
            } catch (ClassCastException e) {
                return ResponseEntity.badRequest().body(Map.of("error", "installmentIndex debe ser numérico."));
            }
        }
        try {
            return paymentService.updateStatus(paymentId, status, txHash, network, installmentIndex)
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * DELETE /api/payments/{paymentId}
     * Elimina un pago pendiente o fallido.
     * Los pagos confirmados on-chain (txHash != null, status = paid) no se pueden eliminar.
     */
    @DeleteMapping("/{paymentId}")
    public ResponseEntity<?> deletePayment(@PathVariable String paymentId) {
        try {
            paymentService.deleteByPaymentId(paymentId);
            return ResponseEntity.noContent().build();
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
