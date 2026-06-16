package com.ehr.backend.blockchain;

import com.ehr.backend.blockchain.contract.MedicalRecordRegistryContract;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.web3j.abi.datatypes.Type;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.ContractGasProvider;

import java.math.BigInteger;
import java.util.List;

@Service
@ConditionalOnProperty(
        prefix = "blockchain",
        name = "enabled",
        havingValue = "true"
)
public class BlockchainRegistryClient {

    private final Web3j web3j;
    private final TransactionManager transactionManager;
    private final ContractGasProvider gasProvider;
    private final BlockchainStatusService statusService;

    public BlockchainRegistryClient(
            Web3j web3j,
            TransactionManager transactionManager,
            ContractGasProvider gasProvider,
            BlockchainStatusService statusService
    ) {
        this.web3j = web3j;
        this.transactionManager = transactionManager;
        this.gasProvider = gasProvider;
        this.statusService = statusService;
    }

    public boolean isDoctor(String walletAddress) {
        try {
            return contract()
                    .isDoctor(walletAddress)
                    .send();
        } catch (Exception exception) {
            throw operationFailed(
                    "isDoctor",
                    exception
            );
        }
    }

    public boolean isPatient(String walletAddress) {
        try {
            return contract()
                    .isPatient(walletAddress)
                    .send();
        } catch (Exception exception) {
            throw operationFailed(
                    "isPatient",
                    exception
            );
        }
    }

    public boolean hasAccess(
            byte[] patientId,
            String doctorWalletAddress
    ) {
        try {
            return contract()
                    .hasAccess(
                            patientId,
                            doctorWalletAddress
                    )
                    .send();
        } catch (Exception exception) {
            throw operationFailed(
                    "hasAccess",
                    exception
            );
        }
    }

    public synchronized String registerDoctor(
            String doctorWalletAddress
    ) {
        try {
            TransactionReceipt receipt = contract()
                    .registerDoctor(doctorWalletAddress)
                    .send();

            return transactionHash(
                    receipt,
                    "registerDoctor"
            );
        } catch (Exception exception) {
            throw operationFailed(
                    "registerDoctor",
                    exception
            );
        }
    }

    public synchronized String registerPatient(
            byte[] patientId,
            String patientWalletAddress
    ) {
        try {
            TransactionReceipt receipt = contract()
                    .registerPatient(
                            patientId,
                            patientWalletAddress
                    )
                    .send();

            return transactionHash(
                    receipt,
                    "registerPatient"
            );
        } catch (Exception exception) {
            throw operationFailed(
                    "registerPatient",
                    exception
            );
        }
    }

    public synchronized String grantAccess(
            byte[] patientId,
            String doctorWalletAddress
    ) {
        try {
            TransactionReceipt receipt = contract()
                    .grantAccess(
                            patientId,
                            doctorWalletAddress
                    )
                    .send();

            return transactionHash(
                    receipt,
                    "grantAccess"
            );
        } catch (Exception exception) {
            throw operationFailed(
                    "grantAccess",
                    exception
            );
        }
    }

    public synchronized String revokeAccess(
            byte[] patientId,
            String doctorWalletAddress
    ) {
        try {
            TransactionReceipt receipt = contract()
                    .revokeAccess(
                            patientId,
                            doctorWalletAddress
                    )
                    .send();

            return transactionHash(
                    receipt,
                    "revokeAccess"
            );
        } catch (Exception exception) {
            throw operationFailed(
                    "revokeAccess",
                    exception
            );
        }
    }

    public synchronized String addRecord(
            byte[] patientId,
            byte[] recordHash,
            byte[] recordType,
            String actualDoctorWalletAddress
    ) {
        try {
            TransactionReceipt receipt = contract()
                    .addRecord(
                            patientId,
                            recordHash,
                            recordType,
                            actualDoctorWalletAddress
                    )
                    .send();

            return transactionHash(
                    receipt,
                    "addRecord"
            );
        } catch (Exception exception) {
            throw operationFailed(
                    "addRecord",
                    exception
            );
        }
    }

    public RecordVerification verifyRecord(
            byte[] patientId,
            byte[] recordHash
    ) {
        try {
            List<Type> values = contract()
                    .verifyRecord(
                            patientId,
                            recordHash
                    )
                    .send();

            if (values == null || values.size() != 4) {
                throw new IllegalStateException(
                        "verifyRecord returned an unexpected result"
                );
            }

            boolean exists =
                    (Boolean) values.get(0).getValue();

            boolean valid =
                    (Boolean) values.get(1).getValue();

            BigInteger timestamp =
                    (BigInteger) values.get(2).getValue();

            String uploadedBy =
                    (String) values.get(3).getValue();

            return new RecordVerification(
                    exists,
                    valid,
                    timestamp,
                    uploadedBy
            );
        } catch (Exception exception) {
            throw operationFailed(
                    "verifyRecord",
                    exception
            );
        }
    }

    private MedicalRecordRegistryContract contract() {
        BlockchainStatusResponse status =
                statusService.getStatus();

        if (!status.ready()) {
            String reason = status.error() == null
                    ? "Blockchain is not ready"
                    : status.error();

            throw new IllegalStateException(reason);
        }

        if (
                status.contractAddress() == null
                        || status.contractAddress().isBlank()
        ) {
            throw new IllegalStateException(
                    "Contract address could not be determined"
            );
        }

        return MedicalRecordRegistryContract.load(
                status.contractAddress(),
                web3j,
                transactionManager,
                gasProvider
        );
    }

    private String transactionHash(
            TransactionReceipt receipt,
            String operation
    ) {
        if (receipt == null) {
            throw new IllegalStateException(
                    operation
                            + " did not return a transaction receipt"
            );
        }

        if (!receipt.isStatusOK()) {
            throw new IllegalStateException(
                    operation
                            + " transaction failed with status "
                            + receipt.getStatus()
            );
        }

        String transactionHash =
                receipt.getTransactionHash();

        if (
                transactionHash == null
                        || transactionHash.isBlank()
        ) {
            throw new IllegalStateException(
                    operation
                            + " did not return a transaction hash"
            );
        }

        return transactionHash;
    }

    private IllegalStateException operationFailed(
            String operation,
            Exception exception
    ) {
        String message = exception.getMessage();

        if (message == null || message.isBlank()) {
            message = exception
                    .getClass()
                    .getSimpleName();
        }

        return new IllegalStateException(
                "Blockchain operation "
                        + operation
                        + " failed: "
                        + message,
                exception
        );
    }

    public record RecordVerification(
            boolean exists,
            boolean valid,
            BigInteger timestamp,
            String uploadedBy
    ) {
    }
}