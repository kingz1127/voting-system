package com.votingapp.election.service;

import com.votingapp.election.entity.Party;

import java.util.List;
import java.util.UUID;

public interface PartyService {
    Party createParty(String name, String abbreviation, String logoRef);
    Party findById(UUID id);
    List<Party> listAll();
}