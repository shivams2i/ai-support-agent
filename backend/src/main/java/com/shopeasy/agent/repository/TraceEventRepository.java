package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.TraceEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TraceEventRepository extends JpaRepository<TraceEvent, Long> {

    List<TraceEvent> findByRunIdOrderByIdAsc(String runId);
}
