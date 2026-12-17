package com.shopeasy.agent.dto;

import jakarta.validation.constraints.NotBlank;

public record StopRequest(@NotBlank String runId) {
}
