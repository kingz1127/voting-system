package com.votingapp.tally.event;

import com.votingapp.common.events.TallyUpdatedEvent;

public interface TallyUpdatedEventPublisher {
    void publish(TallyUpdatedEvent event);
}