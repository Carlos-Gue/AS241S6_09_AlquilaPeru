package com.alquilaperu.backend.controller;

import com.alquilaperu.backend.model.Contract;
import com.alquilaperu.backend.service.ContractService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/contracts")
@RequiredArgsConstructor
public class ContractController {

    private final ContractService contractService;

    /**
     * GET /api/contracts?wallet=0x...
     * Devuelve contratos donde la wallet es propietario O inquilino.
     */
    @GetMapping
    public List<Contract> getContracts(@RequestParam String wallet) {
        List<Contract> list = contractService.getByWallet(wallet);
        // Marcar cuotas vencidas (PENDING con fecha pasada) como OVERDUE
        List<Contract> result = new java.util.ArrayList<>(list.size());
        for (Contract c : list) {
            result.add(contractService.updateOverdueInstallments(c));
        }
        return result;
    }

    /**
     * POST /api/contracts
     * Registra un nuevo contrato, genera cronograma y actualiza la propiedad.
     */
    @PostMapping
    public ResponseEntity<?> createContract(@Valid @RequestBody Contract contract) {
        try {
            Contract saved = contractService.save(contract);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * PATCH /api/contracts/{contractId}/status
     * Body: { "status": "ACTIVE" | "CANCELLED" | "TERMINATED" }
     */
    @PatchMapping("/{contractId}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable String contractId,
            @RequestBody Map<String, String> body) {
        String newStatus = body.get("status");
        if (newStatus == null || newStatus.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El campo 'status' es obligatorio."));
        }
        return contractService.updateStatus(contractId, newStatus)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    /**
     * PATCH /api/contracts/{contractId}/sign/{part}
     * part = "owner" | "tenant"
     *
     * Body:
     * {
     *   "message":   "AlquilaPeru | CTR-1234 | ...",
     *   "signature": "0x...",
     *   "wallet":    "0x..."   (wallet del firmante para validación adicional)
     * }
     */
    @PatchMapping("/{contractId}/sign/{part}")
    public ResponseEntity<?> sign(
            @PathVariable String contractId,
            @PathVariable String part,
            @RequestBody Map<String, String> body) {
        String message   = body.get("message");
        String signature = body.get("signature");
        String wallet    = body.get("wallet");

        if (message == null || message.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El campo 'message' es obligatorio."));
        }
        if (signature == null || signature.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El campo 'signature' es obligatorio."));
        }

        try {
            return contractService.sign(contractId, part, message, signature, wallet)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(Map.of("error", "Error al verificar la firma: " + e.getMessage()));
        }
    }

    /**
     * PATCH /api/contracts/{contractId}
     * Edita campos del contrato (solo si ninguna parte ha firmado).
     * Body: { "amount": "...", "amountNum": 1200, "depositAmount": 2400,
     *         "end": "...", "endRaw": "...", "due": "...", "dueRaw": "..." }
     */
    @PatchMapping("/{contractId}")
    public ResponseEntity<?> updateContract(
            @PathVariable String contractId,
            @RequestBody Map<String, Object> body) {
        try {
            return contractService.update(contractId, body)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * DELETE /api/contracts/{contractId}
     * Elimina el contrato si no hay firmas ni pagos registrados.
     * Si ya tiene firmas o está activo, cancela el contrato (status=CANCELLED)
     * y devuelve la propiedad a "available" (alquiler).
     */
    @DeleteMapping("/{contractId}")
    public ResponseEntity<?> deleteOrCancelContract(@PathVariable String contractId) {
        try {
            contractService.deleteOrCancel(contractId);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
