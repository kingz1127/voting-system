package com.votingapp.tally.dto;

/** Whether a ballot receipt was counted. Says nothing about WHO or WHAT was voted. */
public record ReceiptStatusResponse(boolean counted) {
}
