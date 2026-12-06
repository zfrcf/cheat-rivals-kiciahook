// Exécution du code de l'élève, pour chaque langage.
//  - JavaScript : Web Worker (une boucle infinie ne bloque pas l'appli)
//  - HTML / CSS / JS avec page : iframe d'aperçu, tests sur le DOM
//  - Python : Pyodide embarqué (hors ligne), secours en ligne (Wandbox)
//  - Java, Rust : exécution en ligne (Rust Playground, Wandbox)
import { programmeJava, programmeRust, programmePython, lireMarqueurs, comparerSortie, RUNNER_PYTHON } from './harnais.js';

const DELAI_S = 5;

// ---------- Pont vers Android (requêtes sans restriction CORS) ----------
let numero = 0;
const attentes = new Map();
window.__natifReponse = (id, statut, texte) => {
  const r = attentes.get(id);
  attentes.delete(id);
  if (r) r({ statut, texte });
};

async function requete(methode, url, corps) {
  if (window.Natif && window.Natif.requete) {
    return new Promise((resoudre, rejeter) => {
      const id = ++numero;
      const minuterie = setTimeout(() => {
        attentes.delete(id);
        rejeter(new Error('Pas de réponse du serveur (délai dépassé)'));
      }, 75000);
      attentes.set(id, (r) => {
        clearTimeout(minuterie);
        if (r.statut <= 0) rejeter(new Error(r.texte || 'Pas de connexion Internet'));
        else resoudre(r);
      });
      window.Natif.requete(methode, url, corps ? JSON.stringify(corps) : '', id);
    });
  }
  const r = await fetch(url, {
    method: methode,
    headers: corps ? { 'Content-Type': 'application/json' } : {},
    body: corps ? JSON.stringify(corps) : undefined,
  });
  return { statut: r.status, texte: await r.text() };
}

// ---------- Wandbox (Java, Rust avec entrée, Python de secours) ----------
const PAR_DEFAUT = { java: 'openjdk-jdk-22+36', rust: 'rust-1.100.0', python: 'cpython-3.14.10' };

async function compilateur(langage) {
  try {
    const cache = JSON.parse(localStorage.getItem('socle.wandbox') || 'null');
    if (cache && Date.now() - cache.date < 7 * 864e5) return cache.liste[langage];
    const r = await requete('GET', 'https://wandbox.org/api/list.json');
    const liste = JSON.parse(r.texte);
    const choisir = (lang, prefixe) => (liste.find((c) => c.language === lang && c.name.startsWith(prefixe)) || {}).name;
    const choix = {
      java: choisir('Java', 'openjdk') || PAR_DEFAUT.java,
      rust: choisir('Rust', 'rust-') || PAR_DEFAUT.rust,
      python: choisir('Python', 'cpython-3.') || PAR_DEFAUT.python,
    };
    localStorage.setItem('socle.wandbox', JSON.stringify({ date: Date.now(), liste: choix }));
    return choix[langage];
  } catch {
    return PAR_DEFAUT[langage];
  }
}

async function wandbox(langage, code, entree) {
  const corps = {
    compiler: await compilateur(langage),
    code,
    stdin: entree || '',
    options: '',
    'compiler-option-raw': '',
    // Sans ça, la JVM du serveur affiche « ? » à la place des accents.
    'runtime-option-raw': langage === 'java' ? '-Dstdout.encoding=UTF-8\n-Dstderr.encoding=UTF-8' : '',
  };
  let d = null;
  for (let essai = 0; essai < 2 && !d; essai++) {
    const r = await requete('POST', 'https://wandbox.org/api/compile.json', corps);
    if (r.statut === 200) {
      try {
        d = JSON.parse(r.texte);
      } catch {
        d = null;
      }
    } else if (essai === 1) throw new Error(`Serveur d'exécution indisponible (code ${r.statut})`);
  }
  if (!d) throw new Error('Réponse illisible du serveur d’exécution');
  const sortie = d.program_output || '';
  if (d.status === '0' || (d.status === undefined && !d.compiler_error)) {
    return { sortie, erreur: d.program_error ? { type: 'Sortie d’erreur', texte: d.program_error, douce: true } : null };
  }
  const compilation = d.compiler_error && !d.program_output && !d.program_error;
  return {
    sortie,
    erreur: {
      type: compilation ? 'Erreur de compilation' : 'Erreur à l’exécution',
      texte: (compilation ? d.compiler_error : d.program_error || d.compiler_error || d.signal || '').replace(/prog\.(java|rs|py)/g, 'ton code'),
    },
  };
}

