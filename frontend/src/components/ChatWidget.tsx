import { useEffect, useRef, useState, type FormEvent, type KeyboardEvent } from 'react';
import { Bot, ChevronDown, Lightbulb, MessageCircle, RotateCcw, Send, Wrench } from 'lucide-react';
import { apiStream, ApiError } from '../api/client';
import type { AgentAnswer, AgentExchange } from '../api/types';
import { readSse } from '../lib/sse';
import { renderMarkdown } from '../lib/markdown';
import { fmtNumber } from '../lib/format';

// Muss zu AgentController passen
const MAX_HISTORY = 5;
const MAX_QUESTION = 500;

const EXAMPLES = [
  'Wer ist der beste Spieler?',
  'Welches Team hat den höchsten Durchschnitt?',
  'Wie gut ist Ronaldo im Angriff?',
  'In welchem Skill sind die Spieler am schwächsten?'
];

type Step =
  | { kind: 'thinking'; text: string }
  | { kind: 'tool'; id: string; tool: string; input: Record<string, unknown>; status: 'running' | 'ok' | 'error'; result?: string };

export interface Turn {
  id: number;
  question: string;
  steps: Step[];
  answer?: string;
  error?: string;
  meta?: { toolCalls: number; inputTokens: number; outputTokens: number };
}

function argsOf(input: Record<string, unknown>): string {
  const e = Object.entries(input ?? {});
  return e.length ? e.map(([k, v]) => `${k}=${JSON.stringify(v)}`).join(', ') : 'ohne Parameter';
}

export function resultSummary(result?: string): string {
  try {
    const parsed = JSON.parse(result ?? '');
    if (Array.isArray(parsed)) return parsed.length === 1 ? '1 Eintrag' : `${parsed.length} Einträge`;
  } catch { /* kein JSON */ }
  return 'fertig';
}

function pretty(s?: string): string {
  try { return JSON.stringify(JSON.parse(s ?? ''), null, 2); } catch { return s ?? ''; }
}

/** Aufklappbarer Chat mit dem Agenten; zeigt Denken, Tool-Aufrufe und Ergebnisse live (SSE). */
export function ChatWidget() {
  const [open, setOpen] = useState(false);
  const [unread, setUnread] = useState(false);
  const [turns, setTurns] = useState<Turn[]>([]);
  const [input, setInput] = useState('');
  const [busy, setBusy] = useState(false);
  const logRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const openRef = useRef(open);
  openRef.current = open;

  useEffect(() => {
    if (open) {
      setUnread(false);
      inputRef.current?.focus();
    }
  }, [open]);

  useEffect(() => {
    logRef.current?.scrollTo({ top: logRef.current.scrollHeight, behavior: 'smooth' });
  }, [turns, open]);

  const update = (id: number, fn: (t: Turn) => Turn) => setTurns(prev => prev.map(t => (t.id === id ? fn(t) : t)));

  const ask = async (raw: string) => {
    const question = raw.trim();
    if (!question || busy) return;
    const history: AgentExchange[] = turns
      .filter(t => t.answer)
      .map(t => ({ question: t.question, answer: t.answer! }))
      .slice(-MAX_HISTORY);
    const id = Date.now();
    setTurns(prev => [...prev, { id, question, steps: [] }]);
    setInput('');
    setBusy(true);

    const handlers: Record<string, (d: any) => void> = {
      thinking: d => update(id, t => ({ ...t, steps: [...t.steps, { kind: 'thinking', text: d.text }] })),
      tool_call: d => update(id, t => ({
        ...t, steps: [...t.steps, { kind: 'tool', id: d.id, tool: d.tool, input: d.input, status: 'running' }]
      })),
      tool_result: d => update(id, t => ({
        ...t,
        steps: t.steps.map(s => (s.kind === 'tool' && s.id === d.id
          ? { ...s, status: d.error ? 'error' : 'ok', result: d.result } : s))
      })),
      answer: (d: AgentAnswer) => update(id, t => ({
        ...t,
        answer: d.answer,
        meta: { toolCalls: d.toolCalls.length, inputTokens: d.inputTokens, outputTokens: d.outputTokens }
      })),
      error: d => update(id, t => ({ ...t, error: d.error }))
    };

    let gotResult = false;
    try {
      const response = await apiStream('/agent/stream', { question, history });
      await readSse(response, (event, data) => {
        if (event === 'answer' || event === 'error') gotResult = true;
        handlers[event]?.(data);
      });
      if (!gotResult) handlers.error({ error: 'Verbindung abgebrochen' });
    } catch (e) {
      handlers.error({ error: e instanceof ApiError || e instanceof Error ? e.message : 'Anfrage fehlgeschlagen' });
    } finally {
      setBusy(false);
      if (!openRef.current) setUnread(true);
    }
  };

  const submit = (e: FormEvent) => {
    e.preventDefault();
    ask(input);
  };

  const onKey = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    // Enter sendet, Shift+Enter macht eine neue Zeile
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      ask(input);
    }
    if (e.key === 'Escape') setOpen(false);
  };

  return (
    <div className={`chat-widget ${open ? 'is-open' : ''}`}>
      <section className="chat-panel" role="dialog" aria-label="Assistent" hidden={!open}>
        <header className="chat-head">
          <span className="chat-avatar" aria-hidden="true"><Bot size={18} /></span>
          <div className="chat-title">
            <strong>Assistent</strong>
            <span className="small">Claude Haiku · holt Zahlen per Tool-Aufruf</span>
          </div>
          <button className="icon-btn on-accent" onClick={() => setTurns([])} disabled={busy || turns.length === 0}
            title="Neuer Chat" aria-label="Neuer Chat"><RotateCcw size={16} /></button>
          <button className="icon-btn on-accent" onClick={() => setOpen(false)} title="Minimieren" aria-label="Chat minimieren">
            <ChevronDown size={18} />
          </button>
        </header>

        <div className="chat-log" ref={logRef} aria-live="polite">
          {turns.length === 0 && (
            <div className="chat-empty">
              <p>Frag mich zu Spielern, Teams und Skills. Welche Tools ich aufrufe, siehst du direkt im Verlauf.</p>
              <div className="chips">
                {EXAMPLES.map(q => <button key={q} className="chip" onClick={() => ask(q)}>{q}</button>)}
              </div>
            </div>
          )}
          {turns.map(t => <TurnView key={t.id} turn={t} />)}
        </div>

        <form className="chat-form" onSubmit={submit}>
          <textarea ref={inputRef} rows={1} value={input} maxLength={MAX_QUESTION} onKeyDown={onKey}
            onChange={e => setInput(e.target.value)} placeholder="Frage stellen …" aria-label="Frage an den Assistenten" />
          <button className="btn btn-primary icon-only" disabled={busy || !input.trim()} aria-label="Senden">
            <Send size={16} />
          </button>
        </form>
        {input.length > MAX_QUESTION - 100 && <div className="chat-count">{input.length}/{MAX_QUESTION}</div>}
      </section>

      <button className="chat-launcher" onClick={() => setOpen(o => !o)} aria-expanded={open}
        aria-label={open ? 'Assistent schliessen' : 'Assistent öffnen'}>
        {open ? <ChevronDown size={22} /> : <MessageCircle size={22} />}
        {!open && <span className="chat-launcher-label">Assistent</span>}
        {unread && !open && <span className="chat-unread" aria-label="Neue Antwort" />}
        {busy && !open && <span className="chat-busy" aria-hidden="true" />}
      </button>
    </div>
  );
}

