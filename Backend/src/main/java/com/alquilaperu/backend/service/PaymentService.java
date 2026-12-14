package com.alquilaperu.backend.service;

import com.alquilaperu.backend.model.Payment;
import com.alquilaperu.backend.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ContractService   contractService;   // para vincular pago ↔ cuota

    private static final int MAX_ID_RETRIES = 10;

    /**
     * Devuelve pagos donde la wallet es propietario O inquilino.
     */
    public List<Payment> getByWallet(String walletAddress) {
        if (walletAddress == null || walletAddress.isBlank()) return List.of();
        // Case-insensitive + escapar metacaracteres regex (anti inyección NoSQL)
        return paymentRepository.findByWalletAddressOrTenantWallet(
            java.util.regex.Pattern.quote(walletAddress.trim().toLowerCase()));
    }

    /**
     * Guarda un nuevo pago y genera su ID en el backend.
     */
    public Payment save(Payment payment) {
        // Normalizar wallets
        if (payment.getWalletAddress() != null) {
            payment.setWalletAddress(payment.getWalletAddress().toLowerCase());
        }
        if (payment.getTenantWallet() != null && !payment.getTenantWallet().isBlank()) {
            payment.setTenantWallet(payment.getTenantWallet().toLowerCase());
        }

        // Generar ID único en backend si no viene
        if (payment.getPaymentId() == null || payment.getPaymentId().isBlank()) {
            payment.setPaymentId(generateUniquePaymentId());
        }

        return paymentRepository.save(payment);
    }

    /**
     * Actualiza el estado de un pago a "paid" y, si tiene installmentIndex,
     * actualiza también la cuota correspondiente en el cronograma del contrato.
     *
     * @param paymentId       ID del pago
     * @param newStatus       "paid" | "overdue"
     * @param txHash          hash de la TX on-chain
     * @param network         nombre de la red
     * @return pago actualizado
     */
    public Optional<Payment> updateStatus(String paymentId, String newStatus,
                                          String txHash, String network) {
        return updateStatus(paymentId, newStatus, txHash, network, null);
    }

    /**
     * Actualiza estado del pago y, si se provee installmentIndex (0-based) en el body
     * o ya está en el pago, vincula la cuota correspondiente del contrato.
     */
    public Optional<Payment> updateStatus(String paymentId, String newStatus,
                                          String txHash, String network,
                                          Integer installmentIndex) {
        // Validar estado
        if (newStatus == null || newStatus.isBlank()) {
            throw new IllegalArgumentException("El campo 'status' es obligatorio.");
        }
        final String normStatus = newStatus.trim().toLowerCase();
        if (!normStatus.equals("paid") && !normStatus.equals("overdue") && !normStatus.equals("pending")) {
            throw new IllegalArgumentException("Estado inválido: use pending | paid | overdue.");
        }

        return paymentRepository.findByPaymentId(paymentId).map(p -> {
            // Si se provee installmentIndex en el body, actualizarlo
            if (installmentIndex != null) {
                if (installmentIndex < 0) throw new IllegalArgumentException("installmentIndex no puede ser negativo.");
                p.setInstallmentIndex(installmentIndex);
            }

            p.setStatus(normStatus);
            if (txHash  != null) p.setTxHash(txHash);
            if (network != null) p.setNetwork(network);
            if ("paid".equals(normStatus)) {
                p.setPaidAt(Instant.now().toString());
            }

            Payment saved = paymentRepository.save(p);

            // Vincular con la cuota del cronograma si hay installmentIndex y contractId
            if ("paid".equals(normStatus)
                    && p.getContractId() != null
                    && p.getInstallmentIndex() != null) {
                contractService.markInstallmentPaid(
                    p.getContractId(),
                    p.getInstallmentIndex(),
                    p.getPaymentId(),
                    txHash != null ? txHash : p.getTxHash(),
                    network != null ? network : p.getNetwork()
                );
            }

            return saved;
        });
    }

    private String generateUniquePaymentId() {
        Random rnd = new Random();
        for (int i = 0; i < MAX_ID_RETRIES; i++) {
            String id = "PAY-" + String.format("%04d", rnd.nextInt(9000) + 1000);
            if (!paymentRepository.existsByPaymentId(id)) return id;
        }
        return "PAY-" + (System.currentTimeMillis() % 100000);
    }

    /**
     * Elimina un pago pendiente o fallido.
     * Los pagos confirmados on-chain (txHash != null, status=paid) son inmutables.
     */
    public void deleteByPaymentId(String paymentId) {
        paymentRepository.findByPaymentId(paymentId).ifPresent(p -> {
            if ("paid".equals(p.getStatus()) && p.getTxHash() != null && !p.getTxHash().isBlank()) {
                throw new IllegalStateException(
                    "Este pago ya fue confirmado on-chain (tx: " + p.getTxHash() + "). " +
                    "Las transacciones registradas en blockchain son inmutables y no pueden eliminarse.");
            }
            paymentRepository.delete(p);
        });
    }
}
