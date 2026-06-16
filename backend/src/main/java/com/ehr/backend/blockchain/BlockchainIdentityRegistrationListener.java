package com.ehr.backend.blockchain;

import com.ehr.backend.auth.event.UserRegisteredEvent;
import com.ehr.backend.blockchain.dto.BlockchainIdentityResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@ConditionalOnProperty(
        prefix = "blockchain",
        name = "enabled",
        havingValue = "true"
)
public class BlockchainIdentityRegistrationListener {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    BlockchainIdentityRegistrationListener.class
            );

    private final BlockchainIdentityService identityService;

    public BlockchainIdentityRegistrationListener(
            BlockchainIdentityService identityService
    ) {
        this.identityService = identityService;
    }

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleUserRegistered(
            UserRegisteredEvent event
    ) {
        if (event.walletAddress() == null
                || event.walletAddress().isBlank()) {

            LOGGER.info(
                    "Automatic blockchain identity sync skipped. "
                            + "User does not have a wallet address. "
                            + "userId={}",
                    event.userId()
            );

            return;
        }

        try {
            BlockchainIdentityResponse response =
                    identityService.syncCurrentUser(
                            event.email()
                    );

            if (response.alreadyRegistered()) {
                LOGGER.info(
                        "Blockchain identity already existed. "
                                + "userId={}, role={}, walletAddress={}",
                        response.userId(),
                        response.role(),
                        response.walletAddress()
                );

                return;
            }

            LOGGER.info(
                    "Automatic blockchain identity sync completed. "
                            + "userId={}, role={}, walletAddress={}, "
                            + "transactionHash={}",
                    response.userId(),
                    response.role(),
                    response.walletAddress(),
                    response.transactionHash()
            );
        } catch (RuntimeException exception) {
            /*
             * Blockchain veya Hardhat kapalıysa kullanıcı kaydı
             * geri alınmaz.
             *
             * Grant Access öncesindeki otomatik sync mekanizması
             * bu eksik kimliği daha sonra tekrar tamamlayacak.
             */
            LOGGER.warn(
                    "Automatic blockchain identity sync failed. "
                            + "User registration was preserved. "
                            + "userId={}, reason={}",
                    event.userId(),
                    exception.getMessage(),
                    exception
            );
        }
    }
}