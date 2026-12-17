import { useCallback, useEffect, useState } from 'react';
import { getJson } from '../api';
import type { AgentRun, TraceEvent } from '../types';

// Observability page: every run with steps, tokens and latency; click a run to see each LLM/tool call.
export default function TracesPage() {
  const [runs, setRuns] = useState<AgentRun[]>([]);
  const [selected, setSelected] = useState<AgentRun | null>(null);
  const [events, setEvents] = useState<TraceEvent[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setRuns(await getJson<AgentRun[]>('/api/runs'));
    } catch {
      setError('Could not load runs.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const openRun = async (run: AgentRun) => {
    setSelected(run);
    setEvents([]);
    try {
      setEvents(await getJson<TraceEvent[]>(`/api/runs/${run.id}/events`));
    } catch {
      setError('Could not load trace events.');
    }
  };

  const totalTokens = runs.reduce((sum, r) => sum + r.promptTokens + r.completionTokens, 0);
  const llmEvents = events.filter((e) => e.type === 'LLM');

  return (
    <div className="traces">
      <div className="traces-head">
        <h2>Traces</h2>
        <span className="muted">
          {runs.length} runs · {totalTokens.toLocaleString()} tokens
        </span>
        <button className="btn small" onClick={load} disabled={loading}>
          {loading ? 'Loading…' : 'Refresh'}
        </button>
      </div>
      {error && <div className="error-box">{error}</div>}

      <div className="traces-body">
        <table className="table runs-table">
          <thead>
            <tr>
              <th>Started</th>
              <th>Message</th>
              <th>Status</th>
              <th>Steps</th>
              <th>Tokens (in/out)</th>
              <th>Time</th>
            </tr>
          </thead>
          <tbody>
            {runs.map((r) => (
              <tr key={r.id} onClick={() => openRun(r)} className={selected?.id === r.id ? 'selected' : ''}>
                <td className="small">{r.startedAt.replace('T', ' ').slice(0, 19)}</td>
                <td>{r.userMessage}</td>
                <td>
                  <span className={`badge ${statusColor(r.status)}`}>{r.status}</span>
                </td>
                <td>{r.steps}</td>
                <td>
                  {r.promptTokens}/{r.completionTokens}
                </td>
                <td>{r.endedAt ? seconds(r.startedAt, r.endedAt) : '-'}</td>
              </tr>
            ))}
          </tbody>
        </table>

        {selected && (
          <div className="trace-detail">
            <h3>Run details</h3>
            <div className="muted small">
              {llmEvents.length} LLM calls · avg LLM latency{' '}
              {llmEvents.length ? Math.round(llmEvents.reduce((s, e) => s + e.latencyMs, 0) / llmEvents.length) : 0} ms
              {selected.error ? ` · error: ${selected.error}` : ''}
            </div>
            {events.map((e) => (
              <div key={e.id} className={`trace-event ${e.success ? '' : 'failed'}`}>
                <div>
                  <span className="badge">{e.type}</span> <strong>{e.name}</strong>{' '}
                  <span className="muted small">
                    step {e.step} · {e.latencyMs} ms
                    {e.type === 'LLM' ? ` · ${e.promptTokens} in / ${e.completionTokens} out tokens` : ''}
                  </span>
                </div>
                {e.input && <pre className="json">IN: {e.input}</pre>}
                {e.output && <pre className="json">OUT: {e.output}</pre>}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function statusColor(status: string) {
  if (status === 'COMPLETED') return 'green';
  if (status === 'FAILED' || status === 'BLOCKED') return 'red';
  if (status === 'WAITING_APPROVAL') return 'orange';
  return 'blue';
}

function seconds(start: string, end: string) {
  return ((new Date(end).getTime() - new Date(start).getTime()) / 1000).toFixed(1) + ' s';
}
