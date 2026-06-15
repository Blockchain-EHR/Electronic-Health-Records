package com.ehr.backend.blockchain;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;

@Configuration
@EnableConfigurationProperties(BlockchainProperties.class)
public class BlockchainConfig {

    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(
            prefix = "blockchain",
            name = "enabled",
            havingValue = "true"
    )
    public Web3j web3j(BlockchainProperties properties) {
        return Web3j.build(
                new HttpService(properties.getRpcUrl())
        );
    }
}