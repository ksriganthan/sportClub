import type { SkillType } from '../api/types';

/** Bis zu zwei Initialen, z. B. "Lionel Messi" -> "LM". */
export function initials(name?: string | null): string {
  const parts = String(name ?? '').trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  return parts.slice(0, 2).map(w => w[0]).join('').toUpperCase();
}

/** Stabiler Farbton (0–359) pro Name, damit Initialen-Avatare unterscheidbar sind. */
export function hueOf(name?: string | null): number {
  return [...String(name ?? '')].reduce((h, c) => (h * 31 + c.charCodeAt(0)) % 360, 0);
}

const numberFormat = new Intl.NumberFormat('de-CH', { maximumFractionDigits: 1 });
const moneyFormat = new Intl.NumberFormat('de-CH', { minimumFractionDigits: 0, maximumFractionDigits: 2 });

export function fmtNumber(v: number | null | undefined): string {
  return v == null || Number.isNaN(v) ? '–' : numberFormat.format(v);
}

/** Teamwerte sind in Millionen gespeichert. */
export function fmtMoney(v: number | string | null | undefined): string {
  if (v == null || v === '') return '–';
  const n = Number(v);
  return Number.isNaN(n) ? '–' : `${moneyFormat.format(n)} Mio.`;
}

export const SKILL_LABELS: Record<SkillType, string> = {
  Attack: 'Angriff',
  Defence: 'Verteidigung',
  Keeper: 'Torhüter',
  Mental: 'Mental',
  Technic: 'Technik',
  Physic: 'Physis'
};

export const SKILL_ORDER: SkillType[] = ['Attack', 'Technic', 'Mental', 'Physic', 'Defence', 'Keeper'];

export function skillLabel(type: SkillType | string): string {
  return SKILL_LABELS[type as SkillType] ?? String(type);
}

/** Farbstufe für Skill-Werte (0–100). */
export function levelTone(level: number): 'high' | 'mid' | 'low' {
  return level >= 80 ? 'high' : level < 50 ? 'low' : 'mid';
}
