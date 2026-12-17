package com.shopeasy.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotNull Long customerId,
        String conversationId, // null = start a new conversation
        @NotBlank @Size(max = 1000) String message) {
}
