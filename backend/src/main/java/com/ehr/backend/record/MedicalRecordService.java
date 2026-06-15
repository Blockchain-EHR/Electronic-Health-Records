package com.ehr.backend.record;

import com.ehr.backend.audit.AuditAction;
import com.ehr.backend.audit.AuditLogService;
import com.ehr.backend.hash.FileHashService;
import com.ehr.backend.patient.Patient;
import com.ehr.backend.patient.PatientRepository;
import com.ehr.backend.record.MedicalRecordStorageService.StoredMedicalRecordFile;
import com.ehr.backend.record.dto.MedicalRecordResponse;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final MedicalRecordStorageService storageService;
    private final FileHashService fileHashService;
    private final AuditLogService auditLogService;

    public MedicalRecordService(
        MedicalRecordRepository medicalRecordRepository,
        PatientRepository patientRepository,
        UserRepository userRepository,
        MedicalRecordStorageService storageService,
        FileHashService fileHashService,
        AuditLogService auditLogService
    ) {
        this.medicalRecordRepository = medicalRecordRepository;
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.fileHashService = fileHashService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public MedicalRecordResponse createMedicalRecord(
        String doctorEmail,
        UUID patientId,
        RecordType recordType,
        MultipartFile file
    ) {
        if (doctorEmail == null || doctorEmail.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Authenticated doctor could not be determined"
            );
        }

        if (patientId == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Patient ID is required"
            );
        }

        if (recordType == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Record type is required"
            );
        }

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Uploaded file cannot be empty"
            );
        }

        User doctor = userRepository
            .findByEmailIgnoreCase(doctorEmail)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user could not be found"
                )
            );

        if (doctor.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only doctors can upload medical records"
            );
        }

        Patient patient = patientRepository
            .findById(patientId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Patient could not be found"
                )
            );

        StoredMedicalRecordFile storedFile =
            storageService.store(patientId, file);

        try {
            String recordHash =
                "0x"
                    + fileHashService.calculateSha256(
                        storedFile.absolutePath()
                    );

            if (
                medicalRecordRepository.existsByRecordHash(
                    recordHash
                )
            ) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This file has already been uploaded"
                );
            }

            MedicalRecord medicalRecord =
                MedicalRecord.builder()
                    .patient(patient)
                    .doctor(doctor)
                    .fileName(
                        storedFile.originalFileName()
                    )
                    .storagePath(
                        storedFile.storagePath()
                    )
                    .recordType(recordType)
                    .recordHash(recordHash)
                    .blockchainStatus(
                        BlockchainStatus.NOT_SUBMITTED
                    )
                    .build();

            MedicalRecord savedRecord =
                medicalRecordRepository.saveAndFlush(
                    medicalRecord
                );

            auditLogService.log(
                doctor,
                AuditAction.RECORD_UPLOADED,
                patient,
                savedRecord,
                null,
                savedRecord.getTransactionHash(),
                "Medical record uploaded: "
                    + savedRecord.getFileName()
            );

            return toResponse(savedRecord);
        } catch (RuntimeException exception) {
            storageService.delete(storedFile);
            throw exception;
        }
    }

    private MedicalRecordResponse toResponse(
        MedicalRecord medicalRecord
    ) {
        return new MedicalRecordResponse(
            medicalRecord.getId(),
            medicalRecord.getPatient().getId(),
            medicalRecord.getDoctor().getId(),
            medicalRecord.getDoctor().getFullName(),
            medicalRecord.getFileName(),
            medicalRecord.getRecordType(),
            medicalRecord.getRecordHash(),
            medicalRecord.getTransactionHash(),
            medicalRecord.getBlockchainStatus(),
            medicalRecord.getCreatedAt()
        );
    }
}