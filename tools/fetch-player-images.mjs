// Ermittelt einmalig Wikipedia-Vorschaubilder (Wikimedia Commons) fuer alle Spieler aus LaLigaSeeds
// und schreibt sie nach src/main/resources/data/player-images.json (Name -> Bild-URL und Wikipedia-Seite).
// Aufruf aus dem Projektordner: node tools/fetch-player-images.mjs [--review] [--search]
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';

const SEEDS = 'src/main/java/org/fhnw/sport/sportclub/config/LaLigaSeeds.java';
const OUT = 'src/main/resources/data/player-images.json';

// Mehrdeutige Namen: genauer Wikipedia-Artikel
const TITLES = {
  'Adriano': 'Adriano Correia',
  'Rafinha': 'Rafael Alcântara',
  'Pedro Rodríguez': 'Pedro (footballer, born 1987)',
  'Luis Suárez': 'Luis Suárez (footballer, born 1987)',
  'Pepe': 'Pepe (footballer, born 1983)',
  'Marcelo': 'Marcelo (footballer, born 1988)',
  'Gabi': 'Gabi (footballer, born 1983)',
  'Tiago': 'Tiago Mendes',
  'Beto': 'Beto (footballer, born 1982)',
  'Sergio Álvarez': 'Sergio Álvarez (footballer, born 1986)',
  'Sergio Escudero': 'Sergio Escudero (footballer, born 1989)',
  'Juan Rodríguez': 'Juan Rodríguez (footballer, born 1982)',
  'Wellington Silva': 'Wellington Silva (footballer, born 1993)',
  'Juanfran': 'Juanfran (footballer, born 1985)',
  'João Miranda': 'Miranda (footballer, born 1984)',
  'Koke': 'Koke (footballer, born 1992)',
  'Rodrigo Moreno': 'Rodrigo (footballer, born 1991)',
  'Vitolo': 'Vitolo (footballer, born 1989)',
  'Cani': 'Cani (footballer)',
  'Pablo Hernández': 'Pablo Hernández (footballer, born 1986)',
  'José Luis Recio': 'Recio (footballer)',
  'Juanmi': 'Juanmi (footballer, born 1993)',
  'Javi López': 'Javi López (footballer, born 1986)',
  'Víctor Sánchez': 'Víctor Sánchez (footballer, born 1987)',
  'Sergio García': 'Sergio García (footballer, born 1983)',
  'Cristian Álvarez': 'Cristian Álvarez (footballer, born 1985)',
  'Tito': 'Tito (footballer, born 1985)',
  'Nacho Martínez': 'Nacho Martínez (footballer, born 1989)',
  'Leo Baptistão': 'Léo Baptistão',
  'Carlos Martínez': 'Carlos Martínez (footballer, born 1986)',
  'Adrián González': 'Adrián González (footballer, born 1988)',
  'Jonathas': 'Jonathas (footballer, born 1989)',
  'Iván López': 'Iván López (footballer, born 1994)',
  'David Navarro': 'David Navarro (footballer, born 1980)',
  'Toño García': 'Toño (footballer, born 1989)',
  'Simão Mate': 'Simão Mate Junior',
  'Rubén García': 'Rubén García (footballer, born 1993)',
  'José Luis Morales': 'José Luis Morales (footballer, born 1987)',
  'Diego Castro': 'Diego Castro (footballer, born 1982)',
  'Fabricio': 'Fabricio (footballer, born 1987)',
  'Laure': 'Laure (footballer)',
  'Sidnei': 'Sidnei (footballer, born 1989)',
  'Luisinho': 'Luisinho (footballer, born 1985)',
  'José Rodríguez': 'José Rodríguez (footballer, born 1994)',
  'Juan Domínguez': 'Juan Domínguez (footballer, born 1990)',
  'Piti': 'Piti (footballer)',
  'Raúl Navas': 'Raúl Navas (footballer, born 1988)',
  'Dani García': 'Dani García (footballer, born 1990)',
  'Rubén Martínez': 'Rubén Martínez (footballer, born 1984)',
  'Verza': 'Verza (footballer)',
  'Íñigo López': 'Íñigo López (footballer, born 1982)',
  'Aleksandar Pantić': 'Aleksandar Pantić (footballer, born 1992)',
  'Borja García': 'Borja García (footballer, born 1990)',
};

// Die Volltextsuche als Fallback drosselt Wikipedia schnell, daher nur mit --search
const USE_SEARCH = process.argv.includes('--search');

