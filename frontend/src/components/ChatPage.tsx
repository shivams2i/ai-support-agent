import { useCallback, useEffect, useRef, useState } from 'react';
import { getJson, postJson, streamPost } from '../api';
import type {
  AgentEvent,
  AssistantTurn,
  Conversation,
  Customer,
  Order,
  SavedMessage,
  Step,
  Ticket,
  Turn,
} from '../types';
import ApprovalCard from './ApprovalCard';
import OrdersPanel from './OrdersPanel';
import StepTimeline from './StepTimeline';

const EXAMPLES = [
  'My headphones arrived broken. What can you do?',
  'I want to cancel my power bank order.',
  'My smart watch stopped working, I want a replacement.',
  'Can I return my running shoes?',
];

let nextTurnId = 1;

export default function ChatPage() {
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [customerId, setCustomerId] = useState<number | null>(null);
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [conversationId, setConversationId] = useState<string | null>(null);
  const [orders, setOrders] = useState<Order[]>([]);
  const [tickets, setTickets] = useState<Ticket[]>([]);
  const [turns, setTurns] = useState<Turn[]>([]);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);

  const abortRef = useRef<AbortController | null>(null);
  const runIdRef = useRef<string | null>(null);
  const bottomRef = useRef<HTMLDivElement | null>(null);

  // ---------- loading data

  const loadCustomers = useCallback(async () => {
    setLoadError(null);
    try {
      const list = await getJson<Customer[]>('/api/customers');
      setCustomers(list);
      if (list.length > 0) setCustomerId((current) => current ?? list[0].id);
    } catch {
      setLoadError('Cannot reach the backend. Is it running?');
    }
  }, []);

  const loadCustomerData = useCallback(async (id: number) => {
    try {
      const [o, t, c] = await Promise.all([
        getJson<Order[]>(`/api/customers/${id}/orders`),
        getJson<Ticket[]>(`/api/customers/${id}/tickets`),
        getJson<Conversation[]>(`/api/customers/${id}/conversations`),
      ]);
      setOrders(o);
      setTickets(t);
      setConversations(c);
    } catch {
      setLoadError('Could not load customer data.');
    }
  }, []);

  useEffect(() => {
    loadCustomers();
  }, [loadCustomers]);

  useEffect(() => {
    if (customerId !== null) loadCustomerData(customerId);
  }, [customerId, loadCustomerData]);

  // Switching customer starts a fresh chat.
  const changeCustomer = (id: number) => {
    setCustomerId(id);
    setTurns([]);
    setConversationId(null);
  };

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [turns]);

  // ---------- updating the current assistant turn

  const updateTurn = (turnId: number, change: (turn: AssistantTurn) => AssistantTurn) => {
    setTurns((all) => all.map((t) => (t.id === turnId && t.role === 'assistant' ? change(t) : t)));
  };

  const updateStep = (turn: AssistantTurn, stepNumber: number, change: (step: Step) => Step): AssistantTurn => {
    const steps = turn.steps.some((s) => s.step === stepNumber)
      ? turn.steps
      : [...turn.steps, { step: stepNumber, text: '', tools: [] }];
    return { ...turn, steps: steps.map((s) => (s.step === stepNumber ? change(s) : s)) };
  };

  // Applies one event from the agent stream to the turn.
  const handleEvent = (turnId: number, event: AgentEvent) => {
    switch (event.type) {
      case 'run_started':
        runIdRef.current = event.runId;
        setConversationId(event.conversationId);
        updateTurn(turnId, (t) => ({ ...t, runId: event.runId }));
        break;
      case 'step_started':
        updateTurn(turnId, (t) => updateStep(t, event.step, (s) => s));
        break;
      case 'token':
        updateTurn(turnId, (t) => updateStep(t, event.step, (s) => ({ ...s, text: s.text + event.text })));
        break;
      case 'llm_usage':
        updateTurn(turnId, (t) =>
          updateStep(t, event.step, (s) => ({
            ...s,
            latencyMs: event.latencyMs,
            tokens: event.promptTokens + event.completionTokens,
          })),
        );
        break;
      case 'tool_call':
        updateTurn(turnId, (t) =>
          updateStep(t, event.step, (s) => ({
            ...s,
            tools: [...s.tools, { id: event.toolCallId, name: event.name, args: event.args, needsApproval: event.needsApproval }],
          })),
        );
        break;
      case 'tool_result':
        updateTurn(turnId, (t) =>
          updateStep(t, event.step, (s) => ({
            ...s,
            tools: s.tools.map((tool) =>
              tool.id === event.toolCallId ? { ...tool, ok: event.ok, result: event.result, latencyMs: event.latencyMs } : tool,
            ),
          })),
        );
        break;
      case 'approval_required':
        updateTurn(turnId, (t) => ({
          ...t,
          status: 'waiting',
          approval: { runId: event.runId, toolName: event.toolName, summary: event.summary, args: event.args },
        }));
        break;
      case 'guardrail':
        updateTurn(turnId, (t) => ({ ...t, guardrail: event.message }));
        break;
      case 'final':
        updateTurn(turnId, (t) => ({ ...t, finalText: event.text }));
        break;
      case 'stopped':
        updateTurn(turnId, (t) => ({ ...t, status: 'stopped' }));
        break;
      case 'error':
        updateTurn(turnId, (t) => ({ ...t, status: 'error', error: event.message }));
        break;
      case 'done':
        updateTurn(turnId, (t) => ({
          ...t,
          status:
            event.status === 'BLOCKED'
              ? 'blocked'
              : event.status === 'STOPPED'
                ? 'stopped'
                : event.status === 'FAILED'
                  ? 'error'
                  : 'done',
          tokens: event.promptTokens + event.completionTokens,
        }));
        break;
    }
  };

  // Runs one stream request and handles network errors / Stop.
  const runStream = async (turnId: number, path: string, body: unknown) => {
    const controller = new AbortController();
    abortRef.current = controller;
    setBusy(true);
    try {
      await streamPost(path, body, (event) => handleEvent(turnId, event), controller.signal);
    } catch (e) {
      if (controller.signal.aborted) {
        updateTurn(turnId, (t) => ({ ...t, status: 'stopped' }));
      } else {
        updateTurn(turnId, (t) => ({ ...t, status: 'error', error: (e as Error).message || 'Network error' }));
      }
    } finally {
      abortRef.current = null;
      setBusy(false);
      // Mark a turn that ended without a "done" (for example a dropped connection).
      updateTurn(turnId, (t) => (t.status === 'running' ? { ...t, status: 'error', error: 'Connection closed.' } : t));
      if (customerId !== null) loadCustomerData(customerId);
    }
  };

  // ---------- user actions

  const send = async (text: string) => {
    const message = text.trim();
    if (!message || busy || customerId === null) return;
    setInput('');
    const turnId = nextTurnId++;
    setTurns((all) => [
      ...all,
      { id: nextTurnId++, role: 'user', text: message },
      { id: turnId, role: 'assistant', userText: message, steps: [], status: 'running' },
    ]);
    await runStream(turnId, '/api/chat', { customerId, conversationId, message });
  };

  const decide = async (turn: AssistantTurn, approved: boolean) => {
    if (!turn.approval) return;
    updateTurn(turn.id, (t) => ({
      ...t,
      status: 'running',
      approval: t.approval && { ...t.approval, decision: approved ? 'approved' : 'rejected' },
    }));
    await runStream(turn.id, '/api/chat/approve', { runId: turn.approval.runId, approved });
  };

  const stop = async () => {
    const runId = runIdRef.current;
    abortRef.current?.abort();
    if (runId) {
      try {
        await postJson('/api/chat/stop', { runId });
      } catch {
        // the run may already be finished
      }
    }
  };

  const retry = (turn: AssistantTurn) => send(turn.userText);

  const newChat = () => {
    setTurns([]);
    setConversationId(null);
  };

  const openConversation = async (conversation: Conversation) => {
    if (busy) return;
    try {
      const messages = await getJson<SavedMessage[]>(`/api/conversations/${conversation.id}/messages`);
      setConversationId(conversation.id);
      let lastUserText = '';
      setTurns(
        messages.map((m): Turn => {
          if (m.role === 'user') {
            lastUserText = m.content;
            return { id: nextTurnId++, role: 'user', text: m.content };
          }
          return { id: nextTurnId++, role: 'assistant', userText: lastUserText, steps: [], status: 'done', finalText: m.content };
        }),
      );
    } catch {
      setLoadError('Could not load the conversation.');
    }
  };

  // ---------- render

  const customer = customers.find((c) => c.id === customerId);

  return (
    <div className="chat-layout">
      <aside className="side-panel left">
        <label className="small muted">Logged in as (demo)</label>
        <select
          value={customerId ?? ''}
          disabled={busy}
          onChange={(e) => changeCustomer(Number(e.target.value))}
        >
          {customers.map((c) => (
            <option key={c.id} value={c.id}>
              {c.name} ({c.tier})
            </option>
          ))}
        </select>
        {customer && <div className="muted small">{customer.email} · {customer.city}</div>}

        <button className="btn full" onClick={newChat} disabled={busy}>
          + New chat
        </button>

        <h3>Past chats</h3>
        {conversations.length === 0 && <div className="muted small">No chats yet.</div>}
        {conversations.map((c) => (
          <button
            key={c.id}
            className={c.id === conversationId ? 'conv active' : 'conv'}
            onClick={() => openConversation(c)}
            disabled={busy}
          >
            {c.title}
          </button>
        ))}
      </aside>

      <main className="chat-main">
        {loadError && (
          <div className="error-box">
            {loadError}{' '}
            <button className="btn small" onClick={loadCustomers}>
              Retry
            </button>
          </div>
        )}

        <div className="messages">
          {turns.length === 0 && (
            <div className="empty">
              <h2>ShopEasy Support Agent</h2>
              <p className="muted">
                The agent looks up your orders, checks store policy and stock, and fixes the problem. Refunds,
                replacements and cancellations wait for your approval.
              </p>
              <div className="examples">
                {EXAMPLES.map((e) => (
                  <button key={e} className="example" onClick={() => send(e)} disabled={busy || !customer}>
                    {e}
                  </button>
                ))}
              </div>
            </div>
          )}

          {turns.map((turn) =>
            turn.role === 'user' ? (
              <div key={turn.id} className="bubble user">
                {turn.text}
              </div>
            ) : (
              <AssistantBubble
                key={turn.id}
                turn={turn}
                busy={busy}
                onDecide={(approved) => decide(turn, approved)}
                onRetry={() => retry(turn)}
              />
            ),
          )}
          <div ref={bottomRef} />
        </div>

        <form
          className="composer"
          onSubmit={(e) => {
            e.preventDefault();
            send(input);
          }}
        >
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Describe your problem, e.g. 'My order 1001 arrived damaged'"
            maxLength={1000}
            disabled={busy}
          />
          {busy ? (
            <button type="button" className="btn danger" onClick={stop}>
              ■ Stop
            </button>
          ) : (
            <button type="submit" className="btn primary" disabled={!input.trim()}>
              Send
            </button>
          )}
        </form>
      </main>

      <OrdersPanel orders={orders} tickets={tickets} />
    </div>
  );
}

