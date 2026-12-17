import type { Approval } from '../types';

interface Props {
  approval: Approval;
  disabled: boolean;
  onDecide: (approved: boolean) => void;
}

// Human-in-the-loop: the agent waits here until the user approves or rejects.
export default function ApprovalCard({ approval, disabled, onDecide }: Props) {
  return (
    <div className="approval-card">
      <div className="approval-title">🔐 Approval needed</div>
      <div className="approval-summary">{approval.summary}</div>
      <div className="muted small">
        Tool: <code>{approval.toolName}</code> · {JSON.stringify(approval.args)}
      </div>

      {approval.decision ? (
        <div className={approval.decision === 'approved' ? 'decision green' : 'decision red'}>
          You {approval.decision} this action.
        </div>
      ) : (
        <div className="approval-buttons">
          <button className="btn primary" disabled={disabled} onClick={() => onDecide(true)}>
            Approve
          </button>
          <button className="btn" disabled={disabled} onClick={() => onDecide(false)}>
            Reject
          </button>
        </div>
      )}
    </div>
  );
}
