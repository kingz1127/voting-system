package com.votingapp.auth.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Sha256Test {

    @Test
    void hashesKnownInput() {
        // SHA-256("abc") = ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad
        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                Sha256.hex("abc"));
    }

    @Test
    void sameInputProducesSameHash() {
        assertEquals(Sha256.hex("test-value"), Sha256.hex("test-value"));
    }

    @Test
    void differentInputProducesDifferentHash() {
        assertNotEquals(Sha256.hex("a"), Sha256.hex("b"));
    }

    @Test
    void rejectsNull() {
        assertThrows(IllegalArgumentException.class, () -> Sha256.hex(null));
    }

    @Test
    void outputIsLowercaseHex64Chars() {
        String h = Sha256.hex("any-input");
        assertEquals(64, h.length());
        assertTrue(h.matches("[0-9a-f]+"));
    }
}