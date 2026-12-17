package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConversationRepository extends JpaRepository<Conversation, String> {

    List<Conversation> findByCustomerIdOrderByCreatedAtDesc(Long customerId);
}
