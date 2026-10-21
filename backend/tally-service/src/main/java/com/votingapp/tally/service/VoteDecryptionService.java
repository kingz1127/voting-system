package com.votingapp.tally.service;

import java.util.UUID;

/**
 * Decrypts the AES-256-GCM-encrypted vote choice from the `vote.cast` event.
 *
 * IMPORTANT: This service uses the SAME AES key as ballot-service
 * (BALLOT_AES_KEY == TALLY_AES_KEY per D18=A). The key must be delivered
 * to both services in a way that avoids leakage. In production, use a KMS
 * or vault. In this project, use environment variables and never commit
 * the key.
 *
 * If decryption fails (wrong key, corrupt ciphertext, tampered payload),
 * this service throws VoteDecryptionException. The caller MUST NOT count
 * the vote silently — a failed decryption is a signal that either the key
 * is wrong or the event has been corrupted. Both need attention.
 */
public interface VoteDecryptionService {

    /**
     * Decrypt the ciphertext from a VoteCastEvent into the candidate_id.
     *
     * @throws VoteDecryptionException if decryption fails.
     */
    UUID decryptChoice(String encryptedChoice);

    class VoteDecryptionException extends RuntimeException {
        public VoteDecryptionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}