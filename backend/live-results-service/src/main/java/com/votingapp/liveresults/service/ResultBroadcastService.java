package com.votingapp.liveresults.service;

import com.votingapp.common.events.TallyUpdatedEvent;

/**
 * Pushes aggregate tally updates to subscribed WebSocket clients and
 * maintains a Redis snapshot for REST fallback.
 *
 * If the election is not publicly visible (per the event's
 * resultsPubliclyVisible flag and the service's own
 * app.live-results.results-visible-before-close config), the candidate
 * counts are NOT broadcast. Only the turnout signal is.
 */
public interface ResultBroadcastService {
    void broadcast(TallyUpdatedEvent event);
}