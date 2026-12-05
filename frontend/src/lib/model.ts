import type { RawCoach, RawPlayer, RawSkill, RawStadium, RawTeam, Ref, SkillType } from '../api/types';
import { SKILL_ORDER } from './format';

export interface PlayerSkillView {
  type: SkillType;
  level: number;
}

export interface PlayerView {
  id: number;
  name: string;
  imageUrl?: string | null;
  imageSource?: string | null;
  teamId?: number;
  teamName?: string;
  coachName?: string;
  rank: number;
  total: number;
  average: number;
  skills: PlayerSkillView[];
}

export interface TeamView {
  id: number;
  name: string;
  netWorth: number;
  stadium?: string;
  city?: string;
  coaches: string[];
  players: PlayerView[];
}

export interface ClubModel {
  players: PlayerView[]; // nach Rang sortiert (Gesamt-Skill absteigend)
  teams: TeamView[];
  playerById: Map<number, PlayerView>;
}

const round1 = (v: number) => Math.round(v * 10) / 10;

function resolve<T>(ref: Ref<T> | null | undefined, byId: Map<number, T>): T | undefined {
  if (ref == null) return undefined;
  return typeof ref === 'number' ? byId.get(ref) : ref;
}

/**
 * Baut aus GET /teams und GET /skills ein flaches Modell für die UI: Spieler mit Team, Trainer,
 * Rang und Skills. Summe und Schnitt werden wie im StatsService berechnet (Summe aller Skill-Level).
 */
export function buildClubModel(rawTeams: RawTeam[], rawSkills: RawSkill[]): ClubModel {
  const skillType = new Map(rawSkills.map(s => [s.skillID, s.skill]));

  // Trainer und Stadien kommen als volles Objekt oder (bei Wiederholung) nur als ID
  const coaches = new Map<number, RawCoach>();
  const stadiums = new Map<number, RawStadium>();
  for (const t of rawTeams) {
    for (const c of t.coaches ?? []) if (typeof c === 'object') coaches.set(c.coachID, c);
    if (t.stadium && typeof t.stadium === 'object') stadiums.set(t.stadium.stadiumID, t.stadium);
  }
  const coachOfPlayer = new Map<number, string>();
  for (const c of coaches.values()) for (const p of c.players ?? []) coachOfPlayer.set(p.playerID, c.name);

  const toPlayer = (p: RawPlayer, team: RawTeam): PlayerView => {
    const skills = (p.skills ?? [])
      .map(ps => ({ type: skillType.get(ps.key.skillID), level: ps.skillLevel ?? 0 }))
      .filter((s): s is PlayerSkillView => s.type !== undefined)
      .sort((a, b) => SKILL_ORDER.indexOf(a.type) - SKILL_ORDER.indexOf(b.type));
    const total = skills.reduce((sum, s) => sum + s.level, 0);
    return {
      id: p.playerID,
      name: p.name,
      imageUrl: p.imageUrl,
      imageSource: p.imageSource,
      teamId: team.teamID,
      teamName: team.name,
      // Trainer laut Spieler; sonst der (erste) Trainer seines aktuellen Teams
      coachName: coachOfPlayer.get(p.playerID)
        ?? (team.coaches ?? []).map(c => resolve(c, coaches)?.name).find(n => !!n),
      rank: 0,
      total,
      average: skills.length ? round1(total / skills.length) : 0,
      skills
    };
  };

  const teams: TeamView[] = rawTeams.map(t => {
    const stadium = resolve(t.stadium, stadiums);
    return {
      id: t.teamID,
      name: t.name,
      netWorth: Number(t.netWorth),
      stadium: stadium?.name,
      city: stadium?.ort,
      coaches: (t.coaches ?? []).map(c => resolve(c, coaches)?.name).filter((n): n is string => !!n),
      players: (t.players ?? []).map(p => toPlayer(p, t))
    };
  });

  const players = teams.flatMap(t => t.players)
    .sort((a, b) => b.total - a.total || a.name.localeCompare(b.name, 'de'));
  players.forEach((p, i) => { p.rank = i + 1; });
  teams.forEach(t => t.players.sort((a, b) => a.rank - b.rank));

  return { players, teams, playerById: new Map(players.map(p => [p.id, p])) };
}
