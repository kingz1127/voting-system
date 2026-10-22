package com.votingapp.notification.service;

import com.votingapp.common.events.NotificationRequestedEvent;

public interface NotificationDispatcher {
    void dispatch(NotificationRequestedEvent event);
}