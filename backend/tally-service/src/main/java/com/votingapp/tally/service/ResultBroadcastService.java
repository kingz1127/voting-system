package com.votingapp.tally.service;

import com.votingapp.common.events.TallyUpdatedEvent;

public interface ResultBroadcastService {
    void broadcast(TallyUpdatedEvent event);
}