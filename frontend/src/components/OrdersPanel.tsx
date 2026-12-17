import { formatRs } from '../api';
import type { Order, Ticket } from '../types';
import { StatusBadge } from './ToolResultCard';

interface Props {
  orders: Order[];
  tickets: Ticket[];
}

// Right side panel: the customer's real data, refreshed after each run,
// so you can see the agent's actions (refund, cancel...) change the database.
export default function OrdersPanel({ orders, tickets }: Props) {
  return (
    <aside className="side-panel">
      <h3>Orders</h3>
      {orders.map((o) => (
        <div key={o.id} className="order-row">
          <div>
            <strong>#{o.id}</strong> {o.product.name}
          </div>
          <div className="muted small">
            {formatRs(o.amount)} · <StatusBadge status={o.status} />
            {o.deliveredDate ? ` · delivered ${o.deliveredDate}` : ` · ordered ${o.orderDate}`}
          </div>
        </div>
      ))}

      <h3>Support history (memory)</h3>
      {tickets.length === 0 && <div className="muted small">No tickets yet.</div>}
      {tickets.map((t) => (
        <div key={t.id} className="order-row">
          <span className="badge">{t.type}</span> <span className="muted small">{t.createdAt.slice(0, 10)}</span>
          <div className="small">{t.summary}</div>
        </div>
      ))}
    </aside>
  );
}
