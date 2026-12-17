package com.shopeasy.agent.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

// A record of every support action. The agent reads these to "remember" past issues.
@Entity
@Table(name = "tickets")
@Getter
@Setter
@NoArgsConstructor
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long customerId;
    private Long orderId;

    // REFUND, REPLACEMENT, CANCELLATION, ESCALATION
    private String type;

    @Column(length = 1000)
    private String summary;

    // RESOLVED or OPEN
    private String status;

    private LocalDateTime createdAt;
}
