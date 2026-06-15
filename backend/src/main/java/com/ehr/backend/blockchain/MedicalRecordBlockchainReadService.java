package com.ehr.backend.blockchain;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.web3j.abi.FunctionEncoder;
import org.web3j.abi.FunctionReturnDecoder;
import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.crypto.Hash;
import org.web3j.crypto.WalletUtils;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.request.Transaction;
import org.web3j.protocol.core.methods.response.EthCall;
import org.web3j.protocol.http.HttpService;
import org.web3j.utils.Numeric;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class MedicalRecordBlockchainReadService {

    private static final String CONTRACT_RESOURCE =
        "contracts/MedicalRecordRegistry.json";

    private static final String ZERO_ADDRESS =
        "0x0000000000000000000000000000000000000000";

    private final boolean blockchainEnabled;
    private final Web3j web3j;
    private final JsonMapper jsonMapper;

    private volatile String contractAddress;

    public MedicalRecordBlockchainReadService(
        @Value("${blockchain.enabled:false}")
        boolean blockchainEnabled,

        @Value(
            "${blockchain.rpc-url:http://127.0.0.1:8545}"
        )
        String rpcUrl,

        JsonMapper jsonMapper
    ) {
        this.blockchainEnabled = blockchainEnabled;
        this.web3j = Web3j.build(new HttpService(rpcUrl));
        this.jsonMapper = jsonMapper;
    }

    public boolean hasAccess(
        UUID patientId,
        String doctorWalletAddress
    ) {
        ensureBlockchainEnabled();
        validateWalletAddress(doctorWalletAddress);

        Function function = new Function(
            "hasAccess",
            List.of(
                new Bytes32(createPatientKey(patientId)),
                new Address(doctorWalletAddress)
            ),
            List.of(
                new TypeReference<Bool>() {
                }
            )
        );

        List<Type> result = executeCall(function);

        if (result.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Blockchain hasAccess response was empty"
            );
        }

        return ((Bool) result.get(0)).getValue();
    }

    public BlockchainVerification verifyRecord(
        UUID patientId,
        String recordHash
    ) {
        ensureBlockchainEnabled();

        Function function = new Function(
            "verifyRecord",
            List.of(
                new Bytes32(createPatientKey(patientId)),
                new Bytes32(parseRecordHash(recordHash))
            ),
            List.of(
                new TypeReference<Bool>() {
                },
                new TypeReference<Bool>() {
                },
                new TypeReference<Uint256>() {
                },
                new TypeReference<Address>() {
                }
            )
        );

        List<Type> result = executeCall(function);

        if (result.size() != 4) {
            throw new ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "Blockchain verifyRecord response is invalid"
            );
        }

        boolean exists =
            ((Bool) result.get(0)).getValue();

        boolean valid =
            ((Bool) result.get(1)).getValue();

        BigInteger timestampValue =
            ((Uint256) result.get(2)).getValue();

        String uploadedBy =
            ((Address) result.get(3)).getValue();

        Instant timestamp = timestampValue.signum() > 0
            ? Instant.ofEpochSecond(timestampValue.longValue())
            : null;

        return new BlockchainVerification(
            exists,
            valid,
            timestamp,
            uploadedBy
        );
    }

    private List<Type> executeCall(Function function) {
        String encodedFunction =
            FunctionEncoder.encode(function);

        Transaction transaction =
            Transaction.createEthCallTransaction(
                ZERO_ADDRESS,
                resolveContractAddress(),
                encodedFunction
            );

        try {
            EthCall response = web3j
                .ethCall(
                    transaction,
                    DefaultBlockParameterName.LATEST
                )
                .send();

            if (response.hasError()) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Blockchain call failed: "
                        + response.getError().getMessage()
                );
            }

            String responseValue = response.getValue();

            if (
                responseValue == null
                    || responseValue.isBlank()
                    || "0x".equalsIgnoreCase(responseValue)
            ) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Blockchain call returned an empty response"
                );
            }

            return FunctionReturnDecoder.decode(
                responseValue,
                function.getOutputParameters()
            );
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Blockchain node could not be reached",
                exception
            );
        }
    }

    private byte[] createPatientKey(UUID patientId) {
        if (patientId == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Patient ID is required"
            );
        }

        /*
         * ethers.id(patientId.toString()) ile aynı işlemdir:
         * keccak256(UTF-8 patient UUID)
         */
        String patientKey = Hash.sha3String(
            patientId.toString()
        );

        byte[] patientKeyBytes =
            Numeric.hexStringToByteArray(patientKey);

        if (patientKeyBytes.length != 32) {
            throw new IllegalStateException(
                "Patient blockchain key must be 32 bytes"
            );
        }

        return patientKeyBytes;
    }

    private byte[] parseRecordHash(String recordHash) {
        if (
            recordHash == null
                || !recordHash.matches(
                    "^0x[0-9a-fA-F]{64}$"
                )
        ) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Medical record hash is not a valid bytes32 value"
            );
        }

        byte[] hashBytes =
            Numeric.hexStringToByteArray(recordHash);

        if (hashBytes.length != 32) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Medical record hash must be 32 bytes"
            );
        }

        return hashBytes;
    }

    private void validateWalletAddress(
        String walletAddress
    ) {
        if (
            walletAddress == null
                || walletAddress.isBlank()
                || !WalletUtils.isValidAddress(walletAddress)
        ) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Doctor wallet address is missing or invalid"
            );
        }
    }

    private void ensureBlockchainEnabled() {
        if (!blockchainEnabled) {
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Blockchain integration is disabled"
            );
        }
    }

    private String resolveContractAddress() {
        String currentAddress = contractAddress;

        if (currentAddress != null) {
            return currentAddress;
        }

        synchronized (this) {
            if (contractAddress != null) {
                return contractAddress;
            }

            ClassPathResource resource =
                new ClassPathResource(CONTRACT_RESOURCE);

            try (InputStream inputStream =
                     resource.getInputStream()) {

                JsonNode contractJson =
                    jsonMapper.readTree(inputStream);

                String loadedAddress = contractJson
                    .path("contractAddress")
                    .asText();

                if (
                    loadedAddress == null
                        || loadedAddress.isBlank()
                        || !WalletUtils.isValidAddress(
                            loadedAddress
                        )
                ) {
                    throw new ResponseStatusException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Blockchain contract address is missing or invalid"
                    );
                }

                contractAddress = loadedAddress;

                return loadedAddress;
            } catch (ResponseStatusException exception) {
                throw exception;
            } catch (IOException exception) {
                throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "MedicalRecordRegistry contract file "
                        + "could not be loaded",
                    exception
                );
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        web3j.shutdown();
    }

    public record BlockchainVerification(
        boolean exists,
        boolean valid,
        Instant timestamp,
        String uploadedBy
    ) {
    }
}