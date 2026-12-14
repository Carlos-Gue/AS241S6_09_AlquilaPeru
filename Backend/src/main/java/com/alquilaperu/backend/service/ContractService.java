package com.alquilaperu.backend.service;

import com.alquilaperu.backend.model.Contract;
import com.alquilaperu.backend.model.Contract.PartySignature;
import com.alquilaperu.backend.model.Contract.ScheduleEntry;
import com.alquilaperu.backend.model.Property;
import com.alquilaperu.backend.repository.ContractRepository;
import com.alquilaperu.backend.repository.PaymentRepository;
import com.alquilaperu.backend.repository.PropertyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.web3j.crypto.Keys;
import org.web3j.crypto.Sign;
import org.web3j.utils.Numeric;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional
public class ContractService {

    private final ContractRepository contractRepository;
    private final PropertyRepository propertyRepository;
    private final PaymentRepository paymentRepository;

    private static final int MAX_ID_RETRIES = 10;

    // ── Consultas ─────────────────────────────────────────────────────────────

    /**
     * Devuelve contratos donde la wallet es propietario O inquilino.
     * La wallet se normaliza a minúsculas para comparación case-insensitive.
     */
    public List<Contract> getByWallet(String walletAddress) {
        if (walletAddress == null || walletAddress.isBlank()) return List.of();
        // Case-insensitive + escapar metacaracteres regex (anti inyección NoSQL)
        return contractRepository.findByWalletAddressOrTenantWallet(
            java.util.regex.Pattern.quote(walletAddress.trim().toLowerCase()));
    }

    public Optional<Contract> findByContractId(String contractId) {
        return contractRepository.findByContractId(contractId);
    }

    // ── Creación ──────────────────────────────────────────────────────────────

    /**
     * Guarda un nuevo contrato:
     *   1. Genera contractId único (CTR-####) en backend
     *   2. Genera contractHash SHA-256 del mensaje canónico
     *   3. Genera cronograma de cuotas si es Alquiler
     *   4. Actualiza el estado de la propiedad (Alquilado / Vendido) en la misma operación
     *   5. Normaliza wallets a minúsculas
     */
    public Contract save(Contract contract) {
        // Normalizar wallets
        if (contract.getWalletAddress() != null) {
            contract.setWalletAddress(contract.getWalletAddress().toLowerCase());
        }
        if (contract.getTenantWallet() != null && !contract.getTenantWallet().isBlank()) {
            contract.setTenantWallet(contract.getTenantWallet().toLowerCase());
        }

        // Generar ID único
        if (contract.getContractId() == null || contract.getContractId().isBlank()) {
            contract.setContractId(generateUniqueContractId());
        }

        // Estado inicial
        if (contract.getStatus() == null || contract.getStatus().isBlank()) {
            contract.setStatus("PENDING_SIGNATURE");
        }

        // Cronograma de cuotas
        if ("Alquiler".equalsIgnoreCase(contract.getType())
                && contract.getAmountNum() != null && contract.getAmountNum() > 0
                && contract.getDueRaw() != null && !contract.getDueRaw().isBlank()) {
            contract.setPaymentSchedule(
                generateSchedule(contract.getDueRaw(), contract.getEndRaw(), contract.getAmountNum())
            );
        } else if ("Compraventa".equalsIgnoreCase(contract.getType())
                && contract.getAmountNum() != null && contract.getAmountNum() > 0
                && contract.getDueRaw() != null && !contract.getDueRaw().isBlank()) {
            // Para compraventa en cuotas, el frontend envía amountNum como cuota mensual
            if (contract.getEndRaw() != null && !contract.getEndRaw().isBlank()) {
                contract.setPaymentSchedule(
                    generateSchedule(contract.getDueRaw(), contract.getEndRaw(), contract.getAmountNum())
                );
            }
        }

        // Hash canónico SHA-256
        contract.setContractHash(generateContractHash(contract));

        // createdAt si no viene
        if (contract.getCreatedAt() == null || contract.getCreatedAt().isBlank()) {
            contract.setCreatedAt(Instant.now().toString());
        }

        Contract saved = contractRepository.save(contract);

        // Actualizar estado de la propiedad en la misma operación
        updatePropertyStatusFromContract(saved);

        return saved;
    }

