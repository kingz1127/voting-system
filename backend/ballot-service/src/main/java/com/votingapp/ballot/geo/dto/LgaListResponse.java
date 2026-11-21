package com.votingapp.ballot.geo.dto;

import java.util.List;

/** {@code source} is "boundaries" when the names come from the installed LGA boundary file, "none" otherwise. */
public record LgaListResponse(String state, String source, List<String> lgas) {
}