const names = [...readFileSync(SEEDS, 'utf8').matchAll(/(?:Seed|gk|df|mf|fw)\("([^"]+)"/g)]
  .map(m => m[1]).filter(n => n !== 'name');

const sleep = ms => new Promise(res => setTimeout(res, ms));

// Wikipedia drosselt schnell: bei 429 oder Text statt JSON warten und erneut versuchen
async function api(params) {
  for (let attempt = 1; attempt <= 6; attempt++) {
    const r = await fetch('https://en.wikipedia.org/w/api.php?' + new URLSearchParams(params),
      { headers: { 'User-Agent': 'sportclub-dev-tool/1.0' } });
    const text = await r.text();
    if (r.ok) {
      try { return JSON.parse(text); } catch (e) { /* Drosselungs-Text statt JSON */ }
    } else if (r.status !== 429) {
      throw new Error('HTTP ' + r.status);
    }
    await sleep(3000 * attempt);
  }
  throw new Error('Wikipedia drosselt weiterhin, spaeter erneut versuchen');
}

const query = titles => api({
  action: 'query', format: 'json', formatversion: '2', redirects: '1',
  prop: 'pageimages|description|pageprops', piprop: 'thumbnail', pithumbsize: '160', ppprop: 'disambiguation',
  titles: titles.join('|'),
});

const result = new Map();
for (let i = 0; i < names.length; i += 50) {
  const batch = names.slice(i, i + 50);
  const titleOf = n => TITLES[n] ?? n;
  const j = await query(batch.map(titleOf));
  // Titel -> endgueltiger Titel (Normalisierung + Weiterleitungen)
  const resolve = new Map();
  for (const x of [...(j.query.normalized ?? []), ...(j.query.redirects ?? [])]) resolve.set(x.from, x.to);
  const pages = new Map(j.query.pages.map(p => [p.title, p]));
  for (const n of batch) {
    let t = titleOf(n);
    for (let k = 0; k < 3 && resolve.has(t); k++) t = resolve.get(t);
    result.set(n, pages.get(t));
  }
  await sleep(1000);
}

// Fallback fuer nicht eindeutige Namen: Volltextsuche "<Name> footballer", erster Treffer, der ein Fussballer ist
const isFootballer = (n, p) => p && !p.missing && !p.pageprops?.disambiguation
  && /ootball|soccer/i.test(p.description ?? ''); // "ootball": Kakutas Wikipedia-Beschreibung hat einen Tippfehler
const viaSearch = [];
for (const n of USE_SEARCH ? names.filter(n => !TITLES[n] && !isFootballer(n, result.get(n))) : []) {
  const search = await api({ action: 'query', format: 'json', formatversion: '2', list: 'search',
    srsearch: n + ' footballer', srlimit: '5' });
  const hits = search.query?.search?.map(h => h.title) ?? [];
  if (hits.length) {
    const j = await query(hits);
    const found = hits.map(t => j.query.pages.find(p => p.title === t)).find(p => isFootballer(n, p));
    if (found) { result.set(n, found); viaSearch.push(n + ' -> ' + found.title + ' | ' + found.description); }
  }
  await sleep(1000);
}

// Spielername -> { image, page }; page verlinkt auf den Wikipedia-Artikel (Quelle/Lizenzhinweis)
const images = {};
const review = [];
const problems = [];
for (const n of names) {
  const p = result.get(n);
  if (!isFootballer(n, p)) { problems.push(`${n} -> ${p?.title ?? '?'} | ${p?.missing ? 'fehlt' : p?.pageprops ? 'Begriffsklaerung' : p?.description ?? ''}`); continue; }
  if (!p.thumbnail) { problems.push(`${n} -> ${p.title} | kein Bild`); continue; }
  images[n] = { image: p.thumbnail.source, page: 'https://en.wikipedia.org/wiki/' + encodeURIComponent(p.title.replace(/ /g, '_')) };
  review.push(`${n} -> ${p.title} | ${p.description}`);
}

mkdirSync('src/main/resources/data', { recursive: true });
writeFileSync(OUT, JSON.stringify(images, null, 1) + '\n', 'utf8');
if (process.argv.includes('--review')) console.log('Zuordnungen:\n  ' + review.join('\n  '));
if (viaSearch.length) console.log('Per Suche zugeordnet (bitte pruefen):\n  ' + viaSearch.join('\n  '));
console.log(`${Object.keys(images).length}/${names.length} Spieler mit Bild -> ${OUT}`);
if (problems.length) console.log('Ohne Bild:\n  ' + problems.join('\n  '));