    /**
     * Actualiza el estado del contrato (ej: ACTIVE, CANCELLED, TERMINATED).
     */
    public Optional<Contract> updateStatus(String contractId, String newStatus) {
        // Validar estado
        if (newStatus == null || newStatus.isBlank()) {
            throw new IllegalArgumentException("El campo 'status' es obligatorio.");
        }
        final String status = newStatus.trim();
        Set<String> allowed = Set.of(
            "PENDING_SIGNATURE", "PARTIALLY_SIGNED", "ACTIVE", "CANCELLED", "TERMINATED"
        );
        if (!allowed.contains(status)) {
            throw new IllegalArgumentException(
                "Estado inválido. Use: PENDING_SIGNATURE | PARTIALLY_SIGNED | ACTIVE | CANCELLED | TERMINATED.");
        }
        return contractRepository.findByContractId(contractId).map(c -> {
            String current = c.getStatus() == null ? "" : c.getStatus();
            // No reabrir contratos finalizados/cancelados
            if (("CANCELLED".equals(current) || "TERMINATED".equals(current))
                    && !status.equals(current)) {
                throw new IllegalStateException(
                    "No se puede reabrir un contrato " + current + ".");
            }
            // ACTIVE requiere ambas firmas EIP-191 (no se puede forzar sin firmar)
            if ("ACTIVE".equals(status)
                    && (c.getOwnerSignature() == null || c.getTenantSignature() == null)) {
                throw new IllegalStateException(
                    "No se puede poner ACTIVE sin ambas firmas (owner + tenant). Usa el endpoint de firma.");
            }
            c.setStatus(status);
            Contract saved = contractRepository.save(c);
            // Si se cancela/termina un alquiler, devolver la propiedad a Disponible
            if (("CANCELLED".equals(status) || "TERMINATED".equals(status))
                    && "Alquiler".equalsIgnoreCase(c.getType())) {
                propertyRepository.findByPropertyId(c.getProperty()).ifPresent(p -> {
                    p.setStatus("available");
                    propertyRepository.save(p);
                });
            }
            return saved;
        });
    }

    /**
     * Edita campos del contrato solo si ninguna parte ha firmado.
     */
    public Optional<Contract> update(String contractId, java.util.Map<String, Object> body) {
        return contractRepository.findByContractId(contractId).map(c -> {
            if (c.getOwnerSignature() != null || c.getTenantSignature() != null) {
                throw new IllegalStateException(
                    "No se puede editar: el contrato ya tiene firmas. Editar invalidaría las firmas existentes.");
            }
            if (body.containsKey("amount"))       c.setAmount((String) body.get("amount"));
            if (body.containsKey("amountNum") && body.get("amountNum") != null)
                c.setAmountNum(((Number) body.get("amountNum")).doubleValue());
            if (body.containsKey("depositAmount") && body.get("depositAmount") != null)
                c.setDepositAmount(((Number) body.get("depositAmount")).doubleValue());
            if (body.containsKey("end"))    c.setEnd((String) body.get("end"));
            if (body.containsKey("endRaw")) c.setEndRaw((String) body.get("endRaw"));
            if (body.containsKey("due"))    c.setDue((String) body.get("due"));
            if (body.containsKey("dueRaw")) c.setDueRaw((String) body.get("dueRaw"));
            // Regenerar cronograma si cambió el vencimiento
            if (body.containsKey("dueRaw") && "Alquiler".equalsIgnoreCase(c.getType())
                    && c.getAmountNum() != null && c.getAmountNum() > 0
                    && c.getDueRaw() != null && !c.getDueRaw().isBlank()) {
                c.setPaymentSchedule(generateSchedule(c.getDueRaw(), c.getEndRaw(), c.getAmountNum()));
            }
            // Recalcular hash canónico tras la edición (no se recalcula si hay firmas, pero
            // el contrato no se puede editar con firmas, así que aquí siempre es seguro)
            c.setContractHash(generateContractHash(c));
            return contractRepository.save(c);
        });
    }

