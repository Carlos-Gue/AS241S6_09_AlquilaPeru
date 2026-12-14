package com.alquilaperu.backend.controller;

import com.alquilaperu.backend.model.Property;
import com.alquilaperu.backend.service.PropertyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/properties")
@RequiredArgsConstructor
public class PropertyController {

    private final PropertyService propertyService;

    /**
     * GET /api/properties?wallet=0x...
     * Retorna todas las propiedades de una wallet.
     */
    @GetMapping
    public List<Property> getProperties(@RequestParam String wallet) {
        return propertyService.getByWallet(wallet);
    }

    /**
     * POST /api/properties
     * Crea una nueva propiedad.
     */
    @PostMapping
    public ResponseEntity<Property> createProperty(@Valid @RequestBody Property property) {
        Property saved = propertyService.save(property);
        return ResponseEntity.ok(saved);
    }

    /**
     * PATCH /api/properties/{propertyId}/status
     * Actualiza el estado de una propiedad (available / rented / sold / paused / etc.)
     * Body: { "status": "paused" }
     */
    @PatchMapping("/{propertyId}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable String propertyId,
            @RequestBody Map<String, String> body) {
        String newStatus = body.get("status");
        return propertyService.updateStatus(propertyId, newStatus)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * PATCH /api/properties/{propertyId}
     * Edita precio, modalidad y/o estado de una propiedad.
     * Body: { "priceUsd": 1200, "salePriceUsd": 95000, "modalidad": "Ambos", "status": "paused" }
     * Solo acepta los campos editables; código, título, dirección, imágenes son inmutables.
     */
    @PatchMapping("/{propertyId}")
    public ResponseEntity<?> updateProperty(
            @PathVariable String propertyId,
            @RequestBody Map<String, Object> body) {
        try {
            Double priceUsd    = body.get("priceUsd")    != null ? ((Number) body.get("priceUsd")).doubleValue()    : null;
            Double salePriceUsd= body.get("salePriceUsd")!= null ? ((Number) body.get("salePriceUsd")).doubleValue(): null;
            String modalidad   = (String) body.get("modalidad");
            String status      = (String) body.get("status");
            return propertyService.update(propertyId, priceUsd, salePriceUsd, modalidad, status)
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * DELETE /api/properties/{propertyId}
     * Elimina una propiedad y todas sus imágenes almacenadas.
     * Bloqueado si la propiedad tiene un contrato activo/pendiente.
     */
    @DeleteMapping("/{propertyId}")
    public ResponseEntity<?> deleteProperty(@PathVariable String propertyId) {
        try {
            propertyService.deleteByPropertyId(propertyId);
            return ResponseEntity.noContent().build();
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
