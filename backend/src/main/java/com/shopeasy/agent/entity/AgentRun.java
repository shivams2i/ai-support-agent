package com.shopeasy.agent.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// One run = the agent working on one user message (all its steps).
@Entity
@Table(name = "agent_runs")
@Getter
@Setter
@NoArgsConstructor
public class AgentRun {

    @Id
    private String id; // UUID

    private String conversationId;
    private Long customerId;

    @Column(length = 2000)
    private String userMessage;

    // RUNNING, WAITING_APPROVAL, COMPLETED, STOPPED, FAILED, BLOCKED
    private String status;

    private int steps;
    private int promptTokens;
    private int completionTokens;

    @Column(length = 1000)
    private String error;

    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
}
