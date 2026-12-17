package com.shopeasy.agent.controller;

import com.shopeasy.agent.agent.AgentService;
import com.shopeasy.agent.agent.Events;
import com.shopeasy.agent.dto.ApprovalRequest;
import com.shopeasy.agent.dto.ChatRequest;
import com.shopeasy.agent.dto.StopRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private static final long STREAM_TIMEOUT_MS = 180_000; // 3 minutes

    private final AgentService agentService;

    // The agent runs on these threads, so the web thread is free while we stream.
    private final ExecutorService executor = Executors.newFixedThreadPool(20);

    public ChatController(AgentService agentService) {
        this.agentService = agentService;
    }

    // Send a message. The response is a live stream of agent events.
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chat(@Valid @RequestBody ChatRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        SseEventSink sink = new SseEventSink(emitter);
        executor.submit(() -> {
            try {
                agentService.startRun(request.customerId(), request.conversationId(), request.message(), sink);
            } catch (Exception e) {
                log.error("Run crashed", e);
                sink.send(Events.of("error", "message", "Something went wrong on the server. Please retry.", "retryable", true));
                sink.close();
            }
        });
        return emitter;
    }

    // Approve or reject a sensitive action. The run continues in a new stream.
    @PostMapping(value = "/approve", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter approve(@Valid @RequestBody ApprovalRequest request) {
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        SseEventSink sink = new SseEventSink(emitter);
        executor.submit(() -> {
            try {
                agentService.resumeRun(request.runId(), request.approved(), sink);
            } catch (Exception e) {
                log.error("Resume crashed", e);
                sink.send(Events.of("error", "message", "Something went wrong on the server. Please retry.", "retryable", true));
                sink.close();
            }
        });
        return emitter;
    }

    @PostMapping("/stop")
    public Map<String, Object> stop(@Valid @RequestBody StopRequest request) {
        return Map.of("stopped", agentService.stopRun(request.runId()));
    }
}
