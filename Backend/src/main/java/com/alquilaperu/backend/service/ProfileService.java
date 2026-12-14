package com.alquilaperu.backend.service;

import com.alquilaperu.backend.model.Profile;
import com.alquilaperu.backend.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@org.springframework.transaction.annotation.Transactional
public class ProfileService {

    private final ProfileRepository profileRepository;

    public Optional<Profile> getByWallet(String walletAddress) {
        if (walletAddress == null || walletAddress.isBlank()) return Optional.empty();
        return profileRepository.findByWalletAddressIgnoreCase(walletAddress.trim().toLowerCase());
    }

    /**
     * Crea o actualiza el perfil de una wallet.
     * Conserva isVerified del registro existente (solo el backend puede verificar).
     * Normaliza la wallet a minúsculas para evitar duplicados por checksum/casing.
     */
    public Profile upsert(String walletAddress, Profile incoming) {
        String wallet = walletAddress.trim().toLowerCase();
        Profile profile = profileRepository
                .findByWalletAddressIgnoreCase(wallet)
                .orElse(new Profile());

        profile.setWalletAddress(wallet);

        // Datos básicos
        profile.setName(incoming.getName());
        profile.setRole(incoming.getRole());
        profile.setBio(incoming.getBio());
        profile.setLocation(incoming.getLocation());
        profile.setEmail(incoming.getEmail());
        profile.setPhoneNumber(incoming.getPhoneNumber());

        // Identidad visual
        if (incoming.getAvatarUrl() != null) {
            profile.setAvatarUrl(incoming.getAvatarUrl());
        }

        // Redes sociales
        profile.setGithub(incoming.getGithub());
        profile.setLinkedin(incoming.getLinkedin());
        profile.setYoutube(incoming.getYoutube());
        profile.setWebsite(incoming.getWebsite());

        // Preferencias de notificaciones
        if (incoming.getNotifications() != null) {
            profile.setNotifications(incoming.getNotifications());
        }

        // isVerified no se modifica desde el cliente
        return profileRepository.save(profile);
    }
}
