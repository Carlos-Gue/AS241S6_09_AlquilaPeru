package com.alquilaperu.backend.controller;

import com.alquilaperu.backend.model.Profile;
import com.alquilaperu.backend.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/profiles")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    /**
     * GET /api/profiles/{walletAddress}
     * Retorna el perfil de la wallet indicada.
     */
    @GetMapping("/{walletAddress}")
    public ResponseEntity<Profile> getProfile(@PathVariable String walletAddress) {
        return profileService.getByWallet(walletAddress)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * PUT /api/profiles/{walletAddress}
     * Crea o actualiza el perfil de la wallet.
     */
    @PutMapping("/{walletAddress}")
    public ResponseEntity<Profile> upsertProfile(
            @PathVariable String walletAddress,
            @Valid @RequestBody Profile profile) {
        Profile saved = profileService.upsert(walletAddress, profile);
        return ResponseEntity.ok(saved);
    }
}