function nettoyerCargo(texte) {
  return texte
    .split('\n')
    .filter((l) => !/^\s+(Compiling|Finished|Running|Blocking|Updating|Downloaded|Downloading) /.test(l))
    .join('\n')
    .replace(/src\/main\.rs/g, 'ton code')
    .trim();
}

async function rustPlayground(code) {
  const r = await requete('POST', 'https://play.rust-lang.org/execute', {
    channel: 'stable',
    mode: 'debug',
    edition: '2024',
    crateType: 'bin',
    tests: false,
    code,
    backtrace: false,
  });
  if (r.statut !== 200) throw new Error(`Rust Playground indisponible (code ${r.statut})`);
  const d = JSON.parse(r.texte);
  const stderr = d.stderr || '';
  const i = stderr.indexOf('Running `');
  if (d.success) {
    const apres = i >= 0 ? stderr.slice(stderr.indexOf('\n', i) + 1).trim() : '';
    return { sortie: d.stdout || '', erreur: apres ? { type: 'Sortie d’erreur', texte: apres, douce: true } : null };
  }
  if (i >= 0) {
    return { sortie: d.stdout || '', erreur: { type: 'Panique (panic)', texte: stderr.slice(stderr.indexOf('\n', i) + 1).trim() } };
  }
  return { sortie: d.stdout || '', erreur: { type: 'Erreur de compilation', texte: nettoyerCargo(stderr) } };
}

async function executerDistant(langage, code, entree) {
  try {
    if (langage === 'rust' && !entree) {
      try {
        return await rustPlayground(code);
      } catch {
        return await wandbox('rust', code, entree);
      }
    }
    return await wandbox(langage, code, entree);
  } catch (e) {
    return {
      sortie: '',
      erreur: {
        type: 'Connexion',
        texte: `${e.message}\n\n${langage === 'python' ? 'Python' : langage === 'java' ? 'Java' : 'Rust'} s'exécute sur un serveur : il faut Internet (Wi-Fi ou données mobiles).`,
        reseau: true,
      },
    };
  }
}

// ---------- Python local (Pyodide) ----------
let pyodide = null;
let pyodideEchec = false;

function chargerScript(src) {
  return new Promise((ok, ko) => {
    const s = document.createElement('script');
    s.src = src;
    s.onload = ok;
    s.onerror = () => ko(new Error('chargement impossible : ' + src));
    document.head.appendChild(s);
  });
}

export function pythonPret() {
  return !!pyodide && !(pyodide instanceof Promise);
}

export function chargerPython() {
  if (pyodide) return Promise.resolve(pyodide);
  pyodide = (async () => {
    await chargerScript('pyodide/pyodide.js');
    const py = await window.loadPyodide({ indexURL: new URL('pyodide/', location.href).href });
    py.runPython(RUNNER_PYTHON);
    pyodide = py;
    return py;
  })();
  pyodide.catch(() => {
    pyodide = null;
    pyodideEchec = true;
  });
  return pyodide;
}

async function executerPython(code, tests, entree) {
  if (!pyodideEchec) {
    try {
      const py = await chargerPython();
      const f = py.globals.get('_socle_executer');
      const r = JSON.parse(f(code, tests || '', entree || '', DELAI_S));
      f.destroy();
      return {
        sortie: r.sortie,
        resultats: r.resultats.map(([ok, msg, detail]) => ({ ok, msg, detail })),
        erreur: r.erreur,
      };
    } catch (e) {
      pyodideEchec = true;
      console.error(e);
    }
  }
  const r = await executerDistant('python', programmePython(code, tests), entree);
  return avecMarqueurs(r);
}

