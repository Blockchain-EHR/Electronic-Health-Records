package com.ehr.backend.access;

import com.ehr.backend.access.dto.AccessGrantOperationResponse;
import com.ehr.backend.access.dto.AccessGrantResponse;
import com.ehr.backend.audit.AuditAction;
import com.ehr.backend.audit.AuditLogService;
import com.ehr.backend.blockchain.BlockchainDataEncoder;
import com.ehr.backend.blockchain.BlockchainRegistryClient;
import com.ehr.backend.patient.Patient;
import com.ehr.backend.patient.PatientRepository;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.crypto.WalletUtils;
import org.web3j.utils.Numeric;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@ConditionalOnProperty(
    prefix = "blockchain",
    name = "enabled",
    havingValue = "true"
)
public class AccessGrantService {

    private final AccessGrantRepository accessGrantRepository;
    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final BlockchainRegistryClient registryClient;
    private final AuditLogService auditLogService;

    public AccessGrantService(
        AccessGrantRepository accessGrantRepository,
        UserRepository userRepository,
        PatientRepository patientRepository,
        BlockchainRegistryClient registryClient,
        AuditLogService auditLogService
    ) {
        this.accessGrantRepository =
            accessGrantRepository;
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.registryClient = registryClient;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AccessGrantOperationResponse grantAccess(
        String authenticatedEmail,
        UUID doctorUserId
    ) {
        Patient patient = getCurrentPatient(
            authenticatedEmail
        );

        User patientUser = patient.getUser();
        User doctor = getDoctor(doctorUserId);

        String patientWallet =
            requireWalletAddress(patientUser);

        String doctorWallet =
            requireWalletAddress(doctor);

        ensureBlockchainIdentities(
            patientWallet,
            doctorWallet
        );

        byte[] blockchainPatientId =
            BlockchainDataEncoder.patientId(
                patient.getId()
            );

        boolean alreadyGrantedOnBlockchain =
            blockchainCall(() ->
                registryClient.hasAccess(
                    blockchainPatientId,
                    doctorWallet
                )
            );

        AccessGrant accessGrant =
            findOrCreateAccessGrant(
                patient,
                doctor
            );

        if (alreadyGrantedOnBlockchain) {
            boolean localStateChanged =
                !accessGrant.isActive();

            accessGrant.setActive(true);

            if (accessGrant.getGrantedAt() == null) {
                accessGrant.setGrantedAt(
                    LocalDateTime.now()
                );
            }

            accessGrant.setRevokedAt(null);
            accessGrant.setRevokeTransactionHash(null);

            AccessGrant savedGrant =
                accessGrantRepository.saveAndFlush(
                    accessGrant
                );

            if (localStateChanged) {
                auditLogService.log(
                    patientUser,
                    AuditAction.ACCESS_GRANTED,
                    patient,
                    null,
                    doctor,
                    null,
                    "Existing blockchain access was "
                        + "synchronized with the database"
                );
            }

            return new AccessGrantOperationResponse(
                "GRANT",
                true,
                null,
                toResponse(savedGrant)
            );
        }

        String transactionHash =
            blockchainCall(() ->
                registryClient.grantAccess(
                    blockchainPatientId,
                    doctorWallet
                )
            );

        accessGrant.setActive(true);
        accessGrant.setGrantTransactionHash(
            transactionHash
        );
        accessGrant.setRevokeTransactionHash(null);
        accessGrant.setGrantedAt(
            LocalDateTime.now()
        );
        accessGrant.setRevokedAt(null);

        AccessGrant savedGrant =
            accessGrantRepository.saveAndFlush(
                accessGrant
            );

        auditLogService.log(
            patientUser,
            AuditAction.ACCESS_GRANTED,
            patient,
            null,
            doctor,
            transactionHash,
            "Patient granted medical record "
                + "access to doctor"
        );

        return new AccessGrantOperationResponse(
            "GRANT",
            false,
            transactionHash,
            toResponse(savedGrant)
        );
    }

    @Transactional
    public AccessGrantOperationResponse revokeAccess(
        String authenticatedEmail,
        UUID doctorUserId
    ) {
        Patient patient = getCurrentPatient(
            authenticatedEmail
        );

        User patientUser = patient.getUser();
        User doctor = getDoctor(doctorUserId);

        String doctorWallet =
            requireWalletAddress(doctor);

        byte[] blockchainPatientId =
            BlockchainDataEncoder.patientId(
                patient.getId()
            );

        boolean currentlyGrantedOnBlockchain =
            blockchainCall(() ->
                registryClient.hasAccess(
                    blockchainPatientId,
                    doctorWallet
                )
            );

        AccessGrant accessGrant =
            findOrCreateAccessGrant(
                patient,
                doctor
            );

        if (!currentlyGrantedOnBlockchain) {
            boolean localStateChanged =
                accessGrant.isActive();

            accessGrant.setActive(false);

            if (
                localStateChanged
                    && accessGrant.getRevokedAt() == null
            ) {
                accessGrant.setRevokedAt(
                    LocalDateTime.now()
                );
            }

            AccessGrant savedGrant =
                accessGrantRepository.saveAndFlush(
                    accessGrant
                );

            if (localStateChanged) {
                auditLogService.log(
                    patientUser,
                    AuditAction.ACCESS_REVOKED,
                    patient,
                    null,
                    doctor,
                    null,
                    "Revoked blockchain access was "
                        + "synchronized with the database"
                );
            }

            return new AccessGrantOperationResponse(
                "REVOKE",
                true,
                null,
                toResponse(savedGrant)
            );
        }

        String transactionHash =
            blockchainCall(() ->
                registryClient.revokeAccess(
                    blockchainPatientId,
                    doctorWallet
                )
            );

        accessGrant.setActive(false);
        accessGrant.setRevokeTransactionHash(
            transactionHash
        );
        accessGrant.setRevokedAt(
            LocalDateTime.now()
        );

        AccessGrant savedGrant =
            accessGrantRepository.saveAndFlush(
                accessGrant
            );

        auditLogService.log(
            patientUser,
            AuditAction.ACCESS_REVOKED,
            patient,
            null,
            doctor,
            transactionHash,
            "Patient revoked doctor's medical "
                + "record access"
        );

        return new AccessGrantOperationResponse(
            "REVOKE",
            false,
            transactionHash,
            toResponse(savedGrant)
        );
    }

    @Transactional(readOnly = true)
    public List<AccessGrantResponse>
    getGrantedDoctors(
        String authenticatedEmail
    ) {
        Patient patient = getCurrentPatient(
            authenticatedEmail
        );

        return accessGrantRepository
            .findAllByPatient_IdAndActiveTrueOrderByGrantedAtDesc(
                patient.getId()
            )
            .stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<AccessGrantResponse>
    getAccessiblePatients(
        String authenticatedEmail
    ) {
        User doctor = getAuthenticatedUser(
            authenticatedEmail
        );

        if (doctor.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only doctors can list accessible patients"
            );
        }

        return accessGrantRepository
            .findAllByDoctor_IdAndActiveTrueOrderByGrantedAtDesc(
                doctor.getId()
            )
            .stream()
            .map(this::toResponse)
            .toList();
    }

    private Patient getCurrentPatient(
        String authenticatedEmail
    ) {
        User patientUser = getAuthenticatedUser(
            authenticatedEmail
        );

        if (patientUser.getRole() != Role.PATIENT) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only patients can manage doctor access"
            );
        }

