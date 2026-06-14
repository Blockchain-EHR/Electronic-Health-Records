package com.ehr.backend.hash;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class FileHashService {

    private static final String HASH_ALGORITHM = "SHA-256";
    private static final int BUFFER_SIZE = 8192;

    public String calculateSha256(String storagePath) {
        if (storagePath == null || storagePath.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Storage path cannot be empty"
            );
        }

        return calculateSha256(
                Paths.get(storagePath)
        );
    }

    public String calculateSha256(Path filePath) {
        if (
                filePath == null
                        || !Files.exists(filePath)
                        || !Files.isRegularFile(filePath)
        ) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "File could not be found for hash calculation"
            );
        }

        MessageDigest messageDigest = createMessageDigest();

        try (
                InputStream inputStream =
                        Files.newInputStream(filePath)
        ) {
            byte[] buffer = new byte[BUFFER_SIZE];
            int bytesRead;

            while (
                    (bytesRead = inputStream.read(buffer)) != -1
            ) {
                messageDigest.update(
                        buffer,
                        0,
                        bytesRead
                );
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "SHA-256 hash could not be calculated",
                    exception
            );
        }

        return HexFormat.of().formatHex(
                messageDigest.digest()
        );
    }

    private MessageDigest createMessageDigest() {
        try {
            return MessageDigest.getInstance(
                    HASH_ALGORITHM
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 algorithm is not available",
                    exception
            );
        }
    }
}