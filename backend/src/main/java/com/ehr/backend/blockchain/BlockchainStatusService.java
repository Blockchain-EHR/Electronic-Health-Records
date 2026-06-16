package com.ehr.backend.blockchain;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.web3j.crypto.WalletUtils;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.DefaultBlockParameterName;
import org.web3j.protocol.core.methods.response.EthChainId;
import org.web3j.protocol.core.methods.response.EthGetCode;
import org.web3j.protocol.core.methods.response.Web3ClientVersion;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class BlockchainStatusService {

    private static final String CONTRACT_METADATA_PATH =
            "contracts/MedicalRecordRegistry.json";

    private static final Pattern CONTRACT_ADDRESS_PATTERN = Pattern.compile(
            "\"contractAddress\"\\s*:\\s*\"(0x[a-fA-F0-9]{40})\""
    );

    private static final Pattern NETWORK_PATTERN = Pattern.compile(
            "\"network\"\\s*:\\s*\"([^\"]+)\""
    );

    private final BlockchainProperties properties;

    private final ObjectProvider<Web3j> web3jProvider;

    public BlockchainStatusService(
            BlockchainProperties properties,
            ObjectProvider<Web3j> web3jProvider
    ) {
        this.properties = properties;
        this.web3jProvider = web3jProvider;
    }

    public BlockchainStatusResponse getStatus() {
        long expectedChainId = properties.getChainId();

        if (!properties.isEnabled()) {
            return new BlockchainStatusResponse(
                    false,
                    false,
                    false,
                    null,
                    expectedChainId,
                    false,
                    null,
                    null,
                    false,
                    null,
                    null
            );
        }

        Web3j web3j = web3jProvider.getIfAvailable();

        if (web3j == null) {
            return failure(
                    false,
                    null,
                    false,
                    null,
                    null,
                    false,
                    null,
                    "Web3j bağlantı nesnesi oluşturulamadı."
            );
        }

        Long actualChainId;
        String clientVersion;

        try {
            EthChainId chainIdResponse = web3j.ethChainId().send();

            if (chainIdResponse.hasError()) {
                throw new IllegalStateException(
                        chainIdResponse.getError().getMessage()
                );
            }

            actualChainId = chainIdResponse.getChainId().longValue();

            Web3ClientVersion clientVersionResponse =
                    web3j.web3ClientVersion().send();

            if (clientVersionResponse.hasError()) {
                throw new IllegalStateException(
                        clientVersionResponse.getError().getMessage()
                );
            }

            clientVersion = clientVersionResponse.getWeb3ClientVersion();
        } catch (Exception exception) {
            return failure(
                    false,
                    null,
                    false,
                    null,
                    null,
                    false,
                    null,
                    "Blockchain node bağlantısı kurulamadı: "
                            + getExceptionMessage(exception)
            );
        }

        boolean chainIdMatches = actualChainId == expectedChainId;

        ContractMetadata metadata;

        try {
            metadata = loadContractMetadata();
        } catch (Exception exception) {
            return failure(
                    true,
                    actualChainId,
                    chainIdMatches,
                    null,
                    null,
                    false,
                    clientVersion,
                    getExceptionMessage(exception)
            );
        }

        boolean contractDeployed;

        try {
            EthGetCode codeResponse = web3j.ethGetCode(
                    metadata.contractAddress(),
                    DefaultBlockParameterName.LATEST
            ).send();

            if (codeResponse.hasError()) {
                throw new IllegalStateException(
                        codeResponse.getError().getMessage()
                );
            }

            contractDeployed = containsContractBytecode(
                    codeResponse.getCode()
            );
        } catch (Exception exception) {
            return failure(
                    true,
                    actualChainId,
                    chainIdMatches,
                    metadata.network(),
                    metadata.contractAddress(),
                    false,
                    clientVersion,
                    "Contract kontrolü yapılamadı: "
                            + getExceptionMessage(exception)
            );
        }

        String error = null;

        if (!chainIdMatches) {
            error = "Blockchain chain ID beklenen değerle eşleşmiyor.";
        } else if (!contractDeployed) {
            error = "JSON dosyasındaki adreste deploy edilmiş contract bulunamadı.";
        }

        boolean ready = chainIdMatches && contractDeployed;

        return new BlockchainStatusResponse(
                true,
                ready,
                true,
                actualChainId,
                expectedChainId,
                chainIdMatches,
                metadata.network(),
                metadata.contractAddress(),
                contractDeployed,
                clientVersion,
                error
        );
    }

    private ContractMetadata loadContractMetadata() throws IOException {
        ClassPathResource resource =
                new ClassPathResource(CONTRACT_METADATA_PATH);

        if (!resource.exists()) {
            throw new IllegalStateException(
                    "contracts/MedicalRecordRegistry.json bulunamadı. "
                            + "Contract'ı local ağa deploy et."
            );
        }

        String json;

        try (InputStream inputStream = resource.getInputStream()) {
            json = new String(
                    inputStream.readAllBytes(),
                    StandardCharsets.UTF_8
            );
        }

        String contractAddress = extractRequiredValue(
                json,
                CONTRACT_ADDRESS_PATTERN,
                "contractAddress"
        );

        String network = extractRequiredValue(
                json,
                NETWORK_PATTERN,
                "network"
        );

        if (!WalletUtils.isValidAddress(contractAddress)) {
            throw new IllegalStateException(
                    "Contract metadata dosyasındaki adres geçersiz: "
                            + contractAddress
            );
        }

        return new ContractMetadata(contractAddress, network);
    }

    private String extractRequiredValue(
            String json,
            Pattern pattern,
            String fieldName
    ) {
        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "Contract metadata dosyasında "
                            + fieldName
                            + " alanı bulunamadı."
            );
        }

        return matcher.group(1);
    }

    private boolean containsContractBytecode(String code) {
        if (code == null) {
            return false;
        }

        String normalizedCode =
                code.trim().toLowerCase(Locale.ROOT);

        if (!normalizedCode.startsWith("0x")
                || normalizedCode.length() <= 2) {
            return false;
        }

        String bytecode = normalizedCode.substring(2);

        return bytecode.chars()
                .anyMatch(character -> character != '0');
    }

    private BlockchainStatusResponse failure(
            boolean connected,
            Long actualChainId,
            boolean chainIdMatches,
            String network,
            String contractAddress,
            boolean contractDeployed,
            String clientVersion,
            String error
    ) {
        return new BlockchainStatusResponse(
                true,
                false,
                connected,
                actualChainId,
                properties.getChainId(),
                chainIdMatches,
                network,
                contractAddress,
                contractDeployed,
                clientVersion,
                error
        );
    }

    private String getExceptionMessage(Exception exception) {
        if (exception.getMessage() == null
                || exception.getMessage().isBlank()) {
            return exception.getClass().getSimpleName();
        }

        return exception.getMessage();
    }

    private record ContractMetadata(
            String contractAddress,
            String network
    ) {
    }
}