function TurnView({ turn }: { turn: Turn }) {
  const pending = !turn.answer && !turn.error;
  return (
    <div className="turn">
      <div className="msg-user">{turn.question}</div>
      <div className="msg-agent">
        {turn.steps.length > 0 && (
          <ol className="trace" aria-label="Agent-Verlauf">
            {turn.steps.map((s, i) => s.kind === 'thinking'
              ? <li key={i} className="step step-think"><Lightbulb size={13} aria-hidden="true" /><span>{s.text}</span></li>
              : (
                <li key={s.id} className={`step step-tool ${s.status}`}>
                  <div className="step-head">
                    <Wrench size={13} aria-hidden="true" />
                    <code>{s.tool}</code>
                    <span className="step-args">({argsOf(s.input)})</span>
                    <span className="step-status">
                      {s.status === 'running' && <span className="dot-pulse" aria-label="läuft" />}
                      {s.status === 'ok' && `✓ ${resultSummary(s.result)}`}
                      {s.status === 'error' && `✗ ${s.result ?? 'Fehler'}`}
                    </span>
                  </div>
                  {s.status === 'ok' && (
                    <details><summary>Ergebnis anzeigen</summary><pre>{pretty(s.result)}</pre></details>
                  )}
                </li>
              ))}
          </ol>
        )}
        {pending && <div className="answer pending"><span className="dot-pulse" /> Agent arbeitet …</div>}
        {turn.answer && <div className="answer">{renderMarkdown(turn.answer)}</div>}
        {turn.error && <div className="answer text-bad" role="alert">{turn.error}</div>}
        {turn.meta && (
          <div className="meta">
            {turn.meta.toolCalls === 1 ? '1 Tool-Aufruf' : `${turn.meta.toolCalls} Tool-Aufrufe`} ·{' '}
            {fmtNumber(turn.meta.inputTokens)} Tokens rein / {fmtNumber(turn.meta.outputTokens)} raus
          </div>
        )}
      </div>
    </div>
  );
}
