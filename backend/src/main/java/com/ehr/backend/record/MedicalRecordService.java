package com.ehr.backend.record;

import com.ehr.backend.audit.AuditAction;
import com.ehr.backend.audit.AuditLogService;
import com.ehr.backend.blockchain.BlockchainDataEncoder;
import com.ehr.backend.blockchain.BlockchainRegistryClient;
import com.ehr.backend.blockchain.BlockchainRegistryClient.RecordVerification;
import com.ehr.backend.hash.FileHashService;
import com.ehr.backend.patient.Patient;
import com.ehr.backend.patient.PatientRepository;
import com.ehr.backend.record.MedicalRecordStorageService.StoredMedicalRecordFile;
import com.ehr.backend.record.dto.MedicalRecordResponse;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.crypto.WalletUtils;
import org.web3j.utils.Numeric;

import java.util.UUID;

@Service
public class MedicalRecordService {

    private final MedicalRecordRepository medicalRecordRepository;
    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final MedicalRecordStorageService storageService;
    private final FileHashService fileHashService;
    private final AuditLogService auditLogService;

    private final ObjectProvider<BlockchainRegistryClient>
            registryClientProvider;

    public MedicalRecordService(
            MedicalRecordRepository medicalRecordRepository,
            PatientRepository patientRepository,
            UserRepository userRepository,
            MedicalRecordStorageService storageService,
            FileHashService fileHashService,
            AuditLogService auditLogService,
            ObjectProvider<BlockchainRegistryClient>
                    registryClientProvider
    ) {
        this.medicalRecordRepository =
                medicalRecordRepository;

        this.patientRepository =
                patientRepository;

        this.userRepository =
                userRepository;

        this.storageService =
                storageService;

        this.fileHashService =
                fileHashService;

        this.auditLogService =
                auditLogService;

        this.registryClientProvider =
                registryClientProvider;
    }

    @Transactional
    public MedicalRecordResponse createMedicalRecord(
            String doctorEmail,
            UUID patientId,
            RecordType recordType,
            MultipartFile file
    ) {
        validateCreateRequest(
                doctorEmail,
                patientId,
                recordType,
                file
        );

        User doctor =
                getAuthenticatedDoctor(doctorEmail);

        Patient patient =
                getPatient(patientId);

        BlockchainRegistryClient registryClient =
                registryClientProvider.getIfAvailable();

        byte[] blockchainPatientId =
                BlockchainDataEncoder.patientId(
                        patient.getId()
                );

        final String doctorWalletAddress;

        if (registryClient != null) {
            User patientUser =
                    getPatientUser(patient);

            String patientWalletAddress =
                    requireWalletAddress(patientUser);

            doctorWalletAddress =
                    requireWalletAddress(doctor);

            ensureBlockchainUploadPermission(
                    registryClient,
                    blockchainPatientId,
                    patientWalletAddress,
                    doctorWalletAddress
            );
        } else {
            doctorWalletAddress = null;
        }

        StoredMedicalRecordFile storedFile =
                storageService.store(
                        patientId,
                        file
                );

        MedicalRecord savedRecord;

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

            savedRecord =
                    medicalRecordRepository.saveAndFlush(
                            medicalRecord
                    );
        } catch (RuntimeException exception) {
            storageService.delete(storedFile);
            throw exception;
        }

        /*
         * Blockchain devre dışıysa kayıt yalnızca yerel
         * veritabanında tutulur.
         */
        if (registryClient == null) {
            auditLogService.log(
                    doctor,
                    AuditAction.RECORD_UPLOADED,
                    patient,
                    savedRecord,
                    null,
                    null,
                    "Medical record uploaded locally. "
                            + "Blockchain submission is disabled."
            );

            return toResponse(savedRecord);
        }

        savedRecord.setBlockchainStatus(
                BlockchainStatus.PENDING
        );

        savedRecord =
                medicalRecordRepository.saveAndFlush(
                        savedRecord
                );