        return patientRepository
            .findByUserId(patientUser.getId())
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Patient profile could not be found"
                )
            );
    }

    private User getDoctor(UUID doctorUserId) {
        if (doctorUserId == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Doctor user ID is required"
            );
        }

        User doctor = userRepository
            .findById(doctorUserId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Doctor could not be found"
                )
            );

        if (doctor.getRole() != Role.DOCTOR) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Selected user is not a doctor"
            );
        }

        return doctor;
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

    private void ensureBlockchainIdentities(
        String patientWallet,
        String doctorWallet
    ) {
        boolean patientRegistered =
            blockchainCall(() ->
                registryClient.isPatient(patientWallet)
            );

        if (!patientRegistered) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Patient is not registered on blockchain. "
                    + "Call the identity sync endpoint first."
            );
        }

        boolean doctorRegistered =
            blockchainCall(() ->
                registryClient.isDoctor(doctorWallet)
            );

        if (!doctorRegistered) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Doctor is not registered on blockchain. "
                    + "The doctor must call the identity "
                    + "sync endpoint first."
            );
        }
    }

    private AccessGrant findOrCreateAccessGrant(
        Patient patient,
        User doctor
    ) {
        return accessGrantRepository
            .findByPatient_IdAndDoctor_Id(
                patient.getId(),
                doctor.getId()
            )
            .orElseGet(() ->
                AccessGrant.builder()
                    .patient(patient)
                    .doctor(doctor)
                    .active(false)
                    .build()
            );
    }

    private String requireWalletAddress(User user) {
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

        String normalizedWallet =
            Numeric.prependHexPrefix(
                Numeric.cleanHexPrefix(
                    walletAddress.trim()
                )
            );

        if (
            !WalletUtils.isValidAddress(
                normalizedWallet
            )
        ) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "User wallet address is invalid"
            );
        }

        return normalizedWallet;
    }

    private AccessGrantResponse toResponse(
        AccessGrant accessGrant
    ) {
        Patient patient = accessGrant.getPatient();
        User doctor = accessGrant.getDoctor();

        return new AccessGrantResponse(
            accessGrant.getId(),

            patient.getId(),
            patient.getUser().getFullName(),

            doctor.getId(),
            doctor.getFullName(),
            doctor.getWalletAddress(),

            accessGrant.isActive(),

            accessGrant.getGrantTransactionHash(),
            accessGrant.getRevokeTransactionHash(),

            accessGrant.getGrantedAt(),
            accessGrant.getRevokedAt()
        );
    }

    private <T> T blockchainCall(
        BlockchainSupplier<T> supplier
    ) {
        try {
            return supplier.get();
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                exception.getMessage(),
                exception
            );
        }
    }

    @FunctionalInterface
    private interface BlockchainSupplier<T> {

        T get();
    }
}