    /**
     * Elimina el contrato si no tiene firmas ni pagos.
     * Si tiene firmas o está activo, lo cancela (CANCELLED) y libera la propiedad.
     */
    public void deleteOrCancel(String contractId) {
        contractRepository.findByContractId(contractId).ifPresent(c -> {
            boolean hasSigns   = c.getOwnerSignature() != null || c.getTenantSignature() != null;
            boolean isActive   = "ACTIVE".equals(c.getStatus()) || "PARTIALLY_SIGNED".equals(c.getStatus());
            // ¿Tiene pagos vinculados? Entonces no se elimina definitivamente; se cancela.
            boolean hasPayments = !paymentRepository.findByContractId(c.getContractId()).isEmpty();

            if (hasSigns || isActive || hasPayments) {
                // Cancelar en lugar de eliminar
                c.setStatus("CANCELLED");
                contractRepository.save(c);
                // Devolver propiedad a disponible si es alquiler
                if ("Alquiler".equalsIgnoreCase(c.getType())) {
                    propertyRepository.findByPropertyId(c.getProperty()).ifPresent(p -> {
                        p.setStatus("available");
                        propertyRepository.save(p);
                    });
                }
            } else {
                // Eliminar definitivamente
                contractRepository.delete(c);
                // Devolver propiedad a disponible
                if (c.getProperty() != null) {
                    propertyRepository.findByPropertyId(c.getProperty()).ifPresent(p -> {
                        p.setStatus("available");
                        propertyRepository.save(p);
                    });
                }
            }
        });
    }

    // ── Firma EIP-191 ─────────────────────────────────────────────────────────

    /**
     * Verifica y registra la firma de una de las partes.
     *
     * @param contractId  ID del contrato
     * @param part        "owner" o "tenant"
     * @param message     mensaje que se firmó (debe coincidir con el esperado)
     * @param signature   firma hex (resultado de personal_sign)
     * @param senderWallet wallet que hizo la solicitud
     * @return contrato actualizado
     */
    public Optional<Contract> sign(String contractId, String part,
                                   String message, String signature,
                                   String senderWallet) {
        return contractRepository.findByContractId(contractId).map(contract -> {
            String sender = senderWallet != null ? senderWallet.toLowerCase() : "";

            // Recuperar firmante via ecrecover
            String recoveredAddress;
            try {
                recoveredAddress = recoverSigner(message, signature);
            } catch (Exception e) {
                throw new IllegalArgumentException("Firma inválida: " + e.getMessage());
            }

            if ("owner".equalsIgnoreCase(part)) {
                String expectedWallet = contract.getWalletAddress();
                if (expectedWallet == null || !expectedWallet.equalsIgnoreCase(recoveredAddress)) {
                    throw new IllegalArgumentException(
                        "La wallet conectada (" + recoveredAddress + ") no coincide con " +
                        "la wallet del propietario registrada (" + expectedWallet + ")."
                    );
                }
                contract.setOwnerSignature(new PartySignature(
                    message, signature, recoveredAddress.toLowerCase(), Instant.now().toString()
                ));
            } else if ("tenant".equalsIgnoreCase(part)) {
                String expectedWallet = contract.getTenantWallet();
                if (expectedWallet == null || expectedWallet.isBlank()) {
                    // Si el inquilino no tenía wallet registrada, la registramos ahora
                    contract.setTenantWallet(recoveredAddress.toLowerCase());
                } else if (!expectedWallet.equalsIgnoreCase(recoveredAddress)) {
                    throw new IllegalArgumentException(
                        "La wallet conectada (" + recoveredAddress + ") no coincide con " +
                        "la wallet del inquilino registrada (" + expectedWallet + ")."
                    );
                }
                contract.setTenantSignature(new PartySignature(
                    message, signature, recoveredAddress.toLowerCase(), Instant.now().toString()
                ));
            } else {
                throw new IllegalArgumentException("Parte inválida: debe ser 'owner' o 'tenant'.");
            }

            // Actualizar estado según firmas
            boolean ownerSigned  = contract.getOwnerSignature()  != null;
            boolean tenantSigned = contract.getTenantSignature() != null;

            if (ownerSigned && tenantSigned) {
                contract.setStatus("ACTIVE");
            } else if (ownerSigned || tenantSigned) {
                contract.setStatus("PARTIALLY_SIGNED");
            }

            return contractRepository.save(contract);
        });
    }

