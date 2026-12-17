package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.Ticket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    List<Ticket> findTop10ByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
