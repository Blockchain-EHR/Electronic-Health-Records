package com.ehr.backend.audit;

import com.ehr.backend.audit.dto.AuditLogResponse;
import com.ehr.backend.patient.Patient;
import com.ehr.backend.patient.PatientRepository;
import com.ehr.backend.record.MedicalRecord;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final PatientRepository patientRepository;

    public AuditLogService(
        AuditLogRepository auditLogRepository,
        UserRepository userRepository,
        PatientRepository patientRepository
    ) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
    }

    @Transactional
    public void log(
        User actor,
        AuditAction action,
        Patient patient,
        MedicalRecord medicalRecord,
        User targetUser,
        String transactionHash,
        String details
    ) {
        if (actor == null) {
            throw new IllegalArgumentException(
                "Audit actor cannot be null"
            );
        }

        if (action == null) {
            throw new IllegalArgumentException(
                "Audit action cannot be null"
            );
        }

        AuditLog auditLog = AuditLog.builder()
            .actor(actor)
            .action(action)
            .patient(patient)
            .medicalRecord(medicalRecord)
            .targetUser(targetUser)
            .transactionHash(transactionHash)
            .details(details)
            .build();

        auditLogRepository.save(auditLog);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getMyAuditLogs(
        String authenticatedEmail
    ) {
        User user = getAuthenticatedUser(
            authenticatedEmail
        );

        List<AuditLog> auditLogs;

        if (user.getRole() == Role.PATIENT) {
            Patient patient = patientRepository
                .findByUserId(user.getId())
                .orElseThrow(() ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Patient profile could not be found"
                    )
                );

            auditLogs = auditLogRepository
                .findAllByPatient_IdOrderByCreatedAtDesc(
                    patient.getId()
                );
        } else if (user.getRole() == Role.DOCTOR) {
            auditLogs = auditLogRepository
                .findAllByActor_IdOrTargetUser_IdOrderByCreatedAtDesc(
                    user.getId(),
                    user.getId()
                );
        } else if (user.getRole() == Role.ADMIN) {
            auditLogs = auditLogRepository
                .findAllByOrderByCreatedAtDesc();
        } else {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not authorized to view audit logs"
            );
        }

        return auditLogs
            .stream()
            .map(this::toResponse)
            .toList();
    }

    private User getAuthenticatedUser(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Authenticated user could not be determined"
            );
        }

        return userRepository
            .findByEmailIgnoreCase(email)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user could not be found"
                )
            );
    }

    private AuditLogResponse toResponse(
        AuditLog auditLog
    ) {
        User actor = auditLog.getActor();
        Patient patient = auditLog.getPatient();
        MedicalRecord medicalRecord =
            auditLog.getMedicalRecord();
        User targetUser = auditLog.getTargetUser();

        return new AuditLogResponse(
            auditLog.getId(),
            auditLog.getAction(),

            actor.getId(),
            actor.getFullName(),
            actor.getEmail(),
            actor.getRole(),

            patient == null
                ? null
                : patient.getId(),

            medicalRecord == null
                ? null
                : medicalRecord.getId(),

            targetUser == null
                ? null
                : targetUser.getId(),

            targetUser == null
                ? null
                : targetUser.getFullName(),

            auditLog.getTransactionHash(),
            auditLog.getDetails(),
            auditLog.getCreatedAt()
        );
    }
}