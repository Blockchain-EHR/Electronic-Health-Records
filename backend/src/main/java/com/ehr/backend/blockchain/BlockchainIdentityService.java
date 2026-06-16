package com.ehr.backend.blockchain;

import com.ehr.backend.blockchain.dto.BlockchainAccessResponse;
import com.ehr.backend.blockchain.dto.BlockchainIdentityResponse;
import com.ehr.backend.patient.Patient;
import com.ehr.backend.patient.PatientRepository;
import com.ehr.backend.user.Role;
import com.ehr.backend.user.User;
import com.ehr.backend.user.UserRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.crypto.WalletUtils;
import org.web3j.utils.Numeric;

import java.util.UUID;

@Service
@ConditionalOnProperty(
        prefix = "blockchain",
        name = "enabled",
        havingValue = "true"
)
public class BlockchainIdentityService {

    private final UserRepository userRepository;

    private final PatientRepository patientRepository;

    private final BlockchainRegistryClient registryClient;

    public BlockchainIdentityService(
            UserRepository userRepository,
            PatientRepository patientRepository,
            BlockchainRegistryClient registryClient
    ) {
        this.userRepository = userRepository;
        this.patientRepository = patientRepository;
        this.registryClient = registryClient;
    }

    public BlockchainIdentityResponse syncCurrentUser(
            String authenticatedEmail
    ) {
        User user = findUser(authenticatedEmail);

        String walletAddress = requireWalletAddress(user);

        if (user.getRole() == Role.DOCTOR) {
            return syncDoctor(
                    user,
                    walletAddress
            );
        }

        if (user.getRole() == Role.PATIENT) {
            return syncPatient(
                    user,
                    walletAddress
            );
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only doctors and patients can be "
                        + "registered through this endpoint"
        );
    }

    public BlockchainAccessResponse grantDoctorAccess(
            String authenticatedEmail,
            UUID doctorUserId
    ) {
        User patientUser = findUser(
                authenticatedEmail
        );

        if (patientUser.getRole() != Role.PATIENT) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only patients can grant access"
            );
        }

        Patient patient = patientRepository
                .findByUserId(patientUser.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Patient profile could not be found"
                        )
                );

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

        String patientWallet =
                requireWalletAddress(patientUser);

        String doctorWallet =
                requireWalletAddress(doctor);

        boolean patientRegistered =
                blockchainCall(
                        () -> registryClient.isPatient(
                                patientWallet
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
                                doctorWallet
                        )
                );

        if (!doctorRegistered) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Doctor is not registered on blockchain. "
                            + "The doctor must call the identity "
                            + "sync endpoint first."
            );
        }

        byte[] blockchainPatientId =
                BlockchainDataEncoder.patientId(
                        patient.getId()
                );

        boolean alreadyGranted =
                blockchainCall(
                        () -> registryClient.hasAccess(
                                blockchainPatientId,
                                doctorWallet
                        )
                );

        if (alreadyGranted) {
            return new BlockchainAccessResponse(
                    patient.getId(),
                    doctor.getId(),
                    doctorWallet,
                    true,
                    null
            );
        }

        String transactionHash =
                blockchainCall(
                        () -> registryClient.grantAccess(
                                blockchainPatientId,
                                doctorWallet
                        )
                );

        return new BlockchainAccessResponse(
                patient.getId(),
                doctor.getId(),
                doctorWallet,
                false,
                transactionHash
        );
    }

    private BlockchainIdentityResponse syncDoctor(
            User doctor,
            String walletAddress
    ) {
        boolean alreadyRegistered =
                blockchainCall(
                        () -> registryClient.isDoctor(
                                walletAddress
                        )
                );

        if (alreadyRegistered) {
            return new BlockchainIdentityResponse(
                    doctor.getId(),
                    doctor.getRole(),
                    walletAddress,
                    null,
                    true,
                    null
            );
        }

        String transactionHash =
                blockchainCall(
                        () -> registryClient.registerDoctor(
                                walletAddress
                        )
                );

        return new BlockchainIdentityResponse(
                doctor.getId(),
                doctor.getRole(),
                walletAddress,
                null,
                false,
                transactionHash
        );
    }

    private BlockchainIdentityResponse syncPatient(
            User patientUser,
            String walletAddress
    ) {
        Patient patient = patientRepository
                .findByUserId(patientUser.getId())
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Patient profile could not be found"
                        )
                );

        boolean alreadyRegistered =
                blockchainCall(
                        () -> registryClient.isPatient(
                                walletAddress
                        )
                );

        String blockchainPatientId =
                BlockchainDataEncoder.patientIdHex(
                        patient.getId()
                );

        if (alreadyRegistered) {
            return new BlockchainIdentityResponse(
                    patientUser.getId(),
                    patientUser.getRole(),
                    walletAddress,
                    blockchainPatientId,
                    true,
                    null
            );
        }

        String transactionHash =
                blockchainCall(
                        () -> registryClient.registerPatient(
                                BlockchainDataEncoder.patientId(
                                        patient.getId()
                                ),
                                walletAddress
                        )
                );

        return new BlockchainIdentityResponse(
                patientUser.getId(),
                patientUser.getRole(),
                walletAddress,
                blockchainPatientId,
                false,
                transactionHash
        );
    }

    private User findUser(
            String authenticatedEmail
    ) {
        if (authenticatedEmail == null
                || authenticatedEmail.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user could not be determined"
            );
        }

        return userRepository
                .findByEmailIgnoreCase(
                        authenticatedEmail
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Authenticated user could not be found"
                        )
                );
    }

    private String requireWalletAddress(
            User user
    ) {
        String walletAddress =
                user.getWalletAddress();

        if (walletAddress == null
                || walletAddress.isBlank()) {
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

        if (!WalletUtils.isValidAddress(
                normalizedWallet
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User wallet address is invalid"
            );
        }

        return normalizedWallet;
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