package com.shopeasy.agent.repository;

import com.shopeasy.agent.entity.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

    List<CustomerOrder> findByCustomerIdOrderByOrderDateDesc(Long customerId);

    // Only finds the order if it belongs to this customer (security check).
    Optional<CustomerOrder> findByIdAndCustomerId(Long id, Long customerId);
}
