package com.smarthrms.notification;

public interface NotificationTransport {
    // Must return only after the broker acknowledges the event or throw an exception.
    void send(String eventId, String payload) throws Exception;
}
