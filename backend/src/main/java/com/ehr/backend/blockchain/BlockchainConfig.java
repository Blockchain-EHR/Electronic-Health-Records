package com.ehr.backend.blockchain;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.web3j.crypto.Credentials;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;
import org.web3j.tx.RawTransactionManager;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.ContractGasProvider;
import org.web3j.tx.gas.StaticGasProvider;

@Configuration
@EnableConfigurationProperties(BlockchainProperties.class)
public class BlockchainConfig {

    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(
            prefix = "blockchain",
            name = "enabled",
            havingValue = "true"
    )
    public Web3j web3j(
            BlockchainProperties properties
    ) {
        return Web3j.build(
                new HttpService(properties.getRpcUrl())
        );
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "blockchain",
            name = "enabled",
            havingValue = "true"
    )
    public Credentials blockchainRelayerCredentials(
            BlockchainProperties properties
    ) {
        String privateKey =
                properties.getRelayerPrivateKey();

        if (privateKey == null
                || privateKey.isBlank()) {
            throw new IllegalStateException(
                    "BLOCKCHAIN_RELAYER_PRIVATE_KEY "
                            + "environment variable is required "
                            + "when blockchain is enabled."
            );
        }

        return Credentials.create(privateKey.trim());
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "blockchain",
            name = "enabled",
            havingValue = "true"
    )
    public TransactionManager blockchainTransactionManager(
            Web3j web3j,
            Credentials blockchainRelayerCredentials,
            BlockchainProperties properties
    ) {
        return new RawTransactionManager(
                web3j,
                blockchainRelayerCredentials,
                properties.getChainId()
        );
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "blockchain",
            name = "enabled",
            havingValue = "true"
    )
    public ContractGasProvider blockchainGasProvider(
            BlockchainProperties properties
    ) {
        return new StaticGasProvider(
                properties.getGasPriceWei(),
                properties.getGasLimit()
        );
    }
}