function avecMarqueurs(r) {
  const m = lireMarqueurs(r.sortie);
  let erreur = r.erreur;
  if (m.exception && !erreur) erreur = { type: 'Exception pendant les tests', texte: m.exception };
  return { sortie: m.sortie, resultats: m.resultats, erreur };
}

// ---------- JavaScript (Worker) ----------
const SOURCE_WORKER = `
const MAX = 3;
function montrer(v, prof, dedans) {
  if (typeof v === 'string') return dedans ? "'" + v + "'" : v;
  if (v === null) return 'null';
  if (v === undefined) return 'undefined';
  if (typeof v === 'function') return '[Function: ' + (v.name || '(anonyme)') + ']';
  if (typeof v === 'bigint') return v + 'n';
  if (typeof v !== 'object') return String(v);
  if (prof > MAX) return Array.isArray(v) ? '[Array]' : '[Object]';
  if (Array.isArray(v)) return v.length ? '[ ' + v.map((x) => montrer(x, prof + 1, true)).join(', ') + ' ]' : '[]';
  if (v instanceof Map) return 'Map(' + v.size + ') {' + (v.size ? ' ' + [...v].map(([k, x]) => montrer(k, prof + 1, true) + ' => ' + montrer(x, prof + 1, true)).join(', ') + ' ' : '') + '}';
  if (v instanceof Set) return 'Set(' + v.size + ') {' + (v.size ? ' ' + [...v].map((x) => montrer(x, prof + 1, true)).join(', ') + ' ' : '') + '}';
  if (v instanceof Error) return v.name + ': ' + v.message;
  if (v instanceof Date) return v.toISOString();
  const cles = Object.keys(v);
  const nom = v.constructor && v.constructor.name && v.constructor.name !== 'Object' ? v.constructor.name + ' ' : '';
  if (!cles.length) return nom + '{}';
  return nom + '{ ' + cles.map((k) => (/^[A-Za-z_$][\\w$]*$/.test(k) ? k : "'" + k + "'") + ': ' + montrer(v[k], prof + 1, true)).join(', ') + ' }';
}
function egaux(a, b) {
  if (Object.is(a, b)) return true;
  if (typeof a !== 'object' || typeof b !== 'object' || !a || !b) return false;
  if (Array.isArray(a) !== Array.isArray(b)) return false;
  if (a instanceof Map || a instanceof Set) return egaux([...a], [...b]);
  const ka = Object.keys(a), kb = Object.keys(b);
  return ka.length === kb.length && ka.every((k) => egaux(a[k], b[k]));
}
self.onmessage = async (e) => {
  const { code, tests, entree } = e.data;
  const sortie = [];
  const resultats = [];
  const ecrire = (...a) => sortie.push(a.map((v) => montrer(v, 0, false)).join(' '));
  const consoleEleve = { log: ecrire, info: ecrire, warn: ecrire, error: ecrire, debug: ecrire, table: ecrire };
  const ok = (c, m) => resultats.push({ ok: !!c, msg: String(m), detail: null });
  const egal = (o, a, m) => {
    const c = egaux(o, a);
    resultats.push({ ok: c, msg: String(m), detail: c ? null : 'attendu ' + montrer(a, 0, true) + ', obtenu ' + montrer(o, 0, true) });
  };
  const lignes = (entree || '').split('\\n');
  const prompt = () => (lignes.length ? lignes.shift() : null);
  const alert = (m) => ecrire(String(m));
  let enAttente = 0;
  const vraiST = self.setTimeout.bind(self), vraiCT = self.clearTimeout.bind(self);
  const minuteries = new Set();
  const setTimeoutEleve = (f, d, ...a) => { enAttente++; const id = vraiST(() => { minuteries.delete(id); enAttente--; f(...a); }, d); minuteries.add(id); return id; };
  const clearTimeoutEleve = (id) => { if (minuteries.delete(id)) { enAttente--; vraiCT(id); } };
  const nbLignesCode = code.split('\\n').length;
  let erreur = null;
  try {
    const F = (async () => {}).constructor;
    const f = new F('console', 'ok', 'egal', 'prompt', 'alert', 'setTimeout', 'clearTimeout', '"use strict";\\n' + code + '\\n;{\\n' + (tests || '') + '\\n}');
    await f(consoleEleve, ok, egal, prompt, alert, setTimeoutEleve, clearTimeoutEleve);
    const debut = Date.now();
    while (enAttente > 0 && Date.now() - debut < 3000) await new Promise((r) => vraiST(r, 20));
  } catch (err) {
    let ou = '';
    const m = String(err && err.stack || '').match(/<anonymous>:(\\d+):(\\d+)/);
    if (m) {
      const l = Number(m[1]) - 3;
      ou = l <= nbLignesCode ? ' (ligne ' + l + ' de ton code)' : ' (pendant les tests)';
    }
    erreur = { type: err && err.name || 'Erreur', texte: (err && err.name ? err.name + ': ' + err.message : String(err)) + ou };
  }
  self.postMessage({ sortie: sortie.join('\\n'), resultats, erreur });
};
`;
let urlWorker = null;

