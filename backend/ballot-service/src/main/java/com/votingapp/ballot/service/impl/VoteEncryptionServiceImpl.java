package com.votingapp.ballot.service.impl;

import com.votingapp.ballot.service.VoteEncryptionService;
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
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

@Service
public class VoteEncryptionServiceImpl implements VoteEncryptionService {

    private static final Logger log = LoggerFactory.getLogger(VoteEncryptionServiceImpl.class);

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128; // bits

    private final SecretKey key;
    private final SecureRandom secureRandom;

    public VoteEncryptionServiceImpl(
            @Value("${app.crypto.aes-key:}") String base64Key,
            SecureRandom secureRandom) {
        this.secureRandom = secureRandom;
        this.key = resolveKey(base64Key);
    }

    private static SecretKey resolveKey(String base64Key) {
        if (base64Key != null && !base64Key.isBlank()) {
            byte[] bytes = Base64.getDecoder().decode(base64Key);
            if (bytes.length != 32) {
                throw new IllegalStateException(
                        "app.crypto.aes-key must be 32 bytes (got " + bytes.length + ")");
            }
            return new SecretKeySpec(bytes, "AES");
        }
        // Ephemeral key for development
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        log.warn("");
        log.warn("*** VOTE ENCRYPTION KEY NOT CONFIGURED — USING EPHEMERAL RANDOM KEY ***");
        log.warn("    All previously encrypted votes become undecryptable on restart.");
        log.warn("    Set BALLOT_AES_KEY to a base64-encoded 32-byte value for real use.");
        log.warn("    Generated key (base64): {}", Base64.getEncoder().encodeToString(random));
        log.warn("");
        return new SecretKeySpec(random, "AES");
    }

    @Override
    public String encrypt(UUID candidateId) {
        try {
            byte[] plaintext = candidateId.toString().getBytes(StandardCharsets.UTF_8);
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, spec);
            byte[] ciphertext = cipher.doFinal(plaintext);

            // Output: base64(iv || ciphertext-with-tag)
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + ciphertext.length);
            buffer.put(iv);
            buffer.put(ciphertext);
            return Base64.getEncoder().encodeToString(buffer.array());
        } catch (Exception e) {
            throw new IllegalStateException("Vote encryption failed", e);
        }
    }

    @Override
    public UUID decrypt(String encryptedChoice) {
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
            throw new IllegalStateException("Vote decryption failed", e);
        }
    }
}