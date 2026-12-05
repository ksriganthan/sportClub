import { useEffect, useRef, useState, type ReactNode } from 'react';
import { AlertTriangle, Loader2, X } from 'lucide-react';
import { hueOf, initials, levelTone } from '../lib/format';

/** Rundes Spielerbild; ohne Bild oder bei Ladefehler erscheinen farbige Initialen. */
export function Avatar({ name, imageUrl, size = 36 }: { name: string; imageUrl?: string | null; size?: number }) {
  const [failed, setFailed] = useState(false);
  useEffect(() => setFailed(false), [imageUrl]);
  const showImage = !!imageUrl && !failed;
  return (
    <span className="avatar" style={{ width: size, height: size, fontSize: size * 0.38, ['--h' as string]: hueOf(name) }}
      title={name} aria-hidden="true">
      {showImage
        ? <img src={imageUrl!} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setFailed(true)} />
        : initials(name)}
    </span>
  );
}

export function SkillBar({ label, value, max = 100, hint }: { label: ReactNode; value: number; max?: number; hint?: ReactNode }) {
  const pct = Math.max(0, Math.min(100, (value / max) * 100));
  return (
    <div className="skillbar">
      <div className="skillbar-row">
        <span className="skillbar-label">{label}</span>
        {hint && <span className="muted small">{hint}</span>}
        <strong className="tabular">{value}</strong>
      </div>
      <div className="bar" role="meter" aria-valuemin={0} aria-valuemax={max} aria-valuenow={value}
        aria-label={typeof label === 'string' ? label : undefined}>
        <i className={`tone-${levelTone((value / max) * 100)}`} style={{ width: `${pct}%` }} />
      </div>
    </div>
  );
}

export function Card({ title, actions, children, className = '' }:
  { title?: ReactNode; actions?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={`card ${className}`}>
      {(title || actions) && (
        <header className="card-head">
          {title && <h2>{title}</h2>}
          {actions && <div className="card-actions">{actions}</div>}
        </header>
      )}
      {children}
    </section>
  );
}

export function Spinner({ label }: { label?: string }) {
  return <span className="spinner-inline"><Loader2 className="spin" size={16} aria-hidden="true" />{label}</span>;
}

export function LoadingState({ label = 'Wird geladen …' }: { label?: string }) {
  return <div className="state"><Spinner label={label} /></div>;
}

export function ErrorState({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  return (
    <div className="state state-error" role="alert">
      <AlertTriangle size={20} aria-hidden="true" />
      <span>{error instanceof Error ? error.message : 'Unbekannter Fehler'}</span>
      {onRetry && <button className="btn" onClick={onRetry}>Erneut versuchen</button>}
    </div>
  );
}

export function Badge({ children, tone = 'neutral' }: { children: ReactNode; tone?: 'neutral' | 'accent' | 'good' | 'warn' }) {
  return <span className={`badge badge-${tone}`}>{children}</span>;
}

/** Seitliches Panel (Details, Formulare). Schliesst mit Esc oder Klick auf den Hintergrund. */
export function Drawer({ open, title, subtitle, onClose, children, footer }: {
  open: boolean; title: ReactNode; subtitle?: ReactNode; onClose: () => void; children: ReactNode; footer?: ReactNode;
}) {
  const panelRef = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
    document.addEventListener('keydown', onKey);
    panelRef.current?.focus();
    return () => document.removeEventListener('keydown', onKey);
  }, [open, onClose]);
  if (!open) return null;
  return (
    <div className="drawer-backdrop" onMouseDown={e => { if (e.target === e.currentTarget) onClose(); }}>
      <div className="drawer" role="dialog" aria-modal="true" aria-label={typeof title === 'string' ? title : undefined}
        tabIndex={-1} ref={panelRef}>
        <header className="drawer-head">
          <div className="drawer-title">{title}{subtitle && <div className="muted small">{subtitle}</div>}</div>
          <button className="icon-btn" onClick={onClose} aria-label="Schliessen"><X size={18} /></button>
        </header>
        <div className="drawer-body">{children}</div>
        {footer && <footer className="drawer-foot">{footer}</footer>}
      </div>
    </div>
  );
}

export function Field({ label, hint, children }: { label: string; hint?: ReactNode; children: ReactNode }) {
  return (
    <label className="field">
      <span className="field-label">{label}</span>
      {children}
      {hint && <span className="field-hint">{hint}</span>}
    </label>
  );
}

export function FormError({ error }: { error: unknown }) {
  if (!error) return null;
  return <div className="form-error" role="alert">{error instanceof Error ? error.message : String(error)}</div>;
}

export function Kpi({ label, value, icon }: { label: string; value: ReactNode; icon: ReactNode }) {
  return (
    <div className="kpi">
      <span className="kpi-icon" aria-hidden="true">{icon}</span>
      <div>
        <div className="kpi-value tabular">{value}</div>
        <div className="kpi-label">{label}</div>
      </div>
    </div>
  );
}
