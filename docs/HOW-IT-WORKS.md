# How the code works (study guide)

Read the files in this order. Each one is short.

1. `entity/` + `config/DataSeeder.java`: the data. 3 customers, 8 products, 9 orders, 6 policies.
2. `service/SupportService.java`: the **business rules**. Refund only if delivered and within 30 days,
   refund ≤ order amount, no double refund, replacement needs stock, cancel only if PLACED.
3. `tools/PublicTools.java`, `tools/CustomerTools.java`: the **tools** the LLM can call. Each `@Tool`
   method has a name and description; Spring AI turns it into a JSON schema for Gemini.
4. `agent/AgentService.java`: **the agent loop** (the most important file).
5. `agent/Guardrails.java`, `agent/TraceService.java`: safety and observability.
6. `controller/ChatController.java`: the SSE endpoints.
7. Frontend: `api.ts` (stream reader) → `components/ChatPage.tsx` (handles each event type).

## The loop in plain words (`runLoop`)

```
repeat:
    if user pressed Stop      -> finish STOPPED
    if step == 8              -> finish FAILED (step limit)
    step = step + 1
    ask Gemini (with all messages + the tool list), stream the text to the browser
    if Gemini did NOT ask for tools -> this is the final answer -> finish COMPLETED
    for each tool Gemini asked for:
        if it is sensitive (refund/replace/cancel):
            if the business rules say no -> give the error to Gemini (no approval asked)
            else -> send "approval_required", PAUSE, return
        else run it, send the result to the browser, keep the result for Gemini
    add the tool results to the messages and go round again
```

On Approve, `resumeRun` runs (or skips) the paused tool and calls the same loop again.

## Events sent to the browser

`run_started` → `step_started` → `token`… → `llm_usage` → `tool_call` → `tool_result` →
(`approval_required` and the stream ends) → … → `final` → `done`.
Errors: `error` (with Retry), `guardrail`, `stopped`.

## Questions the interviewer may ask (and short answers)

- **Why a custom loop and not Spring AI's automatic tool calling?** I need to pause for approval, stream each
  step, limit steps and measure each call. Automatic mode hides the loop.
- **How do you stop infinite loops?** `agent.max-steps` (8). Test: `AgentLoopTest.stopsAtStepLimit`.
- **What if the LLM tries to refund someone else's order?** It can't: customer id comes from `ToolContext`
  (server side), and `findByIdAndCustomerId` only finds the customer's own orders.
- **What if the LLM ignores the policy?** `SupportService` throws `ToolException`, the error goes back to the
  LLM, and it has to explain. The money never moves.
- **Prompt injection?** 1) regex filter blocks obvious attacks before the LLM, 2) system prompt says user and
  tool text is data, 3) output check hides the system prompt, 4) the real protection is points 2 and 3 above.
- **How does Stop work?** The browser aborts the fetch and calls `/api/chat/stop`. The loop checks
  `stopRequested` between chunks and steps; closing the Java stream cancels the Gemini request.
- **Where is memory?** Chat messages are saved per conversation (reload old chats), and the last tickets of
  the customer are added to the system prompt (cross-session memory). Tool `get_past_tickets` too.
- **How do you measure cost / latency?** `trace_events`: tokens in/out and ms per LLM call and tool call.
  Traces page in the UI.
- **Why check the rules before approval?** The first live eval showed the agent trying a refund outside the
  30-day window. Without the precheck the customer would be asked to approve something impossible.
- **Why did you change the model?** Google returned 404 "no longer available to new users" for
  gemini-2.5-flash. It's one config value (`GEMINI_MODEL`).
- **What would you improve?** Real login, store pending approvals in DB/Redis, vector search for
  policies, OpenTelemetry export, rate limiting per user, cheaper model for simple questions (model routing).

## Small changes you could be asked to make live

- Add a tool, for example `track_order(orderId)`: add a `@Tool` method in `CustomerTools`. That's all; the
  loop picks it up automatically.
- Make a tool need approval: add its name to `CustomerTools.SENSITIVE_TOOLS`.
- Change the step limit: `AGENT_MAX_STEPS` env var.
- Change the return window: `SupportService.RETURN_WINDOW_DAYS`.