function executerJS(code, tests, entree) {
  if (!urlWorker) urlWorker = URL.createObjectURL(new Blob([SOURCE_WORKER], { type: 'text/javascript' }));
  return new Promise((resoudre) => {
    const w = new Worker(urlWorker);
    const minuterie = setTimeout(() => {
      w.terminate();
      resoudre({
        sortie: '',
        resultats: [],
        erreur: { type: 'Delai', texte: `Ton programme tourne depuis plus de ${DELAI_S} s : probablement une boucle infinie.` },
      });
    }, DELAI_S * 1000);
    w.onmessage = (e) => {
      clearTimeout(minuterie);
      w.terminate();
      resoudre(e.data);
    };
    w.onerror = (e) => {
      clearTimeout(minuterie);
      w.terminate();
      resoudre({ sortie: '', resultats: [], erreur: { type: 'Erreur', texte: e.message } });
    };
    w.postMessage({ code, tests, entree });
  });
}

// ---------- Pages web (HTML, CSS, JS + DOM) ----------
const PRELUDE = `<script>window.__socle={sortie:[],erreurs:[]};(function(){function f(){return Array.prototype.map.call(arguments,function(v){try{return typeof v==='string'?v:JSON.stringify(v)}catch(e){return String(v)}}).join(' ')}console.log=function(){__socle.sortie.push(f.apply(null,arguments))};console.error=console.warn=console.info=console.log;window.onerror=function(m,s,l,c,e){__socle.erreurs.push(e&&e.name?e.name+': '+e.message:String(m));};})();<\/script>`;

export function composerPage(langage, code, ex = {}) {
  let html = langage === 'html' ? code : ex.html || '<!DOCTYPE html>\n<html lang="fr">\n<head>\n<meta charset="utf-8">\n</head>\n<body>\n</body>\n</html>';
  const styleFixe = ex.css ? `<style>${ex.css}</style>` : '';
  const styleEleve = langage === 'css' ? `<style>${code}</style>` : '';
  const debut = PRELUDE + styleFixe;
  if (/<head(\s[^>]*)?>/i.test(html)) html = html.replace(/<head(\s[^>]*)?>/i, (m) => m + debut);
  else html = debut + html;
  if (styleEleve) {
    if (/<\/head>/i.test(html)) html = html.replace(/<\/head>/i, () => styleEleve + '</head>');
    else html = html.replace(debut, () => debut + styleEleve); // toujours APRÈS la feuille fixe
  }
  if (langage === 'javascript') {
    const script = `<script>\n${code}\n<\/script>`;
    if (/<\/body>/i.test(html)) html = html.replace(/<\/body>(?![\s\S]*<\/body>)/i, () => script + '</body>');
    else html += script;
  }
  return html;
}

const attendre = (ms) => new Promise((r) => setTimeout(r, ms));

