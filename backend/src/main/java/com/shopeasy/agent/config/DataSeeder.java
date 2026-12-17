package com.shopeasy.agent.config;

import com.shopeasy.agent.entity.*;
import com.shopeasy.agent.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Fills the database with demo data the first time the app starts.
 * Dates are relative to today, so the demo cases always work
 * (one order inside the 30-day return window, one outside, one not shipped, ...).
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final PolicyRepository policyRepository;
    private final TicketRepository ticketRepository;

    public DataSeeder(CustomerRepository customerRepository, ProductRepository productRepository,
                      OrderRepository orderRepository, PolicyRepository policyRepository,
                      TicketRepository ticketRepository) {
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.policyRepository = policyRepository;
        this.ticketRepository = ticketRepository;
    }

    @Override
    public void run(String... args) {
        if (customerRepository.count() > 0) {
            return; // already seeded
        }
        LocalDate today = LocalDate.now();

        Customer rahul = customer("Rahul Sharma", "rahul@example.com", "Delhi", "GOLD", today.minusYears(3));
        Customer priya = customer("Priya Patel", "priya@example.com", "Mumbai", "REGULAR", today.minusYears(1));
        Customer arjun = customer("Arjun Mehta", "arjun@example.com", "Bengaluru", "REGULAR", today.minusMonths(4));

        Product headphones = product("Wireless Headphones X200", "Electronics", "2499", 15);
        Product watch = product("Smart Watch Fit Pro", "Electronics", "4999", 0);
        Product tshirts = product("Cotton T-Shirt (Pack of 3)", "Fashion", "899", 40);
        Product pan = product("Non-stick Frying Pan 24cm", "Home & Kitchen", "1299", 8);
        Product shoes = product("Running Shoes Air Lite", "Footwear", "3499", 5);
        Product bottle = product("Steel Water Bottle 1L", "Home & Kitchen", "499", 60);
        Product backpack = product("Laptop Backpack 30L", "Bags", "1799", 12);
        Product powerBank = product("Power Bank 20000mAh", "Electronics", "1999", 3);

        // Rahul: one order for each demo case
        order(rahul, headphones, 1, OrderStatus.DELIVERED, today.minusDays(9), today.minusDays(5));   // replaceable
        order(rahul, watch, 1, OrderStatus.DELIVERED, today.minusDays(14), today.minusDays(10));      // out of stock -> refund
        order(rahul, shoes, 1, OrderStatus.DELIVERED, today.minusDays(50), today.minusDays(45));      // outside 30 days
        order(rahul, powerBank, 1, OrderStatus.PLACED, today.minusDays(1), null);                     // can cancel

        order(priya, pan, 1, OrderStatus.DELIVERED, today.minusDays(6), today.minusDays(3));
        order(priya, tshirts, 2, OrderStatus.SHIPPED, today.minusDays(2), null);                      // cannot cancel
        order(priya, backpack, 1, OrderStatus.DELIVERED, today.minusDays(25), today.minusDays(20));

        order(arjun, bottle, 2, OrderStatus.PLACED, today, null);
        order(arjun, headphones, 1, OrderStatus.DELIVERED, today.minusDays(16), today.minusDays(12));

        // A past ticket, so the agent has some memory of Rahul
        Ticket old = new Ticket();
        old.setCustomerId(rahul.getId());
        old.setType("ESCALATION");
        old.setStatus("RESOLVED");
        old.setSummary("Complained about a late delivery. Human agent apologised and gave free express shipping.");
        old.setCreatedAt(LocalDateTime.now().minusDays(60));
        ticketRepository.save(old);

        policy("Return and Refund Policy",
                "Items can be returned within 30 days of delivery. Damaged, defective or wrong items get a free "
                        + "replacement or a full refund, as the customer prefers. If the item is out of stock, give a full "
                        + "refund. Refunds go to the original payment method in 5-7 working days. After 30 days, returns "
                        + "and refunds are not accepted; a human agent can review special cases.",
                "return refund money back damaged broken defective wrong item 30 days");
        policy("Replacement Policy",
                "A replacement is the same product sent again for free. It is possible only within 30 days of "
                        + "delivery and only if the product is in stock. It ships in 1-2 days. If not in stock, offer a refund.",
                "replacement replace exchange damaged broken defective stock");
        policy("Cancellation Policy",
                "Orders can be cancelled only before they are shipped (status PLACED). Cancelled orders get a full "
                        + "refund. Shipped orders cannot be cancelled; the customer can return the item after delivery.",
                "cancel cancellation stop order not shipped");
        policy("Shipping Policy",
                "Delivery takes 3-7 working days. Shipping is free above Rs.499. Gold members get free express "
                        + "shipping (1-3 days).",
                "shipping delivery late delay express track");
        policy("Electronics Warranty",
                "Electronics have a 1-year manufacturer warranty. After the 30-day return window, faults are "
                        + "handled as warranty claims by a human agent.",
                "warranty electronics faulty not working repair guarantee");
        policy("Gold Member Benefits",
                "Gold members get priority support and free express shipping. Refund and return rules are the same "
                        + "for all customers.",
                "gold member benefits priority");
    }

    private Customer customer(String name, String email, String city, String tier, LocalDate since) {
        Customer c = new Customer();
        c.setName(name);
        c.setEmail(email);
        c.setCity(city);
        c.setTier(tier);
        c.setMemberSince(since);
        return customerRepository.save(c);
    }

    private Product product(String name, String category, String price, int stock) {
        Product p = new Product();
        p.setName(name);
        p.setCategory(category);
        p.setPrice(new BigDecimal(price));
        p.setStock(stock);
        return productRepository.save(p);
    }

    private void order(Customer customer, Product product, int qty, OrderStatus status, LocalDate ordered, LocalDate delivered) {
        CustomerOrder o = new CustomerOrder();
        o.setCustomer(customer);
        o.setProduct(product);
        o.setQuantity(qty);
        o.setAmount(product.getPrice().multiply(BigDecimal.valueOf(qty)));
        o.setStatus(status);
        o.setOrderDate(ordered);
        o.setDeliveredDate(delivered);
        orderRepository.save(o);
    }

    private void policy(String title, String content, String keywords) {
        Policy p = new Policy();
        p.setTitle(title);
        p.setContent(content);
        p.setKeywords(keywords);
        policyRepository.save(p);
    }
}
