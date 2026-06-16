package com.ehr.backend.patient.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record PatientResponse(
        UUID patientId,
        UUID userId,
        String fullName,
        String email,
        String walletAddress,
        LocalDate birthDate,
        String bloodType,
        LocalDateTime createdAt
) {
}