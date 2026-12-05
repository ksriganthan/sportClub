import { useMemo, useState } from 'react';
import { Plus, Search } from 'lucide-react';
import { useClub } from '../api/hooks';
import { fmtNumber } from '../lib/format';
import type { PlayerView } from '../lib/model';
import { Avatar, Card, Drawer, ErrorState, LoadingState } from '../components/ui';
import { PlayerForm } from '../components/PlayerDrawer';

type Sort = 'rank' | 'name' | 'average';

export function filterPlayers(players: PlayerView[], query: string, teamId: number | '', sort: Sort): PlayerView[] {
  const q = query.trim().toLowerCase();
  const list = players.filter(p =>
    (teamId === '' || p.teamId === teamId) &&
    (!q || p.name.toLowerCase().includes(q) || (p.teamName ?? '').toLowerCase().includes(q)));
  const by: Record<Sort, (a: PlayerView, b: PlayerView) => number> = {
    rank: (a, b) => a.rank - b.rank,
    name: (a, b) => a.name.localeCompare(b.name, 'de'),
    average: (a, b) => b.average - a.average || a.rank - b.rank
  };
  return [...list].sort(by[sort]);
}

export function PlayersPage({ isAdmin, onOpenPlayer }: { isAdmin: boolean; onOpenPlayer: (id: number) => void }) {
  const { model, isLoading, error, refetch } = useClub();
  const [query, setQuery] = useState('');
  const [teamId, setTeamId] = useState<number | ''>('');
  const [sort, setSort] = useState<Sort>('rank');
  const [creating, setCreating] = useState(false);

  const players = useMemo(
    () => (model ? filterPlayers(model.players, query, teamId, sort) : []),
    [model, query, teamId, sort]
  );

  if (isLoading) return <LoadingState />;
  if (error || !model) return <ErrorState error={error} onRetry={refetch} />;
  const maxTotal = Math.max(1, ...model.players.map(p => p.total));

  return (
    <div className="page">
      <div className="toolbar">
        <label className="search">
          <Search size={16} aria-hidden="true" />
          <input type="search" placeholder="Spieler oder Team suchen …" value={query}
            onChange={e => setQuery(e.target.value)} aria-label="Spieler suchen" />
        </label>
        <select value={teamId} onChange={e => setTeamId(e.target.value ? Number(e.target.value) : '')} aria-label="Team filtern">
          <option value="">Alle Teams</option>
          {model.teams.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
        </select>
        <select value={sort} onChange={e => setSort(e.target.value as Sort)} aria-label="Sortierung">
          <option value="rank">Nach Gesamt-Skill</option>
          <option value="average">Nach Ø Skill</option>
          <option value="name">Nach Name</option>
        </select>
        <span className="muted small toolbar-count">{players.length} von {model.players.length}</span>
        {isAdmin && (
          <button className="btn btn-primary" onClick={() => setCreating(true)}>
            <Plus size={16} aria-hidden="true" />Spieler anlegen
          </button>
        )}
      </div>

      <Card className="card-flush">
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th className="num">Rang</th>
                <th>Spieler</th>
                <th className="hide-sm">Team</th>
                <th className="num">Ø</th>
                <th className="num">Gesamt</th>
              </tr>
            </thead>
            <tbody>
              {players.map(p => (
                <tr key={p.id} onClick={() => onOpenPlayer(p.id)} tabIndex={0}
                  onKeyDown={e => { if (e.key === 'Enter') onOpenPlayer(p.id); }}>
                  <td className="num muted tabular">{p.rank}</td>
                  <td>
                    <span className="player-cell">
                      <Avatar name={p.name} imageUrl={p.imageUrl} size={32} />
                      <span>
                        <span className="strong">{p.name}</span>
                        <span className="muted small show-sm">{p.teamName}</span>
                      </span>
                    </span>
                  </td>
                  <td className="hide-sm">{p.teamName}</td>
                  <td className="num tabular">{fmtNumber(p.average)}</td>
                  <td className="num">
                    <span className="total-cell">
                      <span className="bar bar-thin"><i style={{ width: `${(p.total / maxTotal) * 100}%` }} /></span>
                      <strong className="tabular">{p.total}</strong>
                    </span>
                  </td>
                </tr>
              ))}
              {players.length === 0 && (
                <tr><td colSpan={5} className="state">Keine Spieler gefunden.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </Card>

      <Drawer open={creating} title="Spieler anlegen" onClose={() => setCreating(false)}>
        <PlayerForm model={model} onDone={() => setCreating(false)} />
      </Drawer>
    </div>
  );
}
