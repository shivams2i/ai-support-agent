package com.shopeasy.agent.service;

import com.shopeasy.agent.entity.OrderStatus;
import com.shopeasy.agent.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Business rules are checked in Java, so the LLM cannot break them.
 * Uses the seeded demo data (see DataSeeder).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SupportServiceTest {

    @Autowired
    SupportService service;
    @Autowired
    OrderRepository orderRepository;

    @Test
    void refundWorksInsideReturnWindow() {
        service.issueRefund(1L, 1001L, new BigDecimal("2499"), "damaged");
        assertThat(orderRepository.findById(1001L).orElseThrow().getStatus()).isEqualTo(OrderStatus.REFUNDED);
    }

    @Test
    void refundBlockedOutsideReturnWindow() {
        assertThatThrownBy(() -> service.issueRefund(1L, 1003L, new BigDecimal("3499"), "late"))
                .isInstanceOf(ToolException.class).hasMessageContaining("return window");
    }

    @Test
    void refundCannotBeMoreThanOrderAmount() {
        assertThatThrownBy(() -> service.issueRefund(1L, 1001L, new BigDecimal("99999"), "damaged"))
                .isInstanceOf(ToolException.class).hasMessageContaining("more than");
    }

    @Test
    void cannotRefundTwice() {
        service.issueRefund(1L, 1001L, new BigDecimal("100"), "damaged");
        assertThatThrownBy(() -> service.issueRefund(1L, 1001L, new BigDecimal("100"), "again"))
                .isInstanceOf(ToolException.class);
    }

    @Test
    void cannotTouchAnotherCustomersOrder() {
        assertThatThrownBy(() -> service.issueRefund(1L, 1005L, new BigDecimal("100"), "not mine"))
                .isInstanceOf(ToolException.class).hasMessageContaining("not found");
    }

    @Test
    void replacementBlockedWhenOutOfStock() {
        assertThatThrownBy(() -> service.createReplacement(1L, 1002L, "broken"))
                .isInstanceOf(ToolException.class).hasMessageContaining("out of stock");
    }

    @Test
    void replacementCreatesNewOrder() {
        var newOrder = service.createReplacement(1L, 1001L, "broken");
        assertThat(newOrder.getStatus()).isEqualTo(OrderStatus.PLACED);
        assertThat(orderRepository.findById(1001L).orElseThrow().getStatus()).isEqualTo(OrderStatus.REPLACED);
    }

    @Test
    void cancelOnlyBeforeShipping() {
        service.cancelOrder(1L, 1004L, "changed mind");
        assertThat(orderRepository.findById(1004L).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);

        // Priya's order 1006 is already SHIPPED
        assertThatThrownBy(() -> service.cancelOrder(2L, 1006L, "too slow"))
                .isInstanceOf(ToolException.class).hasMessageContaining("SHIPPED");
    }
}
