import { useEffect, useState, type FormEvent } from 'react';
import { ArrowRightLeft, ExternalLink, Pencil, Trash2 } from 'lucide-react';
import type { SkillType } from '../api/types';
import { useDeletePlayer, useSavePlayer, useTransfer, type PlayerInput } from '../api/hooks';
import type { ClubModel, PlayerView } from '../lib/model';
import { fmtMoney, fmtNumber, SKILL_ORDER, skillLabel } from '../lib/format';
import { Avatar, Badge, Drawer, Field, FormError, SkillBar } from './ui';

type Mode = 'view' | 'edit' | 'transfer';

/** Details eines Spielers; Admins können ihn hier bearbeiten, transferieren oder löschen. */
export function PlayerDrawer({ playerId, model, isAdmin, onClose }: {
  playerId: number | null; model: ClubModel; isAdmin: boolean; onClose: () => void;
}) {
  const [mode, setMode] = useState<Mode>('view');
  const player = playerId == null ? undefined : model.playerById.get(playerId);
  useEffect(() => setMode('view'), [playerId]);

  if (playerId == null) return null;
  if (!player) {
    return <Drawer open title="Spieler nicht gefunden" onClose={onClose}><p className="muted">Der Spieler existiert nicht mehr.</p></Drawer>;
  }

  return (
    <Drawer open onClose={onClose}
      title={<span className="drawer-player"><Avatar name={player.name} imageUrl={player.imageUrl} size={48} />{player.name}</span>}
      subtitle={`${player.teamName ?? 'Ohne Team'} · Rang ${player.rank} von ${model.players.length}`}>
      {mode === 'view' && <PlayerDetails player={player} isAdmin={isAdmin} onMode={setMode} onDeleted={onClose} />}
      {mode === 'edit' && <PlayerForm model={model} player={player} onDone={() => setMode('view')} />}
      {mode === 'transfer' && <TransferForm model={model} player={player} onDone={() => setMode('view')} />}
    </Drawer>
  );
}

function PlayerDetails({ player, isAdmin, onMode, onDeleted }: {
  player: PlayerView; isAdmin: boolean; onMode: (m: Mode) => void; onDeleted: () => void;
}) {
  const del = useDeletePlayer();
  const remove = () => {
    if (window.confirm(`${player.name} wirklich löschen? Das lässt sich nicht rückgängig machen.`)) {
      del.mutate(player.id, { onSuccess: onDeleted });
    }
  };
  return (
    <>
      <dl className="facts">
        <div><dt>Team</dt><dd>{player.teamName ?? '–'}</dd></div>
        <div><dt>Trainer</dt><dd>{player.coachName ?? '–'}</dd></div>
        <div><dt>Gesamt</dt><dd className="tabular">{player.total}</dd></div>
        <div><dt>Ø Skill</dt><dd className="tabular">{fmtNumber(player.average)}</dd></div>
      </dl>
      <h3 className="section-title">Skills</h3>
      {player.skills.length === 0 && <p className="muted">Keine Skills erfasst.</p>}
      {player.skills.map(s => <SkillBar key={s.type} label={skillLabel(s.type)} value={s.level} />)}
      {player.imageSource && (
        <a className="credit" href={player.imageSource} target="_blank" rel="noopener noreferrer">
          Bildquelle: Wikipedia / Wikimedia Commons <ExternalLink size={12} aria-hidden="true" />
        </a>
      )}
      {isAdmin && (
        <div className="drawer-actions">
          <button className="btn" onClick={() => onMode('edit')}><Pencil size={15} aria-hidden="true" />Bearbeiten</button>
          <button className="btn" onClick={() => onMode('transfer')}><ArrowRightLeft size={15} aria-hidden="true" />Transfer</button>
          <button className="btn btn-danger" onClick={remove} disabled={del.isPending}><Trash2 size={15} aria-hidden="true" />Löschen</button>
        </div>
      )}
      <FormError error={del.error} />
    </>
  );
}

