package com.shopeasy.agent.agent;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * A pretend LLM for tests. We script what it answers, step by step.
 * This makes the agent loop testable without network or API costs.
 */
public class FakeChatModel implements ChatModel {

    private final LinkedList<AssistantMessage> script = new LinkedList<>();
    private AssistantMessage repeatForever;
    public final List<Prompt> prompts = new ArrayList<>();

    public void reset() {
        script.clear();
        repeatForever = null;
        prompts.clear();
    }

    public FakeChatModel thenText(String text) {
        script.add(new AssistantMessage(text));
        return this;
    }

    public FakeChatModel thenToolCall(String toolName, String argsJson) {
        script.add(toolCallMessage(toolName, argsJson));
        return this;
    }

    // Like Gemini: two tool calls in one reply, both with an empty id.
    public FakeChatModel thenTwoToolCallsWithoutIds(String tool1, String args1, String tool2, String args2) {
        script.add(AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall("", "function", tool1, args1),
                        new AssistantMessage.ToolCall("", "function", tool2, args2)))
                .build());
        return this;
    }

    public void alwaysToolCall(String toolName, String argsJson) {
        repeatForever = toolCallMessage(toolName, argsJson);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        return next(prompt);
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(next(prompt));
    }

    private ChatResponse next(Prompt prompt) {
        prompts.add(prompt);
        AssistantMessage message = !script.isEmpty() ? script.removeFirst() : repeatForever;
        if (message == null) {
            message = new AssistantMessage("(no more scripted answers)");
        }
        return new ChatResponse(List.of(new Generation(message)));
    }

    private static AssistantMessage toolCallMessage(String toolName, String argsJson) {
        String id = "call-" + System.nanoTime();
        return AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(new AssistantMessage.ToolCall(id, "function", toolName, argsJson)))
                .build();
    }
}
