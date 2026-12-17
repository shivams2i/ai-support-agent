package com.shopeasy.agent.service;

// Thrown when a tool cannot do what the agent asked (bad input or a business rule).
// The agent loop sends this message back to the LLM so it can explain or try another way.
public class ToolException extends RuntimeException {

    public ToolException(String message) {
        super(message);
    }
}
