package com.votingapp.election.service;

import com.votingapp.election.entity.Party;
import com.votingapp.election.repository.PartyRepository;
import com.votingapp.election.service.impl.PartyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class PartyServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private PartyRepository repository;
    private PartyServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(PartyRepository.class);
        service = new PartyServiceImpl(repository, CLOCK);
    }

    @Test
    void createRejectsDuplicateName() {
        when(repository.existsByName(anyString())).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> service.createParty("APC", "APC", null));
    }

    @Test
    void createRejectsDuplicateAbbreviation() {
        when(repository.existsByName(anyString())).thenReturn(false);
        when(repository.existsByAbbreviation(anyString())).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> service.createParty("All Progressives Congress", "APC", null));
    }

    @Test
    void createSucceeds() {
        when(repository.existsByName(anyString())).thenReturn(false);
        when(repository.existsByAbbreviation(anyString())).thenReturn(false);
        when(repository.saveAndFlush(any(Party.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        Party p = service.createParty("All Progressives Congress", "APC", "logo://apc");
        assertNotNull(p);
    }

    @Test
    void findByIdRejectsUnknown() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(java.util.Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.findById(id));
    }
}