// Construit l'appli web : contenu pré-rendu (Markdown → HTML, coloration
// syntaxique), bundle JS, copie de Pyodide, puis copie dans l'APK.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { Marked } from 'marked';
import hljs from 'highlight.js';
import * as esbuild from 'esbuild';
import { lireTout } from './parseur.mjs';

const ICI = path.dirname(fileURLToPath(import.meta.url));
const RACINE = path.resolve(ICI, '..');
const DIST = path.join(RACINE, 'dist');
const ASSETS = path.resolve(RACINE, '../android/app/src/main/assets/www');

const ALIAS = { html: 'xml', js: 'javascript', py: 'python', rs: 'rust', sh: 'bash', console: 'bash', texte: 'plaintext' };

function colorer(code, lang) {
  const l = ALIAS[lang] || lang;
  if (l && hljs.getLanguage(l)) return hljs.highlight(code, { language: l, ignoreIllegals: true }).value;
  return code.replace(/[&<>]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;' })[c]);
}

function fabriquerMarked(essais) {
  const m = new Marked({
    gfm: true,
    renderer: {
      code({ text, lang }) {
        const [langue, option] = (lang || '').split(/\s+/);
        let bouton = '';
        if (option === 'essai' && essais) {
          essais.push({ langage: langue, code: text });
          bouton = `<button class="essayer" data-essai="${essais.length - 1}">▶ Essayer</button>`;
        }
        const etiquette = langue ? `<span class="etiquette">${langue}</span>` : '';
        return `<div class="bloc-code">${etiquette}<pre><code class="hljs">${colorer(text, langue)}</code></pre>${bouton}</div>`;
      },
    },
  });
  // Les tableaux défilent horizontalement sur petit écran.
  const parse = m.parse.bind(m);
  m.parse = (t) => parse(t).replace(/<table>/g, '<div class="tableau"><table>').replace(/<\/table>/g, '</table></div>');
  return m;
}

function rendreContenu() {
  const { langages, chapitres } = lireTout(path.join(RACINE, 'contenu'));
  const md = fabriquerMarked(null);
  const rendu = (t) => (t ? md.parse(t) : '');
  const enLigne = (t) => (t ? md.parseInline(t) : '');
  let nbEx = 0, nbQ = 0, nbC = 0;
  for (const ch of Object.values(chapitres)) {
    ch.essais = [];
    ch.coursHtml = fabriquerMarked(ch.essais).parse(ch.cours);
    ch.texte = ch.cours.replace(/```[\s\S]*?```/g, ' ').replace(/[#*_`>|-]/g, ' ').replace(/\s+/g, ' ');
    delete ch.cours;
    for (const ex of ch.exercices) {
      ex.consigneHtml = rendu(ex.consigne);
      ex.indicesHtml = ex.indices.map(rendu);
      // Parties fixes de la page (HTML pour un exercice CSS ou JS, CSS pour un exercice JS) : montrées à l'élève.
      if (ex.html && ex.langage !== 'html') ex.htmlFixeHtml = `<pre><code class="hljs">${colorer(ex.html, 'html')}</code></pre>`;
      if (ex.css) ex.cssFixeHtml = `<pre><code class="hljs">${colorer(ex.css, 'css')}</code></pre>`;
      nbEx++;
    }
    for (const q of ch.quiz) {
      q.questionHtml = rendu(q.question);
      q.explicationHtml = rendu(q.explication);
      for (const c of q.choix) c.html = enLigne(c.texte);
      nbQ++;
    }
    for (const c of ch.cartes) {
      c.qHtml = rendu(c.q);
      c.rHtml = rendu(c.r);
      nbC++;
    }
  }
  for (const lg of langages) {
    lg.descriptionHtml = rendu(lg.description);
  }
  console.log(`Contenu : ${Object.keys(chapitres).length} chapitres, ${nbEx} exercices, ${nbQ} questions, ${nbC} cartes`);
  return { langages, chapitres, version: process.env.SOCLE_VERSION || 'dev' };
}

function copierDossier(src, dst) {
  fs.mkdirSync(dst, { recursive: true });
  for (const f of fs.readdirSync(src)) {
    const s = path.join(src, f);
    const d = path.join(dst, f);
    if (fs.statSync(s).isDirectory()) copierDossier(s, d);
    else fs.copyFileSync(s, d);
  }
}

async function principal() {
  fs.rmSync(DIST, { recursive: true, force: true });
  fs.mkdirSync(DIST, { recursive: true });
  const contenu = rendreContenu();
  fs.writeFileSync(path.join(DIST, 'contenu.json'), JSON.stringify(contenu));
  await esbuild.build({
    entryPoints: [path.join(RACINE, 'src/app.js')],
    bundle: true,
    minify: true,
    format: 'iife',
    target: ['chrome80'],
    outfile: path.join(DIST, 'app.js'),
    logLevel: 'warning',
  });
  for (const f of ['index.html', 'style.css']) fs.copyFileSync(path.join(RACINE, 'src', f), path.join(DIST, f));
  const py = path.join(RACINE, 'node_modules/pyodide');
  fs.mkdirSync(path.join(DIST, 'pyodide'));
  for (const f of ['pyodide.js', 'pyodide.asm.js', 'pyodide.asm.wasm', 'python_stdlib.zip', 'pyodide-lock.json']) {
    fs.copyFileSync(path.join(py, f), path.join(DIST, 'pyodide', f));
  }
  if (fs.existsSync(path.resolve(ASSETS, '../..'))) {
    fs.rmSync(ASSETS, { recursive: true, force: true });
    copierDossier(DIST, ASSETS);
    console.log('Copié dans', ASSETS);
  }
}

principal().catch((e) => {
  console.error(e.message || e);
  process.exit(1);
});
