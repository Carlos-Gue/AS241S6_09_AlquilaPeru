package com.alquilaperu.backend.repository;

import com.alquilaperu.backend.model.Payment;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends MongoRepository<Payment, String> {

    /** Solo propietario */
    List<Payment> findByWalletAddress(String walletAddress);

    /** Solo inquilino */
    List<Payment> findByTenantWallet(String tenantWallet);

    /**
     * Propietario O inquilino, case-insensitive.
     * Cubre documentos con wallet en checksum o en minúsculas.
     */
    @Query("{ $or: [ " +
           "{ walletAddress: { $regex: ?0, $options: 'i' } }, " +
           "{ tenantWallet:  { $regex: ?0, $options: 'i' } } " +
           "] }")
    List<Payment> findByWalletAddressOrTenantWallet(String wallet);

    Optional<Payment> findByPaymentId(String paymentId);

    boolean existsByPaymentId(String paymentId);

    List<Payment> findByContractId(String contractId);

    /** Pagos vinculados a una propiedad (por propertyId). */
    List<Payment> findByProperty(String property);

    /** Pagos por estado (ej. 'pending'). */
    List<Payment> findByStatus(String status);
}
