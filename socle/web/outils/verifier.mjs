// Contrôle qualité de tout le contenu :
//  - chaque solution doit réussir ses tests ;
//  - chaque code de départ doit échouer (sinon l'exercice ne sert à rien).
// Python / JS / HTML / CSS : vérifiés dans Chromium avec le vrai moteur de l'appli (dist/).
// Java / Rust : compilés et exécutés localement avec le même harnais que l'appli.
// Option --distant : teste aussi un exercice Java et un Rust via les serveurs en ligne.
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import http from 'node:http';
import { execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import { fileURLToPath } from 'node:url';
import { lireTout } from './parseur.mjs';
import { programmeJava, programmeRust, lireMarqueurs, comparerSortie } from '../src/harnais.js';

const ICI = path.dirname(fileURLToPath(import.meta.url));
const RACINE = path.resolve(ICI, '..');
const DIST = path.join(RACINE, 'dist');
const filtre = process.argv.find((a) => a.startsWith('--seul='))?.slice(7);
const distant = process.argv.includes('--distant');

const { langages, chapitres } = lireTout(path.join(RACINE, 'contenu'));
const exercices = Object.values(chapitres)
  .flatMap((c) => c.exercices)
  .filter((e) => !filtre || e.id.startsWith(filtre));
let echecs = 0;
const signaler = (id, msg) => {
  echecs++;
  console.log(`✗ ${id} : ${msg}`);
};

// ---------- Java / Rust en local ----------
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'socle-'));
function lancerLocal(langage, source, entree) {
  const dir = fs.mkdtempSync(path.join(tmp, 'x'));
  try {
    if (langage === 'java') {
      const f = path.join(dir, 'prog.java');
      fs.writeFileSync(f, source);
      return { sortie: execFileSync('java', ['-Dstdout.encoding=UTF-8', '-Dfile.encoding=UTF-8', f], { input: entree || '', timeout: 30000, stdio: ['pipe', 'pipe', 'pipe'] }).toString(), erreur: null };
    }
    const f = path.join(dir, 'prog.rs');
    fs.writeFileSync(f, source);
    execFileSync('rustc', ['--edition', '2024', '-o', path.join(dir, 'prog'), f], { timeout: 60000, stdio: ['pipe', 'pipe', 'pipe'] });
    return { sortie: execFileSync(path.join(dir, 'prog'), { input: entree || '', timeout: 10000, stdio: ['pipe', 'pipe', 'pipe'] }).toString(), erreur: null };
  } catch (e) {
    return { sortie: e.stdout ? e.stdout.toString() : '', erreur: (e.stderr ? e.stderr.toString() : e.message).slice(0, 600) };
  }
}

function verifierLocal(ex, code) {
  const prog = ex.type === 'tests' ? (ex.langage === 'java' ? programmeJava(code, ex.tests) : programmeRust(code, ex.tests)) : code;
  const r = lancerLocal(ex.langage, prog, ex.entree);
  if (ex.type === 'sortie') {
    const c = comparerSortie(r.sortie, ex.sortie);
    return { reussi: !r.erreur && c.ok, detail: r.erreur || (c.ok ? '' : `${c.msg} ${c.detail || ''}`) };
  }
  const m = lireMarqueurs(r.sortie);
  const ko = m.resultats.filter((x) => !x.ok);
  return {
    reussi: !r.erreur && !m.exception && m.resultats.length > 0 && ko.length === 0,
    detail: r.erreur || m.exception || ko.map((x) => `${x.msg} (${x.detail || ''})`).join(' ; '),
  };
}

for (const ex of exercices.filter((e) => e.langage === 'java' || e.langage === 'rust')) {
  const s = verifierLocal(ex, ex.solution);
  if (!s.reussi) signaler(ex.id, `la solution échoue → ${s.detail}`);
  const d = verifierLocal(ex, ex.depart);
  if (d.reussi) signaler(ex.id, 'le code de départ réussit déjà les tests');
}

// ---------- Navigateur (Python, JS, HTML, CSS) ----------
const navigateur = exercices.filter((e) => !['java', 'rust'].includes(e.langage));
if (navigateur.length || distant) {
  if (!fs.existsSync(path.join(DIST, 'index.html'))) throw new Error('dist/ absent : lance d’abord npm run build');
  const TYPES = { '.html': 'text/html', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json', '.wasm': 'application/wasm', '.zip': 'application/zip' };
  const serveur = http.createServer((req, res) => {
    const f = path.join(DIST, decodeURIComponent(req.url.split('?')[0]).replace(/^\/+/, '') || 'index.html');
    if (!f.startsWith(DIST) || !fs.existsSync(f) || fs.statSync(f).isDirectory()) {
      res.writeHead(404);
      return res.end();
    }
    res.writeHead(200, { 'Content-Type': TYPES[path.extname(f)] || 'application/octet-stream' });
    fs.createReadStream(f).pipe(res);
  });
  await new Promise((r) => serveur.listen(0, '127.0.0.1', r));
  const url = `http://127.0.0.1:${serveur.address().port}/index.html`;
  const require = createRequire(import.meta.url);
  const { chromium } = require('playwright');
  const nav = await chromium.launch();
  const page = await nav.newPage();
  const erreursPage = [];
  page.on('pageerror', (e) => erreursPage.push(e.message));
  await page.goto(url);
  await page.waitForFunction(() => window.__socle && window.__socle.D.contenu, null, { timeout: 20000 });
  const verifierNav = (ex, code) =>
    page.evaluate(
      async ({ ex, code }) => {
        const f = document.createElement('iframe');
        f.style.width = '400px';
        document.body.appendChild(f);
        try {
          const r = await window.__socle.verifier(ex, code, f);
          return { reussi: r.reussi, detail: JSON.stringify({ erreur: r.erreur, ko: r.resultats.filter((x) => !x.ok), sortie: r.sortie }).slice(0, 700) };
        } finally {
          f.remove();
        }
      },
      { ex, code },
    );
  for (const ex of navigateur) {
    const s = await verifierNav(ex, ex.solution);
    if (!s.reussi) signaler(ex.id, `la solution échoue → ${s.detail}`);
    const d = await verifierNav(ex, ex.depart);
    if (d.reussi) signaler(ex.id, 'le code de départ réussit déjà les tests');
  }
  if (distant) {
    for (const lg of ['java', 'rust']) {
      const ex = Object.values(chapitres).flatMap((c) => c.exercices).find((e) => e.langage === lg && e.type === 'tests');
      if (!ex) continue;
      const s = await verifierNav(ex, ex.solution);
      console.log(`${s.reussi ? '✓' : '✗'} exécution en ligne ${lg} (${ex.id})${s.reussi ? '' : ' → ' + s.detail}`);
      if (!s.reussi) echecs++;
    }
  }
  if (erreursPage.length) signaler('page', erreursPage.join(' | '));
  await nav.close();
  serveur.close();
}

fs.rmSync(tmp, { recursive: true, force: true });
const n = exercices.length;
console.log(echecs ? `\n${echecs} problème(s) sur ${n} exercices.` : `\n✓ ${n} exercices vérifiés (solutions justes, codes de départ insuffisants).`);
process.exit(echecs ? 1 : 0);
