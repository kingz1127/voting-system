package com.votingapp.audit.service;

import com.votingapp.audit.entity.AuditLogEntry;
import com.votingapp.audit.enums.AuditActionType;
import com.votingapp.audit.repository.AuditLogEntryRepository;
import com.votingapp.audit.service.impl.AuditQueryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditQueryServiceImplTest {

    private AuditLogEntryRepository repository;
    private AuditQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(AuditLogEntryRepository.class);
        service = new AuditQueryServiceImpl(repository);
    }

    @Test
    void queryByActionType() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findByActionTypeOrderByOccurredAtDesc(
                AuditActionType.ADMIN_ASSIGNED, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<AuditLogEntry> result = service.query(AuditActionType.ADMIN_ASSIGNED, null, pageable);
        assertEquals(0, result.getTotalElements());
        verify(repository).findByActionTypeOrderByOccurredAtDesc(AuditActionType.ADMIN_ASSIGNED, pageable);
    }

    @Test
    void queryByActorId() {
        Pageable pageable = PageRequest.of(0, 20);
        UUID actorId = UUID.randomUUID();
        when(repository.findByActorIdOrderByOccurredAtDesc(actorId, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.query(null, actorId, pageable);
        verify(repository).findByActorIdOrderByOccurredAtDesc(actorId, pageable);
    }

    @Test
    void queryWithNoFilterReturnsAll() {
        Pageable pageable = PageRequest.of(0, 20);
        when(repository.findAllByOrderByOccurredAtDesc(pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.query(null, null, pageable);
        verify(repository).findAllByOrderByOccurredAtDesc(pageable);
    }

    @Test
    void rejectsBothFilters() {
        assertThrows(IllegalArgumentException.class,
                () -> service.query(AuditActionType.VOTER_VERIFIED, UUID.randomUUID(),
                        PageRequest.of(0, 20)));
    }
}