package com.votingapp.ballot.service;

import java.util.UUID;

/**
 * AES-256-GCM encryption of vote choices. Encrypts the candidate_id before
 * writing to the database, so that DB-only access cannot reveal votes.
 *
 * The AES key is loaded once at startup from `app.crypto.aes-key`. If the
 * key is unset, an ephemeral key is generated — a loud warning is logged,
 * and all previously encrypted votes become undecryptable after restart.
 *
 * The output format is base64(iv || ciphertext || tag), where:
 *   - iv is 12 random bytes (GCM standard)
 *   - ciphertext contains the encrypted plaintext
 *   - tag is 16 bytes (GCM auth tag)
 *
 * Any caller who holds the key can decrypt. The tally service does NOT
 * hold the key — the tally aggregates counts without decrypting. Only
 * an audit process (with the key) can decrypt to verify.
 */
public interface VoteEncryptionService {

    /**
     * Encrypt the given candidate_id (as a string) and return the
     * base64-encoded ciphertext-with-iv.
     */
    String encrypt(UUID candidateId);

    /**
     * Decrypt a previously encrypted vote choice. Used by audit processes,
     * not by the running vote path. Not exposed via any API.
     */
    UUID decrypt(String encryptedChoice);
}