    // ── Vinculación pago ↔ cuota ──────────────────────────────────────────────

    /**
     * Marca una cuota del cronograma como PAID y la vincula al paymentId.
     * Se llama desde PaymentService cuando se confirma un cobro.
     *
     * @param contractId       ID del contrato
     * @param installmentIndex índice 0-based de la cuota
     * @param paymentId        ID del Payment
     * @param txHash           hash on-chain del pago
     * @param network          nombre de la red
     */
    public void markInstallmentPaid(String contractId, int installmentIndex,
                                    String paymentId, String txHash, String network) {
        contractRepository.findByContractId(contractId).ifPresent(contract -> {
            List<ScheduleEntry> schedule = contract.getPaymentSchedule();
            if (schedule == null || installmentIndex < 0 || installmentIndex >= schedule.size()) return;

            ScheduleEntry entry = schedule.get(installmentIndex);
            entry.setStatus("PAID");
            entry.setPaymentId(paymentId);
            entry.setTxHash(txHash);
            entry.setNetwork(network);
            entry.setPaidAt(Instant.now().toString());

            contractRepository.save(contract);
        });
    }

    /**
     * Marca cuotas cuya fecha ya pasó como OVERDUE si siguen en PENDING.
     * Llamado al cargar contratos (lazy) o por tarea programada futura.
     */
    public Contract updateOverdueInstallments(Contract contract) {
        if (contract.getPaymentSchedule() == null) return contract;
        String today = LocalDate.now().toString(); // "YYYY-MM-DD"
        boolean changed = false;
        for (ScheduleEntry e : contract.getPaymentSchedule()) {
            if ("PENDING".equals(e.getStatus()) && e.getDueDateIso() != null
                    && e.getDueDateIso().compareTo(today) < 0) {
                e.setStatus("OVERDUE");
                changed = true;
            }
        }
        if (changed) return contractRepository.save(contract);
        return contract;
    }

    // ── Generación de cronograma ──────────────────────────────────────────────

    private List<ScheduleEntry> generateSchedule(String dueRaw, String endRaw, double monthlyAmount) {
        List<ScheduleEntry> schedule = new ArrayList<>();

        LocalDate firstDue;
        try {
            firstDue = LocalDate.parse(dueRaw); // "YYYY-MM-DD" sin desfase
        } catch (Exception e) {
            return schedule;
        }

        LocalDate endDate = null;
        if (endRaw != null && !endRaw.isBlank() && !"—".equals(endRaw)) {
            try { endDate = LocalDate.parse(endRaw); } catch (Exception ignored) {}
        }

        int maxInstallments = (endDate != null)
            ? (int) java.time.temporal.ChronoUnit.MONTHS.between(firstDue, endDate) + 1
            : 12;
        maxInstallments = Math.max(1, Math.min(maxInstallments, 120));

        DateTimeFormatter displayFmt = DateTimeFormatter.ofPattern(
            "dd MMM yyyy", new Locale("es", "PE")
        );

        for (int i = 0; i < maxInstallments; i++) {
            LocalDate dueDate = firstDue.plusMonths(i);
            ScheduleEntry entry = new ScheduleEntry();
            entry.setInstallment(i + 1);
            entry.setDueDate(dueDate.format(displayFmt));
            entry.setDueDateIso(dueDate.toString()); // "YYYY-MM-DD" para comparaciones
            entry.setAmount(monthlyAmount);
            entry.setStatus("PENDING");
            schedule.add(entry);
        }
        return schedule;
    }

