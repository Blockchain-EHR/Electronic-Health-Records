package com.ehr.backend.record;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MedicalRecordRepository
        extends JpaRepository<MedicalRecord, UUID> {

    List<MedicalRecord>
    findAllByPatient_IdOrderByCreatedAtDesc(UUID patientId);

    Optional<MedicalRecord> findByRecordHash(String recordHash);

    boolean existsByRecordHash(String recordHash);
}