package com.alquilaperu.backend.repository;

import com.alquilaperu.backend.model.StoredFile;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface StoredFileRepository extends MongoRepository<StoredFile, String> {
    Optional<StoredFile> findBySha256(String sha256);
}
