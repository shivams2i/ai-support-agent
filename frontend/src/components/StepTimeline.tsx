import { useState } from 'react';
import type { Step } from '../types';
import ToolResultCard from './ToolResultCard';

// Agent transparency: shows every step, the tools it called, inputs and results.
export default function StepTimeline({ steps, running }: { steps: Step[]; running: boolean }) {
  const [open, setOpen] = useState(true);
  const toolSteps = steps.filter((s) => s.tools.length > 0);
  if (toolSteps.length === 0 && !running) return null;

  return (
    <div className="timeline">
      <button className="timeline-toggle" onClick={() => setOpen(!open)}>
        {open ? '▾' : '▸'} Agent steps ({toolSteps.length})
      </button>
      {open && (
        <ol className="timeline-list">
          {toolSteps.map((step) => (
            <li key={step.step} className="timeline-step">
              <div className="step-head">
                Step {step.step}
                {step.latencyMs !== undefined && (
                  <span className="muted small">
                    {' '}
                    · LLM {step.latencyMs} ms · {step.tokens ?? 0} tokens
                  </span>
                )}
              </div>
              {step.text && <div className="step-thought">💭 {step.text}</div>}
              {step.tools.map((tool) => (
                <div key={tool.id} className="tool-item">
                  <div className="tool-head">
                    🔧 <code>{tool.name}</code>
                    <span className="muted small"> {JSON.stringify(tool.args)}</span>
                    {tool.result === undefined ? (
                      <span className="muted small">
                        {' '}
                        {tool.needsApproval ? '· waiting for approval' : '· running…'}
                      </span>
                    ) : (
                      tool.latencyMs !== undefined && <span className="muted small"> · {tool.latencyMs} ms</span>
                    )}
                  </div>
                  {tool.result !== undefined && <ToolResultCard name={tool.name} ok={tool.ok} result={tool.result} />}
                </div>
              ))}
            </li>
          ))}
        </ol>
      )}
    </div>
  );
}
