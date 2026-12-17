package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.Policy;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PolicyRepository extends JpaRepository<Policy, Long> {
}
