package com.shopeasy.agent.controller;

import com.shopeasy.agent.agent.EventSink;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

// Sends agent events to the browser as Server-Sent Events (one JSON object per event).
public class SseEventSink implements EventSink {

    private final SseEmitter emitter;
    private volatile boolean open = true;

    public SseEventSink(SseEmitter emitter) {
        this.emitter = emitter;
        emitter.onCompletion(() -> open = false);
        emitter.onTimeout(() -> open = false);
        emitter.onError(e -> open = false);
    }

    @Override
    public boolean send(Map<String, Object> event) {
        if (!open) {
            return false;
        }
        try {
            emitter.send(SseEmitter.event().data(event, MediaType.APPLICATION_JSON));
            return true;
        } catch (Exception e) {
            open = false; // browser closed the connection (for example pressed Stop)
            return false;
        }
    }

    @Override
    public void close() {
        if (open) {
            open = false;
            emitter.complete();
        }
    }
}
