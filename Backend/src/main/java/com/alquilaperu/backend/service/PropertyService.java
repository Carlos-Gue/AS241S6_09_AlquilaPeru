package com.alquilaperu.backend.service;

import com.alquilaperu.backend.model.Property;
import com.alquilaperu.backend.repository.ContractRepository;
import com.alquilaperu.backend.repository.PaymentRepository;
import com.alquilaperu.backend.repository.PropertyRepository;
import com.alquilaperu.backend.repository.StoredFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional
public class PropertyService {

    private final PropertyRepository propertyRepository;
    private final ContractRepository contractRepository;
    private final PaymentRepository paymentRepository;
    private final StoredFileRepository storedFileRepository;

    private static final int MAX_ID_RETRIES = 10;

    public List<Property> getByWallet(String walletAddress) {
        if (walletAddress == null || walletAddress.isBlank()) return List.of();
        // Case-insensitive + escapar metacaracteres regex (anti inyección NoSQL)
        return propertyRepository.findByWalletAddress(
            java.util.regex.Pattern.quote(walletAddress.trim().toLowerCase()));
    }

    /**
     * Guarda la propiedad:
     *   - Genera propertyId único (AP-####) si no viene
     *   - Normaliza wallet a minúsculas
     *   - Sincroniza images ↔ image para compatibilidad
     */
    public Property save(Property property) {
        // Normalizar wallet
        if (property.getWalletAddress() != null) {
            property.setWalletAddress(property.getWalletAddress().toLowerCase());
        }

        // Generar ID único en backend
        if (property.getPropertyId() == null || property.getPropertyId().isBlank()) {
            property.setPropertyId(generateUniquePropertyId());
        }

        // Estado por defecto
        if (property.getStatus() == null || property.getStatus().isBlank()) {
            property.setStatus("available");
        }

        // Sincronizar images ↔ image (compatibilidad)
        if (property.getImages() == null) {
            property.setImages(new ArrayList<>());
        }
        if (!property.getImages().isEmpty() && property.getImage() == null) {
            String first = property.getImages().get(0);
            // Solo sincronizar si es una URL (registro legacy) no un fileId
            if (first.startsWith("http")) property.setImage(first);
        } else if (property.getImages().isEmpty() && property.getImage() != null) {
            property.getImages().add(property.getImage());
        }

        if (property.getFeatures() == null) {
            property.setFeatures(new Property.PropertyFeatures());
        }
        if (property.getAmenities() == null) {
            property.setAmenities(new ArrayList<>());
        }

        return propertyRepository.save(property);
    }

    /**
     * Actualiza precio, modalidad y/o estado de una propiedad.
     * Si la propiedad tiene un contrato activo, bloquea cambios de estado y modalidad.
     */
    public Optional<Property> update(String propertyId, Double priceUsd, Double salePriceUsd,
                                     String modalidad, String status) {
        return propertyRepository.findByPropertyId(propertyId).map(p -> {
            boolean hasActiveContract = !contractRepository.findActiveByProperty(propertyId).isEmpty();

            if (priceUsd != null && priceUsd > 0) {
                p.setPriceUsd(priceUsd);
                p.setPrice(priceUsd + " USDC" + ("Alquiler".equals(p.getModalidad()) ? " / mes" : ""));
            }
            if (salePriceUsd != null && salePriceUsd >= 0) {
                p.setSalePriceUsd(salePriceUsd);
            }

            if (modalidad != null && !modalidad.isBlank()) {
                if (hasActiveContract) {
                    throw new IllegalStateException(
                        "No se puede cambiar la modalidad: la propiedad tiene un contrato activo."
                    );
                }
                p.setModalidad(modalidad);
            }

            if (status != null && !status.isBlank()) {
                // rented y sold los asigna el sistema
                if ("rented".equals(status) || "sold".equals(status)) {
                    throw new IllegalArgumentException(
                        "Los estados 'Alquilado' y 'Vendido' los asigna el sistema automáticamente."
                    );
                }
                if (hasActiveContract) {
                    throw new IllegalStateException(
                        "No se puede cambiar el estado manualmente: la propiedad tiene un contrato activo."
                    );
                }
                p.setStatus(status);
            }

            return propertyRepository.save(p);
        });
    }

    /**
     * Cambia el estado de una propiedad aplicando las MISMAS guardas que update()
     * (no permite rented/sold manual, bloquea si hay contrato activo).
     */
    public Optional<Property> updateStatus(String propertyId, String newStatus) {
        if (newStatus == null || newStatus.isBlank()) {
            throw new IllegalArgumentException("El campo 'status' es obligatorio.");
        }
        return update(propertyId, null, null, null, newStatus);
    }

    public void deleteByPropertyId(String propertyId) {
        propertyRepository.findByPropertyId(propertyId).ifPresent(p -> {
            // Bloquear si tiene contratos activos o pendientes
            if (!contractRepository.findActiveByProperty(propertyId).isEmpty()) {
                throw new IllegalStateException(
                    "No se puede eliminar la propiedad " + propertyId +
                    ": tiene contratos activos o pendientes. Cancela los contratos primero.");
            }
            // Bloquear si tiene pagos vinculados
            if (!paymentRepository.findByProperty(propertyId).isEmpty()) {
                throw new IllegalStateException(
                    "No se puede eliminar la propiedad " + propertyId +
                    ": tiene pagos registrados. Elimina o reasigna los pagos primero.");
            }
            // Borrar imágenes propias almacenadas en stored_files (fileIds, no URLs http)
            if (p.getImages() != null) {
                for (String img : p.getImages()) {
                    if (img != null && !img.startsWith("http")) {
                        try { storedFileRepository.deleteById(img); } catch (Exception ignored) {}
                    }
                }
            }
            propertyRepository.deleteById(p.getId());
        });
    }

    private String generateUniquePropertyId() {
        Random rnd = new Random();
        for (int i = 0; i < MAX_ID_RETRIES; i++) {
            String id = "AP-" + String.format("%04d", rnd.nextInt(9000) + 1000);
            if (!propertyRepository.existsByPropertyId(id)) return id;
        }
        return "AP-" + (System.currentTimeMillis() % 100000);
    }
}
