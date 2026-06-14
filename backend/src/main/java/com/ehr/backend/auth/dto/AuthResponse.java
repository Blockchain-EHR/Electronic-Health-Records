package com.ehr.backend.auth.dto;

import com.ehr.backend.user.Role;

import java.util.UUID;

public record AuthResponse(
        String token,
        String tokenType,
        UUID userId,
        String fullName,
        String email,
        Role role
) {
}