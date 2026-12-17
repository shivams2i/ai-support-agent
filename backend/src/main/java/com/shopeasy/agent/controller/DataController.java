package com.shopeasy.agent.controller;

import com.shopeasy.agent.entity.*;
import com.shopeasy.agent.repository.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Read-only endpoints for the UI (customer picker, orders panel, past conversations, traces).
@RestController
@RequestMapping("/api")
public class DataController {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final TicketRepository ticketRepository;
    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final AgentRunRepository runRepository;
    private final TraceEventRepository traceEventRepository;

    public DataController(CustomerRepository customerRepository, OrderRepository orderRepository,
                          TicketRepository ticketRepository, ConversationRepository conversationRepository,
                          ChatMessageRepository chatMessageRepository, AgentRunRepository runRepository,
                          TraceEventRepository traceEventRepository) {
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.ticketRepository = ticketRepository;
        this.conversationRepository = conversationRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.runRepository = runRepository;
        this.traceEventRepository = traceEventRepository;
    }

    @GetMapping("/customers")
    public List<Customer> customers() {
        return customerRepository.findAll();
    }

    @GetMapping("/customers/{id}/orders")
    public List<CustomerOrder> orders(@PathVariable Long id) {
        return orderRepository.findByCustomerIdOrderByOrderDateDesc(id);
    }

    @GetMapping("/customers/{id}/tickets")
    public List<Ticket> tickets(@PathVariable Long id) {
        return ticketRepository.findTop10ByCustomerIdOrderByCreatedAtDesc(id);
    }

    @GetMapping("/customers/{id}/conversations")
    public List<Conversation> conversations(@PathVariable Long id) {
        return conversationRepository.findByCustomerIdOrderByCreatedAtDesc(id);
    }

    @GetMapping("/conversations/{id}/messages")
    public List<ChatMessage> messages(@PathVariable String id) {
        return chatMessageRepository.findByConversationIdOrderByIdAsc(id);
    }

    @GetMapping("/runs")
    public List<AgentRun> runs() {
        return runRepository.findTop50ByOrderByStartedAtDesc();
    }

    @GetMapping("/runs/{id}/events")
    public List<TraceEvent> runEvents(@PathVariable String id) {
        return traceEventRepository.findByRunIdOrderByIdAsc(id);
    }
}