/** Anlegen (ohne player) oder Bearbeiten. Ein Teamwechsel nach dem Anlegen geht über den Transfer. */
export function PlayerForm({ model, player, onDone }: { model: ClubModel; player?: PlayerView; onDone: () => void }) {
  const save = useSavePlayer();
  const [name, setName] = useState(player?.name ?? '');
  const [teamId, setTeamId] = useState<number | ''>(player?.teamId ?? '');
  const [imageUrl, setImageUrl] = useState(player?.imageUrl ?? '');
  const [imageSource, setImageSource] = useState(player?.imageSource ?? '');
  const [skills, setSkills] = useState<Partial<Record<SkillType, number>>>(
    () => Object.fromEntries((player?.skills ?? []).map(s => [s.type, s.level]))
  );

  const toggle = (type: SkillType, on: boolean) => setSkills(prev => {
    const next = { ...prev };
    if (on) next[type] = prev[type] ?? 50; else delete next[type];
    return next;
  });

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const input: PlayerInput = {
      name: name.trim(),
      teamId: player ? undefined : Number(teamId),
      imageUrl: imageUrl.trim() || undefined,
      imageSource: imageSource.trim() || undefined,
      skills
    };
    save.mutate({ id: player?.id, input }, { onSuccess: onDone });
  };

  return (
    <form className="form" onSubmit={submit}>
      <Field label="Name"><input value={name} onChange={e => setName(e.target.value)} required maxLength={100} /></Field>
      {player
        ? <Field label="Team" hint="Teamwechsel über „Transfer“, damit die Ablöse verbucht wird."><input value={player.teamName ?? ''} disabled /></Field>
        : (
          <Field label="Team">
            <select value={teamId} onChange={e => setTeamId(e.target.value ? Number(e.target.value) : '')} required>
              <option value="">Team wählen …</option>
              {model.teams.map(t => <option key={t.id} value={t.id}>{t.name}</option>)}
            </select>
          </Field>
        )}
      <fieldset className="skills-edit">
        <legend className="field-label">Skills (0–100)</legend>
        {SKILL_ORDER.map(type => {
          const on = skills[type] !== undefined;
          return (
            <div key={type} className={`skill-edit ${on ? '' : 'off'}`}>
              <label className="check">
                <input type="checkbox" checked={on} onChange={e => toggle(type, e.target.checked)} />
                {skillLabel(type)}
              </label>
              <input type="range" min={0} max={100} value={skills[type] ?? 50} disabled={!on}
                aria-label={`${skillLabel(type)} Level`}
                onChange={e => setSkills(prev => ({ ...prev, [type]: Number(e.target.value) }))} />
              <input type="number" min={0} max={100} value={skills[type] ?? ''} disabled={!on} className="num"
                aria-label={`${skillLabel(type)} Wert`}
                onChange={e => setSkills(prev => ({ ...prev, [type]: Math.max(0, Math.min(100, Number(e.target.value))) }))} />
            </div>
          );
        })}
      </fieldset>
      <Field label="Bild-URL (optional)" hint="Nur Bilder von Wikimedia (upload./thumb.wikimedia.org) werden angezeigt.">
        <input value={imageUrl} onChange={e => setImageUrl(e.target.value)} placeholder="https://upload.wikimedia.org/…" />
      </Field>
      <Field label="Bildquelle (optional)">
        <input value={imageSource} onChange={e => setImageSource(e.target.value)} placeholder="https://en.wikipedia.org/wiki/…" />
      </Field>
      <FormError error={save.error} />
      <div className="drawer-actions">
        <button className="btn btn-primary" disabled={save.isPending}>{player ? 'Speichern' : 'Spieler anlegen'}</button>
        <button type="button" className="btn btn-ghost" onClick={onDone}>Abbrechen</button>
      </div>
    </form>
  );
}

function TransferForm({ model, player, onDone }: { model: ClubModel; player: PlayerView; onDone: () => void }) {
  const transfer = useTransfer();
  const targets = model.teams.filter(t => t.id !== player.teamId);
  const [targetTeamId, setTarget] = useState<number | ''>('');
  const [fee, setFee] = useState('');
  const target = model.teams.find(t => t.id === targetTeamId);
  const feeNum = Number(fee);
  const total = fee && !Number.isNaN(feeNum) ? feeNum * 1.02 : undefined;

  const submit = (e: FormEvent) => {
    e.preventDefault();
    transfer.mutate({ playerId: player.id, targetTeamId: Number(targetTeamId), fee: feeNum }, { onSuccess: onDone });
  };

  return (
    <form className="form" onSubmit={submit}>
      <p className="muted">Das Zielteam zahlt die Ablöse plus 2 % Bearbeitungsgebühr; {player.teamName ?? 'das abgebende Team'} erhält die Ablöse.</p>
      <Field label="Zielteam">
        <select value={targetTeamId} onChange={e => setTarget(e.target.value ? Number(e.target.value) : '')} required>
          <option value="">Team wählen …</option>
          {targets.map(t => <option key={t.id} value={t.id}>{t.name} ({fmtMoney(t.netWorth)})</option>)}
        </select>
      </Field>
      <Field label="Ablösesumme (Mio.)">
        <input type="number" min={0} step="0.01" value={fee} onChange={e => setFee(e.target.value)} required />
      </Field>
      {target && total !== undefined && (
        <div className="callout">
          Kosten für {target.name}: <strong>{fmtMoney(total)}</strong> · verfügbar {fmtMoney(target.netWorth)}{' '}
          {total > target.netWorth && <Badge tone="warn">reicht nicht</Badge>}
        </div>
      )}
      <FormError error={transfer.error} />
      <div className="drawer-actions">
        <button className="btn btn-primary" disabled={transfer.isPending}>Transfer ausführen</button>
        <button type="button" className="btn btn-ghost" onClick={onDone}>Abbrechen</button>
      </div>
    </form>
  );
}