export async function executerPage(iframe, langage, code, ex = {}, tests = null) {
  const page = composerPage(langage, code, ex);
  await new Promise((ok) => {
    iframe.onload = ok;
    iframe.srcdoc = page;
  });
  await attendre(60);
  const win = iframe.contentWindow;
  const doc = iframe.contentDocument;
  const resultats = [];
  let erreur = null;
  if (tests) {
    const ok = (c, m) => resultats.push({ ok: !!c, msg: String(m), detail: null });
    const egal = (o, a, m) => {
      const c = JSON.stringify(o) === JSON.stringify(a);
      resultats.push({ ok: c, msg: String(m), detail: c ? null : `attendu ${JSON.stringify(a)}, obtenu ${JSON.stringify(o)}` });
    };
    const el = (x) => (typeof x === 'string' ? doc.querySelector(x) : x);
    const outils = {
      doc,
      win,
      $: (s) => doc.querySelector(s),
      $$: (s) => [...doc.querySelectorAll(s)],
      style: (x, p) => {
        const e = el(x);
        return e ? win.getComputedStyle(e).getPropertyValue(p).trim() : '';
      },
      clic: (x) => el(x) && el(x).click(),
      saisir: (x, v) => {
        const e = el(x);
        if (!e) return;
        e.value = v;
        e.dispatchEvent(new win.Event('input', { bubbles: true }));
        e.dispatchEvent(new win.Event('change', { bubbles: true }));
      },
      soumettre: (x) => {
        const e = el(x);
        if (e) e.dispatchEvent(new win.Event('submit', { bubbles: true, cancelable: true }));
      },
      attendre,
      largeur: async (px) => {
        iframe.style.width = px ? px + 'px' : '';
        await attendre(80);
      },
      sortie: () => win.__socle.sortie.join('\n'),
      ok,
      egal,
    };
    try {
      const F = (async () => {}).constructor;
      const noms = Object.keys(outils);
      await new F(...noms, tests)(...noms.map((n) => outils[n]));
    } catch (e) {
      erreur = { type: 'Erreur pendant les tests', texte: `${e.name}: ${e.message}` };
    }
    iframe.style.width = '';
  }
  const err = win.__socle ? win.__socle.erreurs : [];
  if (!erreur && err.length) erreur = { type: 'Erreur JavaScript dans la page', texte: err.join('\n') };
  return { sortie: win.__socle ? win.__socle.sortie.join('\n') : '', resultats, erreur };
}

// ---------- Point d'entrée commun ----------
// Exécute du code libre (bac à sable, bouton « Exécuter »).
export async function executer(langage, code, entree = '') {
  switch (langage) {
    case 'python':
      return executerPython(code, '', entree);
    case 'javascript':
      return executerJS(code, '', entree);
    case 'java':
    case 'rust':
      return executerDistant(langage, code, entree);
    default:
      throw new Error('langage non exécutable ici : ' + langage);
  }
}

// Vérifie un exercice. iframe requis pour le type « dom ».
export async function verifier(ex, code, iframe) {
  let r;
  if (ex.type === 'dom') {
    r = await executerPage(iframe, ex.langage, code, ex, ex.tests);
  } else {
    const tests = ex.type === 'tests' ? ex.tests : '';
    if (ex.langage === 'python') r = await executerPython(code, tests, ex.entree);
    else if (ex.langage === 'javascript') r = await executerJS(code, tests, ex.entree);
    else if (ex.langage === 'java') r = avecMarqueurs(await executerDistant('java', programmeJava(code, tests), ex.entree));
    else if (ex.langage === 'rust') r = avecMarqueurs(await executerDistant('rust', programmeRust(code, tests), ex.entree));
    else throw new Error('langage inconnu ' + ex.langage);
    if (ex.type === 'sortie') {
      r.resultats = r.erreur && !r.erreur.douce ? [] : [comparerSortie(r.sortie, ex.sortie)];
    }
  }
  if (!r.resultats) r.resultats = [];
  const bloquante = r.erreur && !r.erreur.douce;
  r.reussi = !bloquante && r.resultats.length > 0 && r.resultats.every((x) => x.ok);
  return r;
}
