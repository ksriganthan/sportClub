import { useState } from 'react';
import { Activity, Shield, Sparkles, Users, Wallet } from 'lucide-react';
import { apiGet } from '../api/client';
import { useClub, useSkillStats, useTeamStats } from '../api/hooks';
import { fmtMoney, fmtNumber, skillLabel } from '../lib/format';
import { Avatar, Card, ErrorState, Kpi, LoadingState, SkillBar, Spinner } from '../components/ui';

export function DashboardPage({ onOpenPlayer }: { onOpenPlayer: (id: number) => void }) {
  const { model, isLoading, error, refetch } = useClub();
  const teamStats = useTeamStats();
  const skillStats = useSkillStats();

  if (isLoading) return <LoadingState />;
  if (error || !model) return <ErrorState error={error} onRetry={refetch} />;

  const avgSkill = model.players.length
    ? model.players.reduce((s, p) => s + p.average, 0) / model.players.length : 0;
  const totalWorth = model.teams.reduce((s, t) => s + t.netWorth, 0);
  const top = model.players.slice(0, 10);
  const maxTotal = Math.max(1, ...top.map(p => p.total));
  const teams = [...(teamStats.data ?? [])].sort((a, b) => b.averageSkill - a.averageSkill);

  return (
    <div className="page">
      <div className="kpis">
        <Kpi label="Teams" value={model.teams.length} icon={<Shield size={20} />} />
        <Kpi label="Spieler" value={model.players.length} icon={<Users size={20} />} />
        <Kpi label="Ø Skill pro Spieler" value={fmtNumber(avgSkill)} icon={<Activity size={20} />} />
        <Kpi label="Gesamtwert aller Teams" value={fmtMoney(totalWorth)} icon={<Wallet size={20} />} />
      </div>

      <div className="grid-2">
        <Card title="Top 10 Spieler" actions={<span className="muted small">Summe aller Skills</span>}>
          <ol className="rank-list">
            {top.map(p => (
              <li key={p.id}>
                <button className="rank-row" onClick={() => onOpenPlayer(p.id)}>
                  <span className="rank-no tabular">{p.rank}</span>
                  <Avatar name={p.name} imageUrl={p.imageUrl} size={34} />
                  <span className="rank-main">
                    <span className="rank-name">{p.name}</span>
                    <span className="muted small">{p.teamName}</span>
                    <span className="bar bar-thin"><i style={{ width: `${(p.total / maxTotal) * 100}%` }} /></span>
                  </span>
                  <strong className="tabular">{p.total}</strong>
                </button>
              </li>
            ))}
          </ol>
        </Card>

        <div className="stack">
          <SummaryCard />
          <Card title="Skills im Schnitt" actions={<span className="muted small">Bestwert</span>}>
            {skillStats.isLoading && <LoadingState />}
            {skillStats.error && <ErrorState error={skillStats.error} />}
            {[...(skillStats.data ?? [])].sort((a, b) => b.averageLevel - a.averageLevel).map(s => (
              <SkillBar key={s.skillID} label={skillLabel(s.skill)} value={s.averageLevel}
                hint={s.bestPlayer ? `${s.bestPlayer} (${s.bestLevel})` : undefined} />
            ))}
          </Card>
        </div>
      </div>

      <Card title="Teams nach Ø Skill">
        {teamStats.isLoading && <LoadingState />}
        {teamStats.error && <ErrorState error={teamStats.error} />}
        <div className="team-bars">
          {teams.map((t, i) => (
            <div key={t.teamID} className="team-bar">
              <span className="rank-no tabular">{i + 1}</span>
              <span className="team-bar-name">{t.name}</span>
              <span className="bar"><i style={{ width: `${t.averageSkill}%` }} /></span>
              <strong className="tabular">{fmtNumber(t.averageSkill)}</strong>
              <span className="muted small team-bar-meta">{t.playerCount} Spieler · {fmtMoney(t.netWorth)}</span>
            </div>
          ))}
        </div>
      </Card>
    </div>
  );
}

/** KI-Kommentar zur Statistik (GET /stats/summary), nur auf Knopfdruck, weil jeder Aufruf Tokens kostet. */
function SummaryCard() {
  const [state, setState] = useState<{ busy: boolean; text?: string; error?: string }>({ busy: false });
  const run = async () => {
    setState({ busy: true });
    try {
      const r = await apiGet<{ summary: string }>('/stats/summary');
      setState({ busy: false, text: r.summary });
    } catch (e) {
      setState({ busy: false, error: e instanceof Error ? e.message : 'Fehler' });
    }
  };
  return (
    <Card title={<><Sparkles size={16} aria-hidden="true" /> KI-Kommentar</>}
      actions={<button className="btn btn-sm" onClick={run} disabled={state.busy}>
        {state.text || state.error ? 'Neu erzeugen' : 'Erzeugen'}</button>}>
      {state.busy && <Spinner label="Claude schreibt …" />}
      {state.text && <p className="summary">{state.text}</p>}
      {state.error && <p className="text-bad">{state.error}</p>}
      {!state.busy && !state.text && !state.error &&
        <p className="muted">Kurzer Kommentar von Claude zu Rangliste, Teams und Skills.</p>}
    </Card>
  );
}
