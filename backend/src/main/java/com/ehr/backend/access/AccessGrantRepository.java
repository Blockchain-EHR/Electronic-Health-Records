package com.ehr.backend.access;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccessGrantRepository
        extends JpaRepository<AccessGrant, UUID> {

    Optional<AccessGrant> findByPatient_IdAndDoctor_Id(
            UUID patientId,
            UUID doctorUserId
    );

    List<AccessGrant>
    findAllByPatient_IdAndActiveTrueOrderByGrantedAtDesc(
            UUID patientId
    );

    List<AccessGrant>
    findAllByDoctor_IdAndActiveTrueOrderByGrantedAtDesc(
            UUID doctorUserId
    );

    boolean existsByPatient_IdAndDoctor_IdAndActiveTrue(
            UUID patientId,
            UUID doctorUserId
    );
}