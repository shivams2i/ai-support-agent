package com.shopeasy.agent.agent;

import com.shopeasy.agent.entity.TraceEvent;
import com.shopeasy.agent.repository.TraceEventRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Observability: saves every LLM call, tool call, guardrail block and approval
 * with tokens and latency. The "Traces" page in the UI reads this table.
 */
@Service
public class TraceService {

    private static final int MAX_TEXT = 4000;

    private final TraceEventRepository repository;

    public TraceService(TraceEventRepository repository) {
        this.repository = repository;
    }

    public void record(String runId, int step, String type, String name, String input, String output,
                       int promptTokens, int completionTokens, long latencyMs, boolean success) {
        TraceEvent event = new TraceEvent();
        event.setRunId(runId);
        event.setStep(step);
        event.setType(type);
        event.setName(name);
        event.setInput(cut(input));
        event.setOutput(cut(output));
        event.setPromptTokens(promptTokens);
        event.setCompletionTokens(completionTokens);
        event.setLatencyMs(latencyMs);
        event.setSuccess(success);
        event.setCreatedAt(LocalDateTime.now());
        repository.save(event);
    }

    private String cut(String text) {
        if (text == null) {
            return null;
        }
        return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) + "..." : text;
    }
}
