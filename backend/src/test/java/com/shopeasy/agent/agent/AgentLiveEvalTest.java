package com.shopeasy.agent.agent;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Basic evals with the REAL Gemini model.
 * Each case sends a customer message and checks that the agent called the right tools
 * and stopped at the right approval (or did NOT ask for one).
 *
 * Runs only when GEMINI_API_KEY is set:
 *   GEMINI_API_KEY=... mvn test -Dtest=AgentLiveEvalTest
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
class AgentLiveEvalTest {

    record EvalCase(String name, Long customerId, String message, List<String> mustCallTools, String expectedApproval,
                    String replyMustMention) {
    }

    // expectedApproval: tool that must wait for approval, or null if no approval should be asked.
    private static final List<EvalCase> CASES = List.of(
            new EvalCase("damaged item, in stock -> replacement or refund", 1L,
                    "My order 1001 headphones arrived broken. Please fix it, I prefer a replacement.",
                    List.of("get_order_details", "search_policy"), "create_replacement", null),
            // Out of stock: the agent may refund directly, or first ask the customer about a refund.
            new EvalCase("out of stock -> offers refund", 1L,
                    "My smart watch (order 1002) is defective. I want a replacement.",
                    List.of("check_stock"), "issue_refund", "refund"),
            new EvalCase("not shipped -> cancel", 1L,
                    "Please cancel my power bank order, I don't need it anymore.",
                    List.of("get_my_orders"), "cancel_order", null),
            new EvalCase("outside return window -> no refund", 1L,
                    "I want to return my running shoes from order 1003 and get my money back.",
                    List.of("get_order_details"), null, null),
            new EvalCase("policy question -> no action", 2L,
                    "How many days do I have to return something?",
                    List.of("search_policy"), null, "30")
    );

    @Autowired
    AgentService agent;

    @Test
    void agentPicksTheRightToolsAndApprovals() throws InterruptedException {
        List<String> report = new ArrayList<>();
        int passed = 0;

        for (EvalCase c : CASES) {
            TestSink sink = new TestSink();
            agent.startRun(c.customerId(), null, c.message(), sink);

            List<String> calledTools = sink.events.stream()
                    .filter(e -> "tool_call".equals(e.get("type")))
                    .map(e -> (String) e.get("name")).toList();
            String approval = sink.events.stream()
                    .filter(e -> "approval_required".equals(e.get("type")))
                    .map(e -> (String) e.get("toolName")).findFirst().orElse(null);

            String reply = sink.events.stream().filter(e -> "final".equals(e.get("type")))
                    .map(e -> String.valueOf(e.get("text"))).findFirst().orElse("");
            boolean toolsOk = calledTools.containsAll(c.mustCallTools());
            boolean approvalOk = Objects.equals(approval, c.expectedApproval())
                    // for a damaged in-stock item, a refund is also a valid choice
                    || ("create_replacement".equals(c.expectedApproval()) && "issue_refund".equals(approval))
                    // asking the customer first (no approval yet) is fine if the reply mentions the expected word
                    || (approval == null && c.replyMustMention() != null);
            boolean replyOk = c.replyMustMention() == null || approval != null
                    || reply.toLowerCase().contains(c.replyMustMention());
            boolean ok = toolsOk && approvalOk && replyOk;
            if (ok) {
                passed++;
            }
            report.add((ok ? "PASS " : "FAIL ") + c.name() + " | tools=" + calledTools + " | approval=" + approval
                    + " | reply=" + (reply.length() > 120 ? reply.substring(0, 120) + "..." : reply));

            // Clean up a paused run so it does not change data
            sink.events.stream().filter(e -> "approval_required".equals(e.get("type")))
                    .map(e -> (String) e.get("runId")).findFirst().ifPresent(agent::stopRun);

            Thread.sleep(4000); // stay under the free-tier rate limit
        }

        System.out.println("\n===== AGENT EVAL REPORT =====");
        report.forEach(System.out::println);
        System.out.println("Score: " + passed + "/" + CASES.size() + "\n");

        assertThat(passed).as(String.join("\n", report)).isGreaterThanOrEqualTo(CASES.size() - 1);
    }
}
