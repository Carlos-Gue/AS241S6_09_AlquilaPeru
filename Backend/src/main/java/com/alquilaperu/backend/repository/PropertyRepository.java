package com.alquilaperu.backend.repository;

import com.alquilaperu.backend.model.Property;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PropertyRepository extends MongoRepository<Property, String> {

    /**
     * Por wallet del propietario, case-insensitive.
     * Cubre documentos con wallet en checksum o en minúsculas.
     */
    @Query("{ walletAddress: { $regex: ?0, $options: 'i' } }")
    List<Property> findByWalletAddress(String walletAddress);

    Optional<Property> findByPropertyId(String propertyId);

    boolean existsByPropertyId(String propertyId);
}
