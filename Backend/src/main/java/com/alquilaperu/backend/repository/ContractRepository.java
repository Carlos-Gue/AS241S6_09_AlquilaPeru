package com.alquilaperu.backend.repository;

import com.alquilaperu.backend.model.Contract;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ContractRepository extends MongoRepository<Contract, String> {

    /** Solo por wallet del propietario — compatibilidad legada */
    List<Contract> findByWalletAddress(String walletAddress);

    /** Solo por wallet del inquilino */
    List<Contract> findByTenantWallet(String tenantWallet);

    /**
     * Por wallet del propietario O del inquilino, case-insensitive.
     * Los documentos existentes guardan la wallet en checksum (0xABc...),
     * los nuevos en minúsculas. El $regex /^<wallet>$/i cubre ambos.
     *
     * @param wallet  dirección con cualquier capitalización
     */
    @Query("{ $or: [ " +
           "{ walletAddress: { $regex: ?0, $options: 'i' } }, " +
           "{ tenantWallet:  { $regex: ?0, $options: 'i' } } " +
           "] }")
    List<Contract> findByWalletAddressOrTenantWallet(String wallet);

    Optional<Contract> findByContractId(String contractId);

    boolean existsByContractId(String contractId);

    /** Contratos activos de una propiedad (para bloquear edición de estado) */
    @Query("{ property: ?0, status: { $in: ['ACTIVE', 'PENDING_SIGNATURE', 'PARTIALLY_SIGNED'] } }")
    List<Contract> findActiveByProperty(String propertyId);
}
