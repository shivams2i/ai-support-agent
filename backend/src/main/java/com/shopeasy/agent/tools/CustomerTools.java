package com.shopeasy.agent.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopeasy.agent.entity.CustomerOrder;
import com.shopeasy.agent.entity.Refund;
import com.shopeasy.agent.entity.Ticket;
import com.shopeasy.agent.service.SupportService;
import com.shopeasy.agent.service.ToolException;
import com.shopeasy.agent.tools.ToolInputs.*;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

/**
 * Tools that work on the logged-in customer's data.
 *
 * The customer id is NOT a tool parameter: it comes from ToolContext, which our server fills.
 * So the LLM can never look at or change another customer's orders.
 */
@Component
public class CustomerTools {

    // Tools that change data. The agent loop pauses and asks the user before running these.
    public static final Set<String> SENSITIVE_TOOLS = Set.of("issue_refund", "create_replacement", "cancel_order");

    private final SupportService supportService;
    private final ToolValidator validator;
    // Ignore extra fields the LLM may add to the arguments.
    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public CustomerTools(SupportService supportService, ToolValidator validator) {
        this.supportService = supportService;
        this.validator = validator;
    }

    @Tool(name = "get_my_orders", description = "List all orders of the current customer with id, product, amount, status and dates.")
    public List<Map<String, Object>> getMyOrders(ToolContext context) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (CustomerOrder order : supportService.getOrders(customerId(context))) {
            list.add(toMap(order));
        }
        return list;
    }

    @Tool(name = "get_order_details", description = "Get full details of one order of the current customer.")
    public Map<String, Object> getOrderDetails(@ToolParam(description = "Order id, for example 1003") Long orderId,
                                               ToolContext context) {
        if (orderId == null) {
            throw new ToolException("orderId is required");
        }
        return toMap(supportService.getOrder(customerId(context), orderId));
    }

    @Tool(name = "get_past_tickets", description = "Get this customer's previous support tickets (past refunds, replacements, escalations).")
    public List<Map<String, Object>> getPastTickets(ToolContext context) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Ticket ticket : supportService.getPastTickets(customerId(context))) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("ticketId", ticket.getId());
            map.put("orderId", ticket.getOrderId());
            map.put("type", ticket.getType());
            map.put("status", ticket.getStatus());
            map.put("summary", ticket.getSummary());
            map.put("date", ticket.getCreatedAt().toLocalDate().toString());
            list.add(map);
        }
        return list;
    }

    @Tool(name = "issue_refund", description = "SENSITIVE. Refund money for a DELIVERED order. Check order details and the refund policy first. "
            + "The customer must approve this action.")
    public Map<String, Object> issueRefund(@ToolParam(description = "Order id") Long orderId,
                                           @ToolParam(description = "Amount in rupees, not more than the order amount") BigDecimal amount,
                                           @ToolParam(description = "Short reason") String reason,
                                           ToolContext context) {
        RefundInput input = validator.check(new RefundInput(orderId, amount, reason));
        Refund refund = supportService.issueRefund(customerId(context), input.orderId(), input.amount(), input.reason());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("refundId", refund.getId());
        result.put("orderId", refund.getOrderId());
        result.put("amount", refund.getAmount());
        result.put("message", "Refund created. Money reaches the original payment method in 5-7 working days.");
        return result;
    }

    @Tool(name = "create_replacement", description = "SENSITIVE. Send a free replacement for a DELIVERED order (damaged or wrong item). "
            + "Check stock first. The customer must approve this action.")
    public Map<String, Object> createReplacement(@ToolParam(description = "Order id") Long orderId,
                                                 @ToolParam(description = "Short reason") String reason,
                                                 ToolContext context) {
        ReplacementInput input = validator.check(new ReplacementInput(orderId, reason));
        CustomerOrder newOrder = supportService.createReplacement(customerId(context), input.orderId(), input.reason());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("replacementOrderId", newOrder.getId());
        result.put("product", newOrder.getProduct().getName());
        result.put("message", "Replacement order placed. It ships in 1-2 days.");
        return result;
    }

    @Tool(name = "cancel_order", description = "SENSITIVE. Cancel an order that is not shipped yet (status PLACED). Full refund is automatic. "
            + "The customer must approve this action.")
    public Map<String, Object> cancelOrder(@ToolParam(description = "Order id") Long orderId,
                                           @ToolParam(description = "Short reason") String reason,
                                           ToolContext context) {
        CancelInput input = validator.check(new CancelInput(orderId, reason));
        CustomerOrder order = supportService.cancelOrder(customerId(context), input.orderId(), input.reason());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("orderId", order.getId());
        result.put("refundAmount", order.getAmount());
        result.put("message", "Order cancelled. Full refund in 5-7 working days.");
        return result;
    }

    @Tool(name = "escalate_to_human", description = "Create a ticket for a human support agent when you cannot solve the problem "
            + "(for example: outside the return window, unclear case, or the customer asks for a human).")
    public Map<String, Object> escalateToHuman(@ToolParam(description = "Order id, if the issue is about an order", required = false) Long orderId,
                                               @ToolParam(description = "Summary of the problem for the human agent") String summary,
                                               ToolContext context) {
        EscalateInput input = validator.check(new EscalateInput(orderId, summary));
        Ticket ticket = supportService.escalate(customerId(context), input.orderId(), input.summary());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("ticketId", ticket.getId());
        result.put("message", "A human agent will reply within 24 hours.");
        return result;
    }

    /**
     * Checks a sensitive action BEFORE we ask the customer to approve it.
     * Runs the same validation and business rules as the real tool, but changes nothing.
     * Returns null if the action is allowed, otherwise the reason it is not.
     * (So the customer is never asked to approve something that would fail anyway.)
     */
    public String precheck(String toolName, String argsJson, Long customerId) {
        try {
            String json = (argsJson == null || argsJson.isBlank()) ? "{}" : argsJson;
            switch (toolName) {
                case "issue_refund" -> {
                    RefundInput input = validator.check(objectMapper.readValue(json, RefundInput.class));
                    supportService.checkCanRefund(customerId, input.orderId(), input.amount());
                }
                case "create_replacement" -> {
                    ReplacementInput input = validator.check(objectMapper.readValue(json, ReplacementInput.class));
                    supportService.checkCanReplace(customerId, input.orderId());
                }
                case "cancel_order" -> {
                    CancelInput input = validator.check(objectMapper.readValue(json, CancelInput.class));
                    supportService.checkCanCancel(customerId, input.orderId());
                }
                default -> {
                    return null;
                }
            }
            return null;
        } catch (ToolException e) {
            return e.getMessage();
        } catch (Exception e) {
            return "Invalid input for " + toolName + ": " + e.getMessage();
        }
    }

    private Long customerId(ToolContext context) {
        Object id = context.getContext().get("customerId");
        if (id == null) {
            throw new ToolException("No customer is selected.");
        }
        return (Long) id;
    }

    private Map<String, Object> toMap(CustomerOrder order) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("orderId", order.getId());
        map.put("productId", order.getProduct().getId());
        map.put("product", order.getProduct().getName());
        map.put("category", order.getProduct().getCategory());
        map.put("quantity", order.getQuantity());
        map.put("amount", order.getAmount());
        map.put("status", order.getStatus().name());
        map.put("orderDate", order.getOrderDate().toString());
        map.put("deliveredDate", order.getDeliveredDate() == null ? null : order.getDeliveredDate().toString());
        return map;
    }
}
