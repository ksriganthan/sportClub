import { render, screen } from '@testing-library/react';
import { fmtMoney, fmtNumber, hueOf, initials, levelTone, skillLabel } from './format';
import { SseParser } from './sse';
import { renderMarkdown } from './markdown';
import { buildClubModel } from './model';
import { filterPlayers } from '../pages/PlayersPage';
import { parseRoute } from '../App';
import type { RawSkill, RawTeam } from '../api/types';

describe('format', () => {
  it('bildet Initialen und stabile Farbtöne', () => {
    expect(initials('Lionel Messi')).toBe('LM');
    expect(initials('Neymar')).toBe('N');
    expect(initials('  ')).toBe('?');
    expect(initials(null)).toBe('?');
    expect(hueOf('Messi')).toBe(hueOf('Messi'));
    expect(hueOf('Messi')).toBeGreaterThanOrEqual(0);
    expect(hueOf('Messi')).toBeLessThan(360);
  });

  it('formatiert Geld, Zahlen und Skills', () => {
    expect(fmtMoney(1000)).toMatch(/^1.000 Mio\.$/);   // Tausendertrenner je nach ICU ’ oder '
    expect(fmtMoney('498.5')).toBe('498.5 Mio.');
    expect(fmtMoney(null)).toBe('–');
    expect(fmtNumber(81.84)).toBe('81.8');
    expect(fmtNumber(undefined)).toBe('–');
    expect(skillLabel('Attack')).toBe('Angriff');
    expect(skillLabel('Unbekannt')).toBe('Unbekannt');
    expect(levelTone(85)).toBe('high');
    expect(levelTone(60)).toBe('mid');
    expect(levelTone(30)).toBe('low');
  });
});

describe('SseParser', () => {
  it('setzt Events über Chunk-Grenzen zusammen und ignoriert CR und Kommentare', () => {
    const p = new SseParser();
    expect(p.push('event:tool_call\r\ndata:{"id":"t1",')).toEqual([]);
    expect(p.push('"tool":"x"}\r\n\r\n: keep-alive\n\nevent:answer\ndata:{"answer":"ok"}\n\n')).toEqual([
      { event: 'tool_call', data: '{"id":"t1","tool":"x"}' },
      { event: 'answer', data: '{"answer":"ok"}' }
    ]);
  });

  it('nutzt "message" ohne event-Zeile und verbindet mehrere data-Zeilen', () => {
    expect(new SseParser().push('data: a\ndata: b\n\n')).toEqual([{ event: 'message', data: 'a\nb' }]);
  });
});

describe('renderMarkdown', () => {
  it('rendert fett und Listen, aber kein HTML', () => {
    const { container } = render(<div>{renderMarkdown('**Messi** ist vorn.\n- Platz 1\n- Platz 2\n<img src=x onerror=alert(1)>')}</div>);
    expect(container.querySelector('strong')?.textContent).toBe('Messi');
    expect(container.querySelectorAll('li')).toHaveLength(2);
    expect(container.querySelector('img')).toBeNull();
    expect(screen.getByText('<img src=x onerror=alert(1)>')).toBeInTheDocument();
  });
});

// Ausschnitt aus GET /teams: das zweite Team verweist auf denselben Trainer nur per ID (@JsonIdentityInfo)
const skills: RawSkill[] = [
  { skillID: 1, skill: 'Attack' }, { skillID: 2, skill: 'Keeper' }, { skillID: 3, skill: 'Technic' }
];
const teams: RawTeam[] = [
  {
    teamID: 10, name: 'FC Barcelona', netWorth: 1000,
    stadium: { stadiumID: 5, name: 'Camp Nou', ort: 'Barcelona' },
    coaches: [{ coachID: 7, name: 'Luis Enrique', players: [{ playerID: 1, name: 'Lionel Messi', skills: [] }] }],
    players: [
      { playerID: 1, name: 'Lionel Messi', imageUrl: 'https://upload.wikimedia.org/m.jpg',
        skills: [{ key: { skillID: 1, playerID: 1 }, skillLevel: 98 }, { key: { skillID: 3, playerID: 1 }, skillLevel: 99 }] },
      { playerID: 2, name: 'Claudio Bravo', skills: [{ key: { skillID: 2, playerID: 2 }, skillLevel: 88 }] }
    ]
  },
  {
    teamID: 11, name: 'B-Team', netWorth: 10, stadium: null, coaches: [7],
    players: [{ playerID: 3, name: 'Anders', skills: [{ key: { skillID: 1, playerID: 3 }, skillLevel: 90 }] }]
  }
];

describe('buildClubModel', () => {
  const model = buildClubModel(teams, skills);

  it('rechnet Summe, Schnitt und Rang wie das Backend', () => {
    expect(model.players.map(p => [p.name, p.rank, p.total])).toEqual([
      ['Lionel Messi', 1, 197], ['Anders', 2, 90], ['Claudio Bravo', 3, 88]
    ]);
    expect(model.playerById.get(1)?.average).toBe(98.5);
    // Skills in fester Reihenfolge (Angriff vor Technik)
    expect(model.playerById.get(1)?.skills.map(s => s.type)).toEqual(['Attack', 'Technic']);
  });

  it('löst Team, Trainer, Stadion und ID-Referenzen auf', () => {
    const messi = model.playerById.get(1)!;
    expect(messi.teamName).toBe('FC Barcelona');
    expect(messi.coachName).toBe('Luis Enrique');
    expect(model.teams[0]).toMatchObject({ stadium: 'Camp Nou', city: 'Barcelona', coaches: ['Luis Enrique'] });
    expect(model.teams[1].coaches).toEqual(['Luis Enrique']);
    expect(model.teams[1].stadium).toBeUndefined();
  });

  it('filtert und sortiert die Spielerliste', () => {
    expect(filterPlayers(model.players, 'barc', '', 'rank').map(p => p.name)).toEqual(['Lionel Messi', 'Claudio Bravo']);
    expect(filterPlayers(model.players, '', 11, 'rank').map(p => p.name)).toEqual(['Anders']);
    expect(filterPlayers(model.players, '', '', 'name').map(p => p.name)).toEqual(['Anders', 'Claudio Bravo', 'Lionel Messi']);
    expect(filterPlayers(model.players, '', '', 'average')[0].name).toBe('Lionel Messi');
  });
});

describe('parseRoute', () => {
  it('erkennt Hash-Routen und fällt auf die Übersicht zurück', () => {
    expect(parseRoute('#/spieler')).toBe('spieler');
    expect(parseRoute('#/benutzer')).toBe('benutzer');
    expect(parseRoute('')).toBe('uebersicht');
    expect(parseRoute('#/gibtsnicht')).toBe('uebersicht');
  });
});
