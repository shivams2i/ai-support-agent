package com.shopeasy.agent.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// Observability: one row per LLM call, tool call, guardrail check or approval.
@Entity
@Table(name = "trace_events")
@Getter
@Setter
@NoArgsConstructor
public class TraceEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String runId;
    private int step;

    // LLM, TOOL, GUARDRAIL, APPROVAL
    private String type;
    private String name;

    @Column(columnDefinition = "TEXT")
    private String input;

    @Column(columnDefinition = "TEXT")
    private String output;

    private int promptTokens;
    private int completionTokens;
    private long latencyMs;
    private boolean success;
    private LocalDateTime createdAt;
}
