package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
}
