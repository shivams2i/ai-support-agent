// Data from the backend

export interface Customer {
  id: number;
  name: string;
  email: string;
  city: string;
  tier: string;
  memberSince: string;
}

export interface Product {
  id: number;
  name: string;
  category: string;
  price: number;
  stock: number;
}

export interface Order {
  id: number;
  product: Product;
  quantity: number;
  amount: number;
  status: string;
  orderDate: string;
  deliveredDate: string | null;
}

export interface Ticket {
  id: number;
  orderId: number | null;
  type: string;
  summary: string;
  status: string;
  createdAt: string;
}

export interface Conversation {
  id: string;
  title: string;
  createdAt: string;
}

export interface SavedMessage {
  id: number;
  role: 'user' | 'assistant';
  content: string;
  runId: string;
}

export interface AgentRun {
  id: string;
  customerId: number;
  userMessage: string;
  status: string;
  steps: number;
  promptTokens: number;
  completionTokens: number;
  error: string | null;
  startedAt: string;
  endedAt: string | null;
}

export interface TraceEvent {
  id: number;
  step: number;
  type: string;
  name: string;
  input: string | null;
  output: string | null;
  promptTokens: number;
  completionTokens: number;
  latencyMs: number;
  success: boolean;
}

// One live event from the agent stream, for example {type: "token", text: "Hi"}
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export type AgentEvent = { type: string; [key: string]: any };

// What the chat screen shows

export interface ToolItem {
  id: string;
  name: string;
  args: unknown;
  needsApproval: boolean;
  ok?: boolean;
  result?: unknown;
  latencyMs?: number;
}

export interface Step {
  step: number;
  text: string; // text the model wrote in this step
  tools: ToolItem[];
  latencyMs?: number;
  tokens?: number;
}

export interface Approval {
  runId: string;
  toolName: string;
  summary: string;
  args: unknown;
  decision?: 'approved' | 'rejected';
}

export type TurnStatus = 'running' | 'waiting' | 'done' | 'error' | 'stopped' | 'blocked';

export interface UserTurn {
  id: number;
  role: 'user';
  text: string;
}

export interface AssistantTurn {
  id: number;
  role: 'assistant';
  runId?: string;
  userText: string; // the message this turn answers (used by Retry)
  steps: Step[];
  finalText?: string;
  status: TurnStatus;
  error?: string;
  guardrail?: string;
  approval?: Approval;
  tokens?: number;
}

export type Turn = UserTurn | AssistantTurn;
