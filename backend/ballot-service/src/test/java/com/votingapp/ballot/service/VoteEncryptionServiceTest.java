package com.votingapp.ballot.service;

import com.votingapp.ballot.service.impl.VoteEncryptionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VoteEncryptionServiceTest {

    private static final String BASE64_KEY =
            Base64.getEncoder().encodeToString(new byte[32]);

    private VoteEncryptionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new VoteEncryptionServiceImpl(BASE64_KEY, new SecureRandom());
    }

    @Test
    void roundTripPreservesValue() {
        UUID candidateId = UUID.randomUUID();
        String ciphertext = service.encrypt(candidateId);
        assertNotEquals(candidateId.toString(), ciphertext);
        assertEquals(candidateId, service.decrypt(ciphertext));
    }

    @Test
    void everyEncryptionProducesDistinctCiphertext() {
        UUID candidateId = UUID.randomUUID();
        Set<String> ciphertexts = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            ciphertexts.add(service.encrypt(candidateId));
        }
        // Every encryption uses a fresh random IV → 100 distinct ciphertexts
        assertEquals(100, ciphertexts.size(),
                "IV reuse detected — same plaintext produced duplicate ciphertext");
    }

    @Test
    void tamperedCiphertextFailsDecryption() {
        UUID candidateId = UUID.randomUUID();
        String ciphertext = service.encrypt(candidateId);

        // Flip the last character of the base64 to corrupt the GCM tag
        char[] chars = ciphertext.toCharArray();
        chars[chars.length - 1] = chars[chars.length - 1] == 'A' ? 'B' : 'A';
        String tampered = new String(chars);

        assertThrows(IllegalStateException.class,
                () -> service.decrypt(tampered));
    }

    @Test
    void wrongKeyFailsDecryption() {
        UUID candidateId = UUID.randomUUID();
        String ciphertext = service.encrypt(candidateId);

        // Different key
        byte[] otherKey = new byte[32];
        otherKey[0] = 1;
        String otherKeyBase64 = Base64.getEncoder().encodeToString(otherKey);
        VoteEncryptionServiceImpl other =
                new VoteEncryptionServiceImpl(otherKeyBase64, new SecureRandom());

        assertThrows(IllegalStateException.class,
                () -> other.decrypt(ciphertext));
    }

    @Test
    void ephemeralKeyLoggedWhenUnconfigured() {
        // Empty key → ephemeral; service still works within its lifetime
        VoteEncryptionServiceImpl ephemeral =
                new VoteEncryptionServiceImpl("", new SecureRandom());
        UUID id = UUID.randomUUID();
        assertEquals(id, ephemeral.decrypt(ephemeral.encrypt(id)));
    }

    @Test
    void rejectsWrongLengthKey() {
        String badKey = Base64.getEncoder().encodeToString(new byte[16]); // 16 bytes
        assertThrows(IllegalStateException.class,
                () -> new VoteEncryptionServiceImpl(badKey, new SecureRandom()));
    }
}