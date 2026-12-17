package com.shopeasy.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ApprovalRequest(@NotBlank String runId, @NotNull Boolean approved) {
}
