// Contenu des cours + progression (stockée dans le téléphone, rien n'est envoyé).
const CLE = 'socle.progression.v1';
export let contenu = null;

export async function chargerContenu() {
  const r = await fetch('contenu.json');
  contenu = await r.json();
  return contenu;
}

const vide = () => ({ exos: {}, lus: {}, quiz: {}, cartes: {}, jours: [], dernier: null, bac: {} });
let p = (() => {
  try {
    return Object.assign(vide(), JSON.parse(localStorage.getItem(CLE) || '{}'));
  } catch {
    return vide();
  }
})();

export const prog = () => p;
export function sauver() {
  localStorage.setItem(CLE, JSON.stringify(p));
}

export function aujourdhui(decalage = 0) {
  const d = new Date(Date.now() + decalage * 864e5);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export function marquerActivite() {
  const j = aujourdhui();
  if (p.jours[p.jours.length - 1] !== j) {
    p.jours.push(j);
    if (p.jours.length > 400) p.jours = p.jours.slice(-400);
  }
}

export function serie() {
  const jours = new Set(p.jours);
  let n = 0;
  let d = jours.has(aujourdhui()) ? 0 : -1;
  while (jours.has(aujourdhui(d))) {
    n++;
    d--;
  }
  return n;
}

// ---------- Exercices ----------
export function etatExo(id) {
  return p.exos[id] || { reussi: false, essais: 0 };
}
export function enregistrerCode(id, code) {
  p.exos[id] = Object.assign(etatExo(id), { code });
  sauver();
}
export function enregistrerEssai(id, reussi) {
  const e = etatExo(id);
  e.essais = (e.essais || 0) + 1;
  if (reussi && !e.reussi) e.date = aujourdhui();
  e.reussi = e.reussi || reussi;
  p.exos[id] = e;
  marquerActivite();
  sauver();
}

// ---------- Chapitres ----------
export function marquerLu(chapId) {
  if (!p.lus[chapId]) {
    p.lus[chapId] = aujourdhui();
    const ch = contenu.chapitres[chapId];
    ch.cartes.forEach((_, i) => {
      const id = `${chapId}#${i}`;
      if (!p.cartes[id]) p.cartes[id] = { boite: 0, due: aujourdhui() };
    });
  }
  p.dernier = chapId;
  marquerActivite();
  sauver();
}

export function noterQuiz(chapId, score, total) {
  const q = p.quiz[chapId] || { meilleur: 0, total };
  q.meilleur = Math.max(q.meilleur, score);
  q.total = total;
  p.quiz[chapId] = q;
  marquerActivite();
  sauver();
}

// Avancement d'un chapitre entre 0 et 1 : cours lu, exercices réussis, quiz ≥ 80 %.
export function avancement(chapId) {
  const ch = contenu.chapitres[chapId];
  let fait = p.lus[chapId] ? 1 : 0;
  let total = 1;
  for (const ex of ch.exercices) {
    total++;
    if (etatExo(ex.id).reussi) fait++;
  }
  if (ch.quiz.length) {
    total++;
    const q = p.quiz[chapId];
    if (q && q.meilleur / q.total >= 0.8) fait++;
  }
  return fait / total;
}

export function avancementLangage(lgId) {
  const lg = contenu.langages.find((l) => l.id === lgId);
  if (!lg.chapitres.length) return 0;
  return lg.chapitres.reduce((s, c) => s + avancement(c), 0) / lg.chapitres.length;
}

export function prochainChapitre() {
  for (const lgId of contenu.parcours || contenu.langages.map((l) => l.id)) {
    const lg = contenu.langages.find((l) => l.id === lgId);
    for (const c of lg.chapitres) if (avancement(c) < 1) return c;
  }
  return null;
}

// ---------- Cartes (répétition espacée, système de Leitner) ----------
const INTERVALLES = [0, 1, 2, 4, 8, 16, 32];

export function cartesDues() {
  const j = aujourdhui();
  return Object.entries(p.cartes)
    .filter(([id, c]) => c.due <= j && contenu.chapitres[id.split('#')[0]])
    .map(([id]) => id);
}

export function repondreCarte(id, su) {
  const c = p.cartes[id];
  if (!c) return;
  c.boite = su ? Math.min(c.boite + 1, INTERVALLES.length - 1) : 1;
  c.due = aujourdhui(su ? INTERVALLES[c.boite] : 1);
  marquerActivite();
  sauver();
}

export function carte(id) {
  const [chapId, i] = id.split('#');
  return { chapitre: contenu.chapitres[chapId], carte: contenu.chapitres[chapId].cartes[Number(i)] };
}

// ---------- Sauvegarde / restauration ----------
export function exporter() {
  return JSON.stringify(p);
}
export function importer(texte) {
  const d = JSON.parse(texte);
  if (typeof d !== 'object' || !d.exos) throw new Error('Ce texte ne ressemble pas à une sauvegarde Socle.');
  p = Object.assign(vide(), d);
  sauver();
}
export function reinitialiser() {
  p = vide();
  sauver();
}
