package com.alquilaperu.backend.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "profile")
public class Profile {

    @Id
    private String id;

    /** Dirección de wallet — identificador único del usuario */
    @Indexed(unique = true)
    private String walletAddress;

    // ── Datos básicos ──────────────────────────────────────────────────────
    private String name;
    private String role;
    private String bio;
    private String location;
    private String email;
    private String phoneNumber;

    // ── Identidad visual ──────────────────────────────────────────────────
    /** URL externa o hash IPFS del avatar del usuario */
    private String avatarUrl;

    // ── Redes sociales ────────────────────────────────────────────────────
    private String github;
    private String linkedin;
    private String youtube;
    private String website;

    // ── Verificación ──────────────────────────────────────────────────────
    private Boolean isVerified = false;

    // ── Preferencias de notificaciones ────────────────────────────────────
    private NotificationPreferences notifications = new NotificationPreferences();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NotificationPreferences {
        private Boolean email   = true;
        private Boolean onChain = true;
    }
}
