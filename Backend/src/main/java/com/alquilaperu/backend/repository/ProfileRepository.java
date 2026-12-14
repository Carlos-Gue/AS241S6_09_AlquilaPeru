package com.alquilaperu.backend.repository;

import com.alquilaperu.backend.model.Profile;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface ProfileRepository extends MongoRepository<Profile, String> {
    Optional<Profile> findByWalletAddress(String walletAddress);

    /** Búsqueda case-insensitive por wallet (compatibilidad checksum/minúsculas). */
    @org.springframework.data.mongodb.repository.Query(
        value = "{ walletAddress: ?0 }",
        collation = "{ 'locale': 'en', 'strength': 2 }")
    Optional<Profile> findByWalletAddressIgnoreCase(String walletAddress);
}
