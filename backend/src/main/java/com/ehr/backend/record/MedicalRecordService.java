package com.ehr.backend.record;

import com.ehr.backend.blockchain
        .BlockchainDataEncoder;
import com.ehr.backend.blockchain
        .BlockchainRegistryClient;
import com.ehr.backend.blockchain.contract
        .MedicalRecordRegistryContract.RecordVerification;
import com.ehr.backend.hash.FileHashService;
import com.ehr.backend.patient.Patient;
import com.ehr.backend.patient.PatientRepository;
import com.ehr.backend.record
        .MedicalRecordStorageService.StoredMedicalRecordFile;
import com.ehr.backend.record.dto
        .MedicalRecordResponse;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.crypto.WalletUtils;
import org.web3j.utils.Numeric;

import java.util.UUID;

@Service
public class MedicalRecordService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    MedicalRecordService.class
            );

    private final MedicalRecordRepository
            medicalRecordRepository;

    private final PatientRepository patientRepository;

    private final UserRepository userRepository;

    private final MedicalRecordStorageService
            storageService;

    private final FileHashService fileHashService;

    private final ObjectProvider<BlockchainRegistryClient>
            blockchainRegistryClientProvider;

    public MedicalRecordService(
            MedicalRecordRepository medicalRecordRepository,
            PatientRepository patientRepository,
            UserRepository userRepository,
            MedicalRecordStorageService storageService,
            FileHashService fileHashService,
            ObjectProvider<BlockchainRegistryClient>
                    blockchainRegistryClientProvider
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
        this.blockchainRegistryClientProvider =
                blockchainRegistryClientProvider;
    }

    public MedicalRecordResponse createMedicalRecord(
            String doctorEmail,
            UUID patientId,
            RecordType recordType,
            MultipartFile file
    ) {
        validateRequest(
                doctorEmail,
                patientId,
                recordType,
                file
        );

        User doctor = userRepository
                .findByEmailIgnoreCase(doctorEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Authenticated user "
                                        + "could not be found"
                        )
                );

        if (doctor.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only doctors can upload "
                            + "medical records"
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

        BlockchainRegistryClient blockchainClient =
                blockchainRegistryClientProvider
                        .getIfAvailable();

        String doctorWalletAddress = null;

        if (blockchainClient != null) {
            doctorWalletAddress =
                    requireDoctorWalletAddress(doctor);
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
                            + fileHashService
                            .calculateSha256(
                                    storedFile.absolutePath()
                            );

            if (medicalRecordRepository
                    .existsByRecordHash(recordHash)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This file has already "
                                + "been uploaded"
                );
            }

            MedicalRecord medicalRecord =
                    MedicalRecord.builder()
                            .patient(patient)
                            .doctor(doctor)
                            .fileName(
                                    storedFile
                                            .originalFileName()
                            )
                            .storagePath(
                                    storedFile.storagePath()
                            )
                            .recordType(recordType)
                            .recordHash(recordHash)
                            .blockchainStatus(
                                    BlockchainStatus
                                            .NOT_SUBMITTED
                            )
                            .build();

            savedRecord =
                    medicalRecordRepository
                            .saveAndFlush(
                                    medicalRecord
                            );
        } catch (RuntimeException exception) {
            storageService.delete(storedFile);
            throw exception;
        }

        if (blockchainClient == null) {
            return toResponse(savedRecord);
        }

        return submitToBlockchain(
                savedRecord,
                patientId,
                recordType,
                doctorWalletAddress,
                blockchainClient
        );
    }

    private MedicalRecordResponse submitToBlockchain(
            MedicalRecord medicalRecord,
            UUID patientId,
            RecordType recordType,
            String doctorWalletAddress,
            BlockchainRegistryClient blockchainClient
    ) {
        medicalRecord.setBlockchainStatus(
                BlockchainStatus.PENDING
        );

        MedicalRecord pendingRecord =
                medicalRecordRepository.saveAndFlush(
                        medicalRecord
                );

        try {
            byte[] encodedPatientId =
                    BlockchainDataEncoder.patientId(
                            patientId
                    );

            byte[] encodedRecordHash =
                    BlockchainDataEncoder.recordHash(
                            pendingRecord.getRecordHash()
                    );

            byte[] encodedRecordType =
                    BlockchainDataEncoder.recordType(
                            recordType
                    );

            String transactionHash =
                    blockchainClient.addRecord(
                            encodedPatientId,
                            encodedRecordHash,
                            encodedRecordType,
                            doctorWalletAddress
                    );

            pendingRecord.setTransactionHash(
                    transactionHash
            );

            RecordVerification verification =
                    blockchainClient.verifyRecord(
                            encodedPatientId,
                            encodedRecordHash
                    );

            validateBlockchainVerification(
                    verification,
                    doctorWalletAddress
            );

            pendingRecord.setBlockchainStatus(
                    BlockchainStatus.CONFIRMED
            );
        } catch (RuntimeException exception) {
            pendingRecord.setBlockchainStatus(
                    BlockchainStatus.FAILED
            );

            log.error(
                    "Blockchain submission failed "
                            + "for medical record {}: {}",
                    pendingRecord.getId(),
                    exception.getMessage(),
                    exception
            );
        }

        MedicalRecord finalRecord =
                medicalRecordRepository.saveAndFlush(
                        pendingRecord
                );

        return toResponse(finalRecord);
    }

    private void validateBlockchainVerification(
            RecordVerification verification,
            String expectedDoctorWallet
    ) {
        if (verification == null) {
            throw new IllegalStateException(
                    "Blockchain record verification "
                            + "returned no result"
            );
        }

        if (!verification.exists()) {
            throw new IllegalStateException(
                    "Record transaction was mined, "
                            + "but the record was not found "
                            + "on blockchain"
            );
        }

        if (!verification.valid()) {
            throw new IllegalStateException(
                    "Record exists on blockchain, "
                            + "but it is not valid"
            );
        }

        if (verification.timestamp() == null
                || verification.timestamp().signum() <= 0) {
            throw new IllegalStateException(
                    "Blockchain record timestamp "
                            + "is invalid"
            );
        }

        String uploadedBy =
                verification.uploadedBy();

        if (uploadedBy == null
                || !uploadedBy.equalsIgnoreCase(
                        expectedDoctorWallet
                )) {
            throw new IllegalStateException(
                    "Blockchain record uploader "
                            + "does not match the doctor wallet"
            );
        }
    }

    private String requireDoctorWalletAddress(
            User doctor
    ) {
        String walletAddress =
                doctor.getWalletAddress();

        if (walletAddress == null
                || walletAddress.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Doctor does not have "
                            + "a wallet address"
            );
        }

        String normalizedWallet =
                Numeric.prependHexPrefix(
                        Numeric.cleanHexPrefix(
                                walletAddress.trim()
                        )
                );

        if (!WalletUtils.isValidAddress(
                normalizedWallet
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Doctor wallet address is invalid"
            );
        }

        return normalizedWallet;
    }

    private void validateRequest(
            String doctorEmail,
            UUID patientId,
            RecordType recordType,
            MultipartFile file
    ) {
        if (doctorEmail == null
                || doctorEmail.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated doctor "
                            + "could not be determined"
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
}