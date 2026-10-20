package com.votingapp.election.scheduler;

import com.votingapp.election.service.ElectionCycleService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.mockito.Mockito.when;

class ElectionCloseJobTest {

    @Test
    void runDoesNotThrowWhenServiceThrows() {
        ElectionCycleService service = Mockito.mock(ElectionCycleService.class);
        when(service.runScheduledTransitions())
                .thenThrow(new RuntimeException("boom"));

        ElectionCloseJob job = new ElectionCloseJob(service);

        // Should catch and log, not propagate
        job.runScheduledTransitions();
    }

    @Test
    void runDoesNotThrowOnSuccess() {
        ElectionCycleService service = Mockito.mock(ElectionCycleService.class);
        when(service.runScheduledTransitions())
                .thenReturn(new ElectionCycleService.ClosureSummary(0, 0));

        ElectionCloseJob job = new ElectionCloseJob(service);
        job.runScheduledTransitions();
    }
}