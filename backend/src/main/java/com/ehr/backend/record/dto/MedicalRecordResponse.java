package com.ehr.backend.record.dto;

import com.ehr.backend.record.BlockchainStatus;
import com.ehr.backend.record.RecordType;

import java.time.LocalDateTime;
import java.util.UUID;

public record MedicalRecordResponse(
        UUID id,
        UUID patientId,
        UUID doctorId,
        String doctorFullName,
        String fileName,
        RecordType recordType,
        String recordHash,
        String transactionHash,
        BlockchainStatus blockchainStatus,
        LocalDateTime createdAt
) {
}