    // ── Generación de IDs únicos ──────────────────────────────────────────────

    private String generateUniqueContractId() {
        Random rnd = new Random();
        for (int i = 0; i < MAX_ID_RETRIES; i++) {
            String id = "CTR-" + String.format("%04d", rnd.nextInt(9000) + 1000);
            if (!contractRepository.existsByContractId(id)) return id;
        }
        // Fallback con timestamp si todos colisionan
        return "CTR-" + (System.currentTimeMillis() % 100000);
    }

    // ── Hash canónico SHA-256 ─────────────────────────────────────────────────

    /**
     * Genera un SHA-256 sobre los campos inmutables del contrato.
     * Este hash NO es un txHash on-chain; es un fingerprint del acuerdo.
     */
    private String generateContractHash(Contract c) {
        String canonical = String.join("|",
            nvl(c.getContractId()),
            nvl(c.getProperty()),
            nvl(c.getWalletAddress()),
            nvl(c.getTenantWallet()),
            nvl(c.getType()),
            nvl(c.getStart()),
            nvl(c.getEnd()),
            nvl(c.getDueRaw()),
            String.valueOf(c.getAmountNum()),
            String.valueOf(c.getDepositAmount()),
            nvl(c.getPdfSha256()),
            nvl(c.getNetwork()),
            nvl(c.getCreatedAt())
        );
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(canonical.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    // ── EIP-191 ecrecover ─────────────────────────────────────────────────────

    /**
     * Recupera la dirección que firmó `message` con `personal_sign`.
     * El prefijo EIP-191 "\x19Ethereum Signed Message:\n{len}" lo añade MetaMask
     * antes de firmar. web3j's Sign.signedPrefixedMessageToKey ya maneja ese prefijo.
     *
     * Usamos la implementación manual con Keccak256 para máxima compatibilidad
     * con todas las versiones de web3j 4.x.
     */
    public String recoverSigner(String message, String signatureHex) throws Exception {
        byte[] msgBytes = message.getBytes(StandardCharsets.UTF_8);

        byte[] sigBytes = Numeric.hexStringToByteArray(signatureHex);
        if (sigBytes.length != 65) throw new IllegalArgumentException("Firma inválida: longitud incorrecta.");

        byte v = sigBytes[64];
        if (v < 27) v += 27;

        Sign.SignatureData sigData = new Sign.SignatureData(
            v,
            Arrays.copyOfRange(sigBytes, 0, 32),
            Arrays.copyOfRange(sigBytes, 32, 64)
        );

        // Sign.signedPrefixedMessageToKey añade el prefijo EIP-191 y recupera la clave pública
        BigInteger publicKey = Sign.signedPrefixedMessageToKey(msgBytes, sigData);
        return "0x" + Keys.getAddress(publicKey).toLowerCase();
    }

    // ── Actualizar propiedad al crear contrato ────────────────────────────────

    private void updatePropertyStatusFromContract(Contract contract) {
        if (contract.getProperty() == null) return;
        propertyRepository.findByPropertyId(contract.getProperty()).ifPresent(prop -> {
            if ("Alquiler".equalsIgnoreCase(contract.getType())) {
                prop.setStatus("rented");
            } else if ("Compraventa".equalsIgnoreCase(contract.getType())) {
                prop.setStatus("sold");
            }
            propertyRepository.save(prop);
        });
    }

    // ── Utilidades ────────────────────────────────────────────────────────────

    private String nvl(String s) { return s != null ? s : ""; }

    private byte[] concatenate(byte[] a, byte[] b) {
        byte[] result = new byte[a.length + b.length];
        System.arraycopy(a, 0, result, 0, a.length);
        System.arraycopy(b, 0, result, a.length, b.length);
        return result;
    }
}
