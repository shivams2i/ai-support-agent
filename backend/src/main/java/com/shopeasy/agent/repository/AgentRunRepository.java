package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.AgentRun;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AgentRunRepository extends JpaRepository<AgentRun, String> {

    List<AgentRun> findTop50ByOrderByStartedAtDesc();
}