        try {
            byte[] blockchainRecordHash =
                    BlockchainDataEncoder.recordHash(
                            savedRecord.getRecordHash()
                    );

            byte[] blockchainRecordType =
                    BlockchainDataEncoder.recordType(
                            savedRecord.getRecordType()
                    );

            String transactionHash =
                    blockchainCall(
                            () -> registryClient.addRecord(
                                    blockchainPatientId,
                                    blockchainRecordHash,
                                    blockchainRecordType,
                                    doctorWalletAddress
                            )
                    );

            savedRecord.setTransactionHash(
                    transactionHash
            );

            savedRecord =
                    medicalRecordRepository.saveAndFlush(
                            savedRecord
                    );

            RecordVerification verification =
                    blockchainCall(
                            () -> registryClient.verifyRecord(
                                    blockchainPatientId,
                                    blockchainRecordHash
                            )
                    );

            validateBlockchainVerification(
                    verification,
                    doctorWalletAddress
            );

            savedRecord.setBlockchainStatus(
                    BlockchainStatus.CONFIRMED
            );

            savedRecord =
                    medicalRecordRepository.saveAndFlush(
                            savedRecord
                    );

            auditLogService.log(
                    doctor,
                    AuditAction.RECORD_UPLOADED,
                    patient,
                    savedRecord,
                    null,
                    transactionHash,
                    "Medical record uploaded and confirmed "
                            + "on blockchain: "
                            + savedRecord.getFileName()
            );

            return toResponse(savedRecord);
        } catch (RuntimeException exception) {
            savedRecord.setBlockchainStatus(
                    BlockchainStatus.FAILED
            );

            savedRecord =
                    medicalRecordRepository.saveAndFlush(
                            savedRecord
                    );

            auditLogService.log(
                    doctor,
                    AuditAction.RECORD_UPLOADED,
                    patient,
                    savedRecord,
                    null,
                    savedRecord.getTransactionHash(),
                    "Medical record was stored locally, "
                            + "but blockchain submission or "
                            + "verification failed: "
                            + safeExceptionMessage(exception)
            );

            if (exception instanceof ResponseStatusException) {
                throw exception;
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Medical record was stored locally, "
                            + "but blockchain submission failed",
                    exception
            );
        }
    }

    private void validateCreateRequest(
            String doctorEmail,
            UUID patientId,
            RecordType recordType,
            MultipartFile file
    ) {
        if (
                doctorEmail == null
                        || doctorEmail.isBlank()
        ) {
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
    }

    private User getAuthenticatedDoctor(
            String doctorEmail
    ) {
        User doctor =
                userRepository
                        .findByEmailIgnoreCase(doctorEmail)
                        .orElseThrow(
                                () -> new ResponseStatusException(
                                        HttpStatus.UNAUTHORIZED,
                                        "Authenticated user "
                                                + "could not be found"
                                )
                        );

        if (doctor.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only doctors can upload medical records"
            );
        }

        return doctor;
    }

    private Patient getPatient(
            UUID patientId
    ) {
        return patientRepository
                .findById(patientId)
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Patient could not be found"
                        )
                );
    }

    private User getPatientUser(
            Patient patient
    ) {
        if (
                patient.getUser() == null
                        || patient.getUser().getId() == null
        ) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Patient user account "
                            + "could not be determined"
            );
        }

        return userRepository
                .findById(patient.getUser().getId())
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.CONFLICT,
                                "Patient user account "
                                        + "could not be found"
                        )
                );
    }

    private void ensureBlockchainUploadPermission(
            BlockchainRegistryClient registryClient,
            byte[] blockchainPatientId,
            String patientWalletAddress,
            String doctorWalletAddress
    ) {
        boolean patientRegistered =
                blockchainCall(
                        () -> registryClient.isPatient(
                                patientWalletAddress
                        )
                );

        if (!patientRegistered) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Patient is not registered on blockchain. "
                            + "Call the identity sync endpoint first."
            );
        }

        boolean doctorRegistered =
                blockchainCall(
                        () -> registryClient.isDoctor(
                                doctorWalletAddress
                        )
                );

        if (!doctorRegistered) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Doctor is not registered on blockchain. "
                            + "Call the identity sync endpoint first."
            );
        }

        boolean doctorHasAccess =
                blockchainCall(
                        () -> registryClient.hasAccess(
                                blockchainPatientId,
                                doctorWalletAddress
                        )
                );

        if (!doctorHasAccess) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Doctor does not have access "
                            + "to this patient's medical records"
            );
        }
    }

    private void validateBlockchainVerification(
            RecordVerification verification,
            String expectedDoctorWalletAddress
    ) {
        if (verification == null) {
            throw new IllegalStateException(
                    "Blockchain verification returned no result"
            );
        }

        if (!verification.exists()) {
            throw new IllegalStateException(
                    "Medical record could not be found "
                            + "on blockchain after submission"
            );
        }

        if (!verification.valid()) {
            throw new IllegalStateException(
                    "Medical record is invalid on blockchain"
            );
        }

        if (
                verification.timestamp() == null
                        || verification.timestamp().signum() <= 0
        ) {
            throw new IllegalStateException(
                    "Blockchain record timestamp is invalid"
            );
        }

        if (
                !walletAddressesEqual(
                        expectedDoctorWalletAddress,
                        verification.uploadedBy()
                )
        ) {
            throw new IllegalStateException(
                    "Blockchain record uploader "
                            + "does not match "
                            + "the authenticated doctor"
            );
        }
    }

    private String requireWalletAddress(
            User user
    ) {
        String walletAddress =
                user.getWalletAddress();

        if (
                walletAddress == null
                        || walletAddress.isBlank()
        ) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User does not have a wallet address"
            );
        }

        String normalizedWalletAddress =
                Numeric.prependHexPrefix(
                        Numeric.cleanHexPrefix(
                                walletAddress.trim()
                        )
                );

        if (
                !WalletUtils.isValidAddress(
                        normalizedWalletAddress
                )
        ) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User wallet address is invalid"
            );
        }

        return normalizedWalletAddress;
    }

    private boolean walletAddressesEqual(
            String firstAddress,
            String secondAddress
    ) {
        if (
                firstAddress == null
                        || secondAddress == null
        ) {
            return false;
        }

        return Numeric.cleanHexPrefix(firstAddress)
                .equalsIgnoreCase(
                        Numeric.cleanHexPrefix(secondAddress)
                );
    }

    private <T> T blockchainCall(
            BlockchainSupplier<T> supplier
    ) {
        try {
            return supplier.get();
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    exception.getMessage(),
                    exception
            );
        }
    }

    private String safeExceptionMessage(
            RuntimeException exception
    ) {
        String message =
                exception.getMessage();

        if (
                message == null
                        || message.isBlank()
        ) {
            return exception
                    .getClass()
                    .getSimpleName();
        }

        return message;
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

    @FunctionalInterface
    private interface BlockchainSupplier<T> {

        T get();
    }
}