package com.ehr.backend.blockchain;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigInteger;

@ConfigurationProperties(prefix = "blockchain")
public class BlockchainProperties {

    private boolean enabled = false;

    private String rpcUrl = "http://127.0.0.1:8545";

    private long chainId = 31337L;

    private String relayerPrivateKey;

    private BigInteger gasPriceWei =
            BigInteger.valueOf(1_000_000_000L);

    private BigInteger gasLimit =
            BigInteger.valueOf(4_500_000L);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getRpcUrl() {
        return rpcUrl;
    }

    public void setRpcUrl(String rpcUrl) {
        this.rpcUrl = rpcUrl;
    }

    public long getChainId() {
        return chainId;
    }

    public void setChainId(long chainId) {
        this.chainId = chainId;
    }

    public String getRelayerPrivateKey() {
        return relayerPrivateKey;
    }

    public void setRelayerPrivateKey(
            String relayerPrivateKey
    ) {
        this.relayerPrivateKey = relayerPrivateKey;
    }

    public BigInteger getGasPriceWei() {
        return gasPriceWei;
    }

    public void setGasPriceWei(
            BigInteger gasPriceWei
    ) {
        this.gasPriceWei = gasPriceWei;
    }

    public BigInteger getGasLimit() {
        return gasLimit;
    }

    public void setGasLimit(
            BigInteger gasLimit
    ) {
        this.gasLimit = gasLimit;
    }
}