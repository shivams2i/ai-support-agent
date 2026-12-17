package com.shopeasy.agent.entity;

public enum OrderStatus {
    PLACED,      // order placed, not shipped yet (can be cancelled)
    SHIPPED,     // on the way
    DELIVERED,   // delivered to the customer
    CANCELLED,   // cancelled before shipping
    REFUNDED,    // money returned
    REPLACED     // a replacement order was created
}
