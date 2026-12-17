package com.shopeasy.agent.service;

import com.shopeasy.agent.entity.*;
import com.shopeasy.agent.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * All business rules live here, NOT in the prompt.
 * Even if the LLM is tricked, it cannot refund an order that breaks these rules.
 */
@Service
public class SupportService {

    public static final int RETURN_WINDOW_DAYS = 30;

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final RefundRepository refundRepository;
    private final TicketRepository ticketRepository;

    public SupportService(OrderRepository orderRepository, ProductRepository productRepository,
                          RefundRepository refundRepository, TicketRepository ticketRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.refundRepository = refundRepository;
        this.ticketRepository = ticketRepository;
    }

    public List<CustomerOrder> getOrders(Long customerId) {
        return orderRepository.findByCustomerIdOrderByOrderDateDesc(customerId);
    }

    // Returns the order only if it belongs to this customer.
    public CustomerOrder getOrder(Long customerId, Long orderId) {
        return orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new ToolException("Order #" + orderId + " was not found for this customer."));
    }

    public List<Ticket> getPastTickets(Long customerId) {
        return ticketRepository.findTop10ByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    // Checks every refund rule without changing anything. Used before asking for approval, and again when refunding.
    public CustomerOrder checkCanRefund(Long customerId, Long orderId, BigDecimal amount) {
        CustomerOrder order = getOrder(customerId, orderId);

        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new ToolException("Refund not allowed: order #" + orderId + " is " + order.getStatus()
                    + ". Only DELIVERED orders can be refunded (use cancel_order for orders not shipped yet).");
        }
        checkReturnWindow(order);
        if (amount.compareTo(order.getAmount()) > 0) {
            throw new ToolException("Refund amount " + amount + " is more than the order amount " + order.getAmount() + ".");
        }
        if (!refundRepository.findByOrderId(orderId).isEmpty()) {
            throw new ToolException("Order #" + orderId + " was already refunded.");
        }
        return order;
    }

    @Transactional
    public Refund issueRefund(Long customerId, Long orderId, BigDecimal amount, String reason) {
        CustomerOrder order = checkCanRefund(customerId, orderId, amount);

        Refund refund = new Refund();
        refund.setOrderId(orderId);
        refund.setAmount(amount);
        refund.setReason(reason);
        refund.setCreatedAt(LocalDateTime.now());
        refundRepository.save(refund);

        order.setStatus(OrderStatus.REFUNDED);
        orderRepository.save(order);

        saveTicket(customerId, orderId, "REFUND", "Refunded Rs." + amount + " for " + order.getProduct().getName() + ". Reason: " + reason);
        return refund;
    }

    public CustomerOrder checkCanReplace(Long customerId, Long orderId) {
        CustomerOrder order = getOrder(customerId, orderId);

        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new ToolException("Replacement not allowed: order #" + orderId + " is " + order.getStatus() + ". Only DELIVERED orders can be replaced.");
        }
        checkReturnWindow(order);

        Product product = order.getProduct();
        if (product.getStock() < order.getQuantity()) {
            throw new ToolException(product.getName() + " is out of stock, so a replacement is not possible. Offer a refund instead.");
        }
        return order;
    }

    @Transactional
    public CustomerOrder createReplacement(Long customerId, Long orderId, String reason) {
        CustomerOrder order = checkCanReplace(customerId, orderId);
        Product product = order.getProduct();

        // Reduce stock and create a new free order for the replacement.
        product.setStock(product.getStock() - order.getQuantity());
        productRepository.save(product);

        CustomerOrder replacement = new CustomerOrder();
        replacement.setCustomer(order.getCustomer());
        replacement.setProduct(product);
        replacement.setQuantity(order.getQuantity());
        replacement.setAmount(BigDecimal.ZERO);
        replacement.setStatus(OrderStatus.PLACED);
        replacement.setOrderDate(LocalDate.now());
        orderRepository.save(replacement);

        order.setStatus(OrderStatus.REPLACED);
        orderRepository.save(order);

        saveTicket(customerId, orderId, "REPLACEMENT", "Replacement order #" + replacement.getId() + " created for " + product.getName() + ". Reason: " + reason);
        return replacement;
    }

    public CustomerOrder checkCanCancel(Long customerId, Long orderId) {
        CustomerOrder order = getOrder(customerId, orderId);

        if (order.getStatus() != OrderStatus.PLACED) {
            throw new ToolException("Cancel not allowed: order #" + orderId + " is " + order.getStatus() + ". Only orders that are not shipped yet (PLACED) can be cancelled.");
        }
        return order;
    }

    @Transactional
    public CustomerOrder cancelOrder(Long customerId, Long orderId, String reason) {
        CustomerOrder order = checkCanCancel(customerId, orderId);

        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        // Put the item back in stock.
        Product product = order.getProduct();
        product.setStock(product.getStock() + order.getQuantity());
        productRepository.save(product);

        saveTicket(customerId, orderId, "CANCELLATION", "Cancelled order for " + product.getName() + ", full refund of Rs." + order.getAmount() + ". Reason: " + reason);
        return order;
    }

    @Transactional
    public Ticket escalate(Long customerId, Long orderId, String summary) {
        if (orderId != null) {
            getOrder(customerId, orderId); // make sure the order belongs to the customer
        }
        Ticket ticket = new Ticket();
        ticket.setCustomerId(customerId);
        ticket.setOrderId(orderId);
        ticket.setType("ESCALATION");
        ticket.setSummary(summary);
        ticket.setStatus("OPEN");
        ticket.setCreatedAt(LocalDateTime.now());
        return ticketRepository.save(ticket);
    }

    private void checkReturnWindow(CustomerOrder order) {
        if (order.getDeliveredDate() == null) {
            throw new ToolException("Order #" + order.getId() + " has no delivery date.");
        }
        long days = ChronoUnit.DAYS.between(order.getDeliveredDate(), LocalDate.now());
        if (days > RETURN_WINDOW_DAYS) {
            throw new ToolException("Order #" + order.getId() + " was delivered " + days + " days ago. The return window is "
                    + RETURN_WINDOW_DAYS + " days, so it is not eligible. You may escalate to a human agent.");
        }
    }

    private void saveTicket(Long customerId, Long orderId, String type, String summary) {
        Ticket ticket = new Ticket();
        ticket.setCustomerId(customerId);
        ticket.setOrderId(orderId);
        ticket.setType(type);
        ticket.setSummary(summary);
        ticket.setStatus("RESOLVED");
        ticket.setCreatedAt(LocalDateTime.now());
        ticketRepository.save(ticket);
    }
}
