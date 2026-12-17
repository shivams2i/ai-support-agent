package com.shopeasy.agent.tools;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Structured inputs for the "action" tools.
 * The LLM fills these fields; we check them with Jakarta Bean Validation
 * before anything touches the database.
 */
public class ToolInputs {

    public record RefundInput(
            @NotNull @Positive Long orderId,
            @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal amount,
            @NotBlank @Size(max = 300) String reason) {
    }

    public record ReplacementInput(
            @NotNull @Positive Long orderId,
            @NotBlank @Size(max = 300) String reason) {
    }

    public record CancelInput(
            @NotNull @Positive Long orderId,
            @NotBlank @Size(max = 300) String reason) {
    }

    public record EscalateInput(
            @Positive Long orderId,
            @NotBlank @Size(max = 1000) String summary) {
    }
}