interface BubbleProps {
  turn: AssistantTurn;
  busy: boolean;
  onDecide: (approved: boolean) => void;
  onRetry: () => void;
}

function AssistantBubble({ turn, busy, onDecide, onRetry }: BubbleProps) {
  const lastStep = turn.steps[turn.steps.length - 1];
  // While running, show the text being streamed in the latest step.
  const liveText = lastStep && lastStep.tools.length === 0 ? lastStep.text : '';
  const text = turn.finalText ?? liveText;

  return (
    <div className="bubble assistant">
      <StepTimeline steps={turn.steps} running={turn.status === 'running'} />

      {turn.guardrail && <div className="guardrail">🛡 Blocked by guardrail: {turn.guardrail}</div>}

      {turn.approval && <ApprovalCard approval={turn.approval} disabled={busy} onDecide={onDecide} />}

      {text && <div className="answer">{text}</div>}

      {turn.status === 'running' && (
        <div className="thinking">
          <span className="spinner" /> Agent is working{lastStep ? ` (step ${lastStep.step})` : ''}…
        </div>
      )}
      {turn.status === 'stopped' && <div className="muted small">⏹ Stopped.</div>}
      {turn.status === 'error' && (
        <div className="error-box">
          {turn.error ?? 'Something went wrong.'}{' '}
          <button className="btn small" onClick={onRetry} disabled={busy}>
            Retry
          </button>
        </div>
      )}
      {turn.status === 'done' && turn.tokens !== undefined && turn.tokens > 0 && (
        <div className="muted small">{turn.tokens} tokens</div>
      )}
    </div>
  );
}
