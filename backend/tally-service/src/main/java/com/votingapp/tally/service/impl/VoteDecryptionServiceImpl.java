package com.votingapp.tally.service.impl;

import com.votingapp.tally.service.VoteDecryptionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

@Service
public class VoteDecryptionServiceImpl implements VoteDecryptionService {

    private static final Logger log = LoggerFactory.getLogger(VoteDecryptionServiceImpl.class);

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128;

    private final SecretKey key;

    public VoteDecryptionServiceImpl(@Value("${app.crypto.aes-key:}") String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            throw new IllegalStateException(
                    "app.crypto.aes-key (TALLY_AES_KEY) is required. " +
                            "It must match BALLOT_AES_KEY on ballot-service. " +
                            "Without it, tally-service cannot decrypt any vote.");
        }
        byte[] bytes = Base64.getDecoder().decode(base64Key);
        if (bytes.length != 32) {
            throw new IllegalStateException(
                    "app.crypto.aes-key must decode to 32 bytes (got " + bytes.length + ")");
        }
        this.key = new SecretKeySpec(bytes, "AES");
        log.info("Vote decryption key loaded ({} bits)", bytes.length * 8);
    }

    @Override
    public UUID decryptChoice(String encryptedChoice) {
        if (encryptedChoice == null || encryptedChoice.isBlank()) {
            throw new VoteDecryptionException("encryptedChoice is empty", null);
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(encryptedChoice);
            ByteBuffer buffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[GCM_IV_LENGTH];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, spec);
            byte[] plaintext = cipher.doFinal(ciphertext);
            return UUID.fromString(new String(plaintext, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new VoteDecryptionException(
                    "Failed to decrypt vote choice (possible key mismatch or corruption)", e);
        }
    }
}