import { useState } from 'react';
import { MapPin, UserRound } from 'lucide-react';
import { useClub, useTeamStats } from '../api/hooks';
import { fmtMoney, fmtNumber } from '../lib/format';
import { Avatar, Drawer, ErrorState, LoadingState } from '../components/ui';

export function TeamsPage({ onOpenPlayer }: { onOpenPlayer: (id: number) => void }) {
  const { model, isLoading, error, refetch } = useClub();
  const stats = useTeamStats();
  const [openTeam, setOpenTeam] = useState<number | null>(null);

  if (isLoading) return <LoadingState />;
  if (error || !model) return <ErrorState error={error} onRetry={refetch} />;

  const statsById = new Map((stats.data ?? []).map(s => [s.teamID, s]));
  const team = model.teams.find(t => t.id === openTeam);

  return (
    <div className="page">
      <div className="team-grid">
        {model.teams.map(t => {
          const s = statsById.get(t.id);
          const best = t.players[0];
          return (
            <button key={t.id} className="team-card" onClick={() => setOpenTeam(t.id)}>
              <div className="team-card-head">
                <span className="team-crest" aria-hidden="true">{t.name.replace(/^(FC|CF|RC|RCD|UD|SD|CD|SD|Real|Club)\s+/i, '').slice(0, 2).toUpperCase()}</span>
                <div>
                  <h3>{t.name}</h3>
                  <span className="muted small"><MapPin size={12} aria-hidden="true" /> {t.stadium ?? '–'}{t.city ? `, ${t.city}` : ''}</span>
                </div>
              </div>
              <dl className="team-stats">
                <div><dt>Spieler</dt><dd className="tabular">{t.players.length}</dd></div>
                <div><dt>Ø Skill</dt><dd className="tabular">{fmtNumber(s?.averageSkill)}</dd></div>
                <div><dt>Wert</dt><dd className="tabular">{fmtMoney(t.netWorth)}</dd></div>
              </dl>
              <div className="team-card-foot">
                <span className="muted small"><UserRound size={12} aria-hidden="true" /> {t.coaches.join(', ') || '–'}</span>
                {best && <span className="best"><Avatar name={best.name} imageUrl={best.imageUrl} size={22} />{best.name}</span>}
              </div>
            </button>
          );
        })}
      </div>

      <Drawer open={!!team} onClose={() => setOpenTeam(null)} title={team?.name ?? ''}
        subtitle={team ? `${team.stadium ?? '–'} · Trainer: ${team.coaches.join(', ') || '–'} · ${fmtMoney(team.netWorth)}` : undefined}>
        {team && (
          <ol className="rank-list">
            {team.players.map(p => (
              <li key={p.id}>
                <button className="rank-row" onClick={() => { setOpenTeam(null); onOpenPlayer(p.id); }}>
                  <span className="rank-no tabular">{p.rank}</span>
                  <Avatar name={p.name} imageUrl={p.imageUrl} size={32} />
                  <span className="rank-main"><span className="rank-name">{p.name}</span>
                    <span className="muted small">Ø {fmtNumber(p.average)}</span></span>
                  <strong className="tabular">{p.total}</strong>
                </button>
              </li>
            ))}
            {team.players.length === 0 && <li className="muted">Keine Spieler.</li>}
          </ol>
        )}
      </Drawer>
    </div>
  );
}
