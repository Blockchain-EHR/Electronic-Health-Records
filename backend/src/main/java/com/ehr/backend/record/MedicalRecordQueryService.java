package com.ehr.backend.record;

import com.ehr.backend.audit.AuditAction;
import com.ehr.backend.audit.AuditLogService;
import com.ehr.backend.blockchain.MedicalRecordBlockchainReadService;
import com.ehr.backend.blockchain.MedicalRecordBlockchainReadService.BlockchainVerification;
import com.ehr.backend.hash.FileHashService;
import com.ehr.backend.patient.Patient;
import com.ehr.backend.patient.PatientRepository;
import com.ehr.backend.record.MedicalRecordStorageService.StoredMedicalRecordResource;
import com.ehr.backend.record.dto.MedicalRecordResponse;
import com.ehr.backend.record.dto.MedicalRecordVerificationResponse;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class MedicalRecordQueryService {

    private final MedicalRecordRepository
        medicalRecordRepository;

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;

    private final MedicalRecordStorageService
        storageService;

    private final FileHashService fileHashService;

    private final MedicalRecordBlockchainReadService
        blockchainReadService;

    private final AuditLogService auditLogService;

    public MedicalRecordQueryService(
        MedicalRecordRepository medicalRecordRepository,
        PatientRepository patientRepository,
        UserRepository userRepository,
        MedicalRecordStorageService storageService,
        FileHashService fileHashService,
        MedicalRecordBlockchainReadService
            blockchainReadService,
        AuditLogService auditLogService
    ) {
        this.medicalRecordRepository =
            medicalRecordRepository;
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.storageService = storageService;
        this.fileHashService = fileHashService;
        this.blockchainReadService =
            blockchainReadService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<MedicalRecordResponse> listOwnRecords(
        String authenticatedEmail
    ) {
        User authenticatedUser =
            getAuthenticatedUser(authenticatedEmail);

        if (
            authenticatedUser.getRole()
                != Role.PATIENT
        ) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only patients can list their own records"
            );
        }

        Patient patient = getPatientByUser(
            authenticatedUser
        );

        return medicalRecordRepository
            .findAllByPatient_IdOrderByCreatedAtDesc(
                patient.getId()
            )
            .stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<MedicalRecordResponse>
    listPatientRecordsForDoctor(
        String authenticatedEmail,
        UUID patientId
    ) {
        User doctor = getAuthenticatedUser(
            authenticatedEmail
        );

        if (doctor.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only doctors can use this endpoint"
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

        ensureDoctorHasAccess(
            doctor,
            patient
        );

        return medicalRecordRepository
            .findAllByPatient_IdOrderByCreatedAtDesc(
                patient.getId()
            )
            .stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    public MedicalRecordResponse getRecord(
        String authenticatedEmail,
        UUID recordId
    ) {
        User authenticatedUser =
            getAuthenticatedUser(authenticatedEmail);

        MedicalRecord medicalRecord =
            getMedicalRecord(recordId);

        ensureCanAccess(
            authenticatedUser,
            medicalRecord.getPatient()
        );

        auditLogService.log(
            authenticatedUser,
            AuditAction.RECORD_VIEWED,
            medicalRecord.getPatient(),
            medicalRecord,
            null,
            null,
            "Medical record details viewed"
        );

        return toResponse(medicalRecord);
    }

    @Transactional
    public MedicalRecordDownload prepareDownload(
        String authenticatedEmail,
        UUID recordId
    ) {
        User authenticatedUser =
            getAuthenticatedUser(authenticatedEmail);

        MedicalRecord medicalRecord =
            getMedicalRecord(recordId);

        ensureCanAccess(
            authenticatedUser,
            medicalRecord.getPatient()
        );

        StoredMedicalRecordResource storedResource =
            storageService.load(
                medicalRecord.getStoragePath(),
                medicalRecord.getFileName()
            );

        String recalculatedHash =
            calculateStoredFileHash(
                storedResource
            );

        if (
            !hashesMatch(
                medicalRecord.getRecordHash(),
                recalculatedHash
            )
        ) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Medical record file integrity check failed"
            );
        }

        auditLogService.log(
            authenticatedUser,
            AuditAction.RECORD_DOWNLOADED,
            medicalRecord.getPatient(),
            medicalRecord,
            null,
            null,
            "Medical record downloaded after "
                + "successful integrity check"
        );

        return new MedicalRecordDownload(
            storedResource.resource(),
            medicalRecord.getFileName(),
            storedResource.mediaType(),
            storedResource.contentLength()
        );
    }

    @Transactional
    public MedicalRecordVerificationResponse
    verifyRecord(
        String authenticatedEmail,
        UUID recordId
    ) {
        User authenticatedUser =
            getAuthenticatedUser(authenticatedEmail);

        MedicalRecord medicalRecord =
            getMedicalRecord(recordId);

        ensureCanAccess(
            authenticatedUser,
            medicalRecord.getPatient()
        );

        StoredMedicalRecordResource storedResource =
            storageService.load(
                medicalRecord.getStoragePath(),
                medicalRecord.getFileName()
            );

        String recalculatedHash =
            calculateStoredFileHash(
                storedResource
            );

        boolean fileIntegrityValid =
            hashesMatch(
                medicalRecord.getRecordHash(),
                recalculatedHash
            );

        BlockchainVerification
            blockchainVerification =
                blockchainReadService.verifyRecord(
                    medicalRecord
                        .getPatient()
                        .getId(),
                    medicalRecord.getRecordHash()
                );

        String doctorWalletAddress =
            medicalRecord
                .getDoctor()
                .getWalletAddress();

        boolean uploaderMatchesDoctor =
            doctorWalletAddress != null
                && !doctorWalletAddress.isBlank()
                && blockchainVerification
                    .uploadedBy() != null
                && doctorWalletAddress
                    .equalsIgnoreCase(
                        blockchainVerification
                            .uploadedBy()
                    );

        boolean fullyVerified =
            fileIntegrityValid
                && blockchainVerification.exists()
                && blockchainVerification.valid()
                && uploaderMatchesDoctor;

        MedicalRecordVerificationResponse response =
            new MedicalRecordVerificationResponse(
                medicalRecord.getId(),
                medicalRecord.getRecordHash(),
                recalculatedHash,
                fileIntegrityValid,
                blockchainVerification.exists(),
                blockchainVerification.valid(),
                blockchainVerification.timestamp(),
                blockchainVerification.uploadedBy(),
                uploaderMatchesDoctor,
                fullyVerified
            );

        auditLogService.log(
            authenticatedUser,
            AuditAction.RECORD_VERIFIED,
            medicalRecord.getPatient(),
            medicalRecord,
            null,
            medicalRecord.getTransactionHash(),
            "Medical record verification completed. "
                + "fullyVerified="
                + fullyVerified
        );

        return response;
    }

    private MedicalRecord getMedicalRecord(
        UUID recordId
    ) {
        if (recordId == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Medical record ID is required"
            );
        }

        return medicalRecordRepository
            .findById(recordId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Medical record could not be found"
                )
            );
    }

    private User getAuthenticatedUser(
        String email
    ) {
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

    private Patient getPatientByUser(User user) {
        return patientRepository
            .findByUserId(user.getId())
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Patient profile could not be found"
                )
            );
    }

    private void ensureCanAccess(
        User authenticatedUser,
        Patient recordPatient
    ) {
        if (
            authenticatedUser.getRole()
                == Role.PATIENT
        ) {
            Patient authenticatedPatient =
                getPatientByUser(
                    authenticatedUser
                );

            if (
                !authenticatedPatient
                    .getId()
                    .equals(
                        recordPatient.getId()
                    )
            ) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access another "
                        + "patient's records"
                );
            }

            return;
        }

        if (
            authenticatedUser.getRole()
                == Role.DOCTOR
        ) {
            ensureDoctorHasAccess(
                authenticatedUser,
                recordPatient
            );

            return;
        }

        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "You are not authorized to access "
                + "medical records"
        );
    }

    private void ensureDoctorHasAccess(
        User doctor,
        Patient patient
    ) {
        String doctorWalletAddress =
            doctor.getWalletAddress();

        if (
            doctorWalletAddress == null
                || doctorWalletAddress.isBlank()
        ) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Doctor wallet address is not configured"
            );
        }

        boolean hasAccess =
            blockchainReadService.hasAccess(
                patient.getId(),
                doctorWalletAddress
            );

        if (!hasAccess) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "The patient has not granted "
                    + "access to this doctor"
            );
        }
    }

    private String calculateStoredFileHash(
        StoredMedicalRecordResource
            storedResource
    ) {
        return "0x"
            + fileHashService.calculateSha256(
                storedResource.absolutePath()
            );
    }

    private boolean hashesMatch(
        String expectedHash,
        String actualHash
    ) {
        if (
            expectedHash == null
                || actualHash == null
        ) {
            return false;
        }

        return normalizeHash(expectedHash)
            .equals(
                normalizeHash(actualHash)
            );
    }

    private String normalizeHash(String hash) {
        String normalized = hash
            .trim()
            .toLowerCase(Locale.ROOT);

        return normalized.startsWith("0x")
            ? normalized
            : "0x" + normalized;
    }

    private MedicalRecordResponse toResponse(
        MedicalRecord medicalRecord
    ) {
        return new MedicalRecordResponse(
            medicalRecord.getId(),
            medicalRecord.getPatient().getId(),
            medicalRecord.getDoctor().getId(),
            medicalRecord
                .getDoctor()
                .getFullName(),
            medicalRecord.getFileName(),
            medicalRecord.getRecordType(),
            medicalRecord.getRecordHash(),
            medicalRecord.getTransactionHash(),
            medicalRecord.getBlockchainStatus(),
            medicalRecord.getCreatedAt()
        );
    }

    public record MedicalRecordDownload(
        Resource resource,
        String fileName,
        MediaType mediaType,
        long contentLength
    ) {
    }
}