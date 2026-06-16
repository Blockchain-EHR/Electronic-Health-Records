package com.ehr.backend.blockchain;

import com.ehr.backend.record.RecordType;
import org.web3j.crypto.Hash;
import org.web3j.utils.Numeric;

import java.util.UUID;

public final class BlockchainDataEncoder {

    private BlockchainDataEncoder() {
    }

    public static byte[] patientId(
            UUID patientId
    ) {
        if (patientId == null) {
            throw new IllegalArgumentException(
                    "Patient ID cannot be null"
            );
        }

        String encodedPatientId =
                Hash.sha3String(patientId.toString());

        return Numeric.hexStringToByteArray(
                encodedPatientId
        );
    }

    public static String patientIdHex(
            UUID patientId
    ) {
        return Numeric.toHexString(
                patientId(patientId)
        );
    }

    public static byte[] recordHash(
            String recordHash
    ) {
        if (recordHash == null
                || recordHash.isBlank()) {
            throw new IllegalArgumentException(
                    "Record hash cannot be empty"
            );
        }

        byte[] hashBytes =
                Numeric.hexStringToByteArray(recordHash);

        if (hashBytes.length != 32) {
            throw new IllegalArgumentException(
                    "Record hash must contain exactly 32 bytes"
            );
        }

        return hashBytes;
    }

    public static byte[] recordType(
            RecordType recordType
    ) {
        if (recordType == null) {
            throw new IllegalArgumentException(
                    "Record type cannot be null"
            );
        }

        return Numeric.hexStringToByteArray(
                Hash.sha3String(recordType.name())
        );
    }
}