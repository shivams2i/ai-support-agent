package com.shopeasy.agent.agent;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the agent needs to remember while one run is in progress.
 * Kept in memory. If the run waits for approval, it stays here until the user answers.
 */
public class RunContext {

    final String runId;
    final String conversationId;
    final Long customerId;

    // The full message list we send to the LLM (system + history + this run's steps).
    final List<Message> messages = new ArrayList<>();

    int step = 0;
    int promptTokens = 0;
    int completionTokens = 0;

    // Set to true by the Stop button.
    volatile boolean stopRequested = false;

    // Where events go right now. Changes when the user approves (a new SSE stream).
    volatile EventSink sink;

    // Tool calls from the latest LLM reply, and how far we got.
    List<AssistantMessage.ToolCall> toolCalls = new ArrayList<>();
    int nextToolIndex = 0;
    List<ToolResponseMessage.ToolResponse> toolResponses = new ArrayList<>();

    // True while we wait for the user to approve toolCalls.get(nextToolIndex).
    volatile boolean waitingForApproval = false;

    RunContext(String runId, String conversationId, Long customerId, EventSink sink) {
        this.runId = runId;
        this.conversationId = conversationId;
        this.customerId = customerId;
        this.sink = sink;
    }

    // Sends an event. If the client is gone, we stop the run.
    void send(java.util.Map<String, Object> event) {
        EventSink current = sink;
        if (current != null && !current.send(event)) {
            stopRequested = true;
        }
    }
}
