import { formatRs } from '../api';

// "Generative UI": show each tool result as a small card or table instead of raw JSON.
// eslint-disable-next-line @typescript-eslint/no-explicit-any
type Data = any;

interface Props {
  name: string;
  ok?: boolean;
  result: Data;
}

export default function ToolResultCard({ name, ok, result }: Props) {
  if (ok === false || (result && result.error)) {
    return <div className="tool-error">⚠ {result?.error ?? String(result)}</div>;
  }

  switch (name) {
    case 'get_my_orders':
      return <OrdersTable orders={result as Data[]} />;

    case 'get_order_details':
      return (
        <div className="mini-card">
          <strong>Order #{result.orderId}</strong> · {result.product}
          <div className="muted">
            {formatRs(result.amount)} · <StatusBadge status={result.status} /> · ordered {result.orderDate}
            {result.deliveredDate ? ` · delivered ${result.deliveredDate}` : ''}
          </div>
        </div>
      );

    case 'check_stock':
      return (
        <div className="mini-card">
          {result.name}:{' '}
          <span className={result.inStock ? 'badge green' : 'badge red'}>
            {result.inStock ? `${result.stock} in stock` : 'Out of stock'}
          </span>
        </div>
      );

    case 'search_policy':
      if (!result.found) return <div className="muted">No policy found. {result.hint}</div>;
      return (
        <div>
          {(result.policies as Data[]).map((p) => (
            <div className="mini-card" key={p.title}>
              <strong>📄 {p.title}</strong>
              <div className="muted small">{p.content}</div>
            </div>
          ))}
        </div>
      );

    case 'get_past_tickets':
      if (!result.length) return <div className="muted">No past tickets.</div>;
      return (
        <ul className="ticket-list">
          {(result as Data[]).map((t) => (
            <li key={t.ticketId}>
              <span className="badge">{t.type}</span> {t.date}: {t.summary}
            </li>
          ))}
        </ul>
      );

    case 'issue_refund':
    case 'create_replacement':
    case 'cancel_order':
    case 'escalate_to_human':
      return <div className="success-card">✅ {result.message}</div>;

    default:
      return <pre className="json">{JSON.stringify(result, null, 2)}</pre>;
  }
}

function OrdersTable({ orders }: { orders: Data[] }) {
  if (!orders?.length) return <div className="muted">No orders.</div>;
  return (
    <table className="table">
      <thead>
        <tr>
          <th>Order</th>
          <th>Product</th>
          <th>Amount</th>
          <th>Status</th>
        </tr>
      </thead>
      <tbody>
        {orders.map((o) => (
          <tr key={o.orderId}>
            <td>#{o.orderId}</td>
            <td>{o.product}</td>
            <td>{formatRs(o.amount)}</td>
            <td>
              <StatusBadge status={o.status} />
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

export function StatusBadge({ status }: { status: string }) {
  const color: Record<string, string> = {
    DELIVERED: 'green',
    PLACED: 'blue',
    SHIPPED: 'blue',
    REFUNDED: 'orange',
    REPLACED: 'orange',
    CANCELLED: 'red',
  };
  return <span className={`badge ${color[status] ?? ''}`}>{status}</span>;
}
