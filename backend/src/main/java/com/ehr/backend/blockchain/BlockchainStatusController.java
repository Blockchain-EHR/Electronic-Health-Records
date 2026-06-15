package com.ehr.backend.blockchain;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/blockchain")
public class BlockchainStatusController {

    private final BlockchainStatusService blockchainStatusService;

    public BlockchainStatusController(
            BlockchainStatusService blockchainStatusService
    ) {
        this.blockchainStatusService = blockchainStatusService;
    }

    @GetMapping("/status")
    public ResponseEntity<BlockchainStatusResponse> getStatus() {
        BlockchainStatusResponse response =
                blockchainStatusService.getStatus();

        if (response.enabled() && !response.ready()) {
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(response);
        }

        return ResponseEntity.ok(response);
    }
}