// Socle — application d'apprentissage. Navigation par ancres (#/...).
import * as D from './donnees.js';
import { executer, verifier, executerPage, chargerPython, pythonPret } from './executeurs.js';
import { creerEditeur, barreSymboles } from './editeur.js';
import { expliquer } from './erreurs.js';

const app = document.getElementById('app');
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
const lg = (id) => D.contenu.langages.find((l) => l.id === id);
const pct = (x) => Math.round(x * 100);
let nettoyages = [];

function barre(x, couleur) {
  return `<div class="barre"><div style="width:${pct(x)}%;background:${couleur || 'var(--accent)'}"></div></div>`;
}

function definirTitre(t, retour) {
  document.getElementById('titre').textContent = t;
  const b = document.getElementById('retour');
  b.hidden = !retour;
  b.onclick = () => (history.length > 1 ? history.back() : (location.hash = retour));
}

function activerOnglet(nom) {
  document.querySelectorAll('#nav a').forEach((a) => a.classList.toggle('actif', a.dataset.nav === nom));
}

// ================= Accueil =================
function accueil() {
  definirTitre('Socle');
  activerOnglet('accueil');
  const p = D.prog();
  const prochain = D.prochainChapitre();
  const reussis = Object.values(p.exos).filter((e) => e.reussi).length;
  const dues = D.cartesDues().length;
  const chProchain = prochain && D.contenu.chapitres[prochain];
  app.innerHTML = `
  <section class="accueil">
    <div class="stats">
      <div><b>${D.serie()}</b><span>jour${D.serie() > 1 ? 's' : ''} d'affilée</span></div>
      <div><b>${reussis}</b><span>exercice${reussis > 1 ? 's' : ''} réussi${reussis > 1 ? 's' : ''}</span></div>
      <a href="#/revisions"><b>${dues}</b><span>carte${dues > 1 ? 's' : ''} à réviser</span></a>
    </div>
    ${chProchain ? `<a class="continuer" href="#/chapitre/${chProchain.id}" style="--c:${lg(chProchain.langage).couleur}">
      <small>${p.dernier ? 'Continuer' : 'Commencer'} · ${esc(lg(chProchain.langage).nom)}</small>
      <strong>${chProchain.ordre}. ${esc(chProchain.titre)}</strong>
      ${barre(D.avancement(chProchain.id), lg(chProchain.langage).couleur)}
    </a>` : '<p class="info">Tout le parcours est terminé. Chapeau.</p>'}
    <h2>Ton parcours</h2>
    <p class="aide">L'ordre est pensé pour tes projets : la logique d'abord avec Python, puis le web, puis Java pour les mods Minecraft et Android, et Rust pour finir.</p>
    <div class="langages">
      ${D.contenu.langages.map((l, i) => `
        <a class="carte-langage" href="#/langage/${l.id}" style="--c:${l.couleur}">
          <span class="num">${i + 1}</span>
          <div>
            <strong>${esc(l.nom)}</strong>
            <small>${esc(l.pourquoi)}</small>
            ${barre(D.avancementLangage(l.id), l.couleur)}
          </div>
          <span class="nb">${l.chapitres.length} ch.</span>
        </a>`).join('')}
    </div>
  </section>`;
  if (!pythonPret() && navigator.onLine !== undefined) setTimeout(() => chargerPython().catch(() => {}), 1500);
}

// ================= Langage =================
function pageLangage(id) {
  const l = lg(id);
  if (!l) return introuvable();
  definirTitre(l.nom, '#/');
  activerOnglet('cours');
  app.innerHTML = `
  <section>
    <div class="entete-langage" style="--c:${l.couleur}">
      <div class="texte">${l.descriptionHtml}</div>
      <div class="actions"><a class="bouton" href="#/bac/${l.id}">Bac à sable ${esc(l.nom)}</a></div>
    </div>
    <ol class="chapitres">
      ${l.chapitres.map((cid) => {
        const c = D.contenu.chapitres[cid];
        const a = D.avancement(cid);
        return `<li><a href="#/chapitre/${cid}" class="${a >= 1 ? 'fini' : ''}">
          <span class="ordre" style="--c:${l.couleur}">${a >= 1 ? '✓' : c.ordre}</span>
          <div><strong>${esc(c.titre)}</strong><small>${esc(c.resume)}</small>
          <small class="meta">≈ ${c.duree} min · ${c.exercices.length} exercice${c.exercices.length > 1 ? 's' : ''} · ${c.quiz.length} questions</small>
          ${barre(a, l.couleur)}</div></a></li>`;
      }).join('')}
    </ol>
    ${l.aVenir && l.aVenir.length ? `<h3>Chapitres prévus ensuite</h3><ul class="a-venir">${l.aVenir.map((t) => `<li>${esc(t)}</li>`).join('')}</ul>` : ''}
    <h3>Références officielles</h3>
    <ul class="liens">${(l.references || []).map((r) => `<li><a href="${esc(r.url)}" target="_blank" rel="noopener">${esc(r.titre)}</a></li>`).join('')}</ul>
  </section>`;
}

// ================= Chapitre =================
function pageChapitre(id, onglet = 'cours') {
  const ch = D.contenu.chapitres[id];
  if (!ch) return introuvable();
  const l = lg(ch.langage);
  definirTitre(`${l.nom} · ${ch.ordre}`, `#/langage/${l.id}`);
  activerOnglet('cours');
  const nbOk = ch.exercices.filter((e) => D.etatExo(e.id).reussi).length;
  const q = D.prog().quiz[id];
  const onglets = [
    ['cours', 'Cours'],
    ['exercices', `Exercices ${nbOk}/${ch.exercices.length}`],
    ['quiz', q ? `Quiz ${q.meilleur}/${q.total}` : 'Quiz'],
    ['cartes', 'Cartes'],
  ];
  app.innerHTML = `
  <section class="chapitre" style="--c:${l.couleur}">
    <h1>${esc(ch.titre)}</h1>
    <nav class="onglets">${onglets.map(([k, t]) => `<a href="#/chapitre/${id}/${k}" class="${k === onglet ? 'actif' : ''}">${t}</a>`).join('')}</nav>
    <div id="corps"></div>
  </section>`;
  const corps = document.getElementById('corps');
  if (onglet === 'cours') ongletCours(ch, corps);
  else if (onglet === 'exercices') ongletExercices(ch, corps);
  else if (onglet === 'quiz') ongletQuiz(ch, corps);
  else ongletCartes(ch, corps);
  window.scrollTo(0, 0);
}

function ongletCours(ch, corps) {
  const lu = D.prog().lus[ch.id];
  corps.innerHTML = `
    ${ch.objectifs.length ? `<div class="objectifs"><b>À la fin de ce chapitre, tu sauras :</b><ul>${ch.objectifs.map((o) => `<li>${esc(o)}</li>`).join('')}</ul></div>` : ''}
    <article class="cours">${ch.coursHtml}</article>
    <div class="fin-cours">
      <button class="bouton principal" id="lu">${lu ? 'Passer aux exercices →' : 'J’ai lu ce chapitre → exercices'}</button>
      <p class="aide">Les cartes du chapitre rejoignent tes révisions quand tu le marques comme lu.</p>
    </div>`;
  corps.querySelectorAll('[data-essai]').forEach((b) => {
    b.onclick = () => {
      const e = ch.essais[Number(b.dataset.essai)];
      const cible = e.langage === 'html' || e.langage === 'css' || e.langage === 'javascript' || e.langage === 'python' || e.langage === 'java' || e.langage === 'rust' ? e.langage : ch.langage;
      location.hash = `#/bac/${cible}?essai=${ch.id}.${b.dataset.essai}`;
    };
  });
  document.getElementById('lu').onclick = () => {
    D.marquerLu(ch.id);
    location.hash = `#/chapitre/${ch.id}/exercices`;
  };
}

function ongletExercices(ch, corps) {
  corps.innerHTML = `<ol class="exercices">${ch.exercices.map((ex) => {
    const e = D.etatExo(ex.id);
    return `<li><a href="#/exercice/${ex.id}" class="${e.reussi ? 'fini' : ''}">
      <span class="etat">${e.reussi ? '✓' : e.essais ? '…' : '○'}</span>
      <div><strong>${esc(ex.titre)}</strong><small>${ex.type === 'sortie' ? 'Produire la bonne sortie' : ex.type === 'dom' ? 'Page vérifiée automatiquement' : 'Code vérifié par des tests'}${e.essais ? ` · ${e.essais} essai${e.essais > 1 ? 's' : ''}` : ''}</small></div>
    </a></li>`;
  }).join('')}</ol>
  ${['java', 'rust'].includes(ch.langage) ? '<p class="aide">Java et Rust sont compilés sur un serveur : il faut une connexion Internet pour exécuter et vérifier.</p>' : ''}`;
}

function ongletQuiz(ch, corps) {
  if (!ch.quiz.length) {
    corps.innerHTML = '<p class="info">Pas de quiz pour ce chapitre.</p>';
    return;
  }
  const ordre = ch.quiz.map((_, i) => i);
  let i = 0;
  let score = 0;
  const montrer = () => {
    if (i >= ordre.length) {
      D.noterQuiz(ch.id, score, ordre.length);
      const r = score / ordre.length;
      corps.innerHTML = `<div class="resultat-quiz ${r >= 0.8 ? 'ok' : ''}">
        <b>${score} / ${ordre.length}</b>
        <p>${r === 1 ? 'Parfait.' : r >= 0.8 ? 'Validé (80 % minimum).' : 'Pas encore validé : relis les passages concernés puis recommence.'}</p>
        <button class="bouton" id="refaire">Recommencer</button></div>`;
      document.getElementById('refaire').onclick = () => {
        i = 0;
        score = 0;
        montrer();
      };
      return;
    }
    const q = ch.quiz[ordre[i]];
    const libre = !q.choix.length;
    const multiple = q.choix.filter((c) => c.juste).length > 1;
    corps.innerHTML = `<div class="question">
      <small>Question ${i + 1} / ${ordre.length}${multiple ? ' · plusieurs réponses' : ''}</small>
      <div class="enonce">${q.questionHtml}</div>
      ${libre ? `<input id="rep" autocomplete="off" autocapitalize="off" spellcheck="false" placeholder="Ta réponse"><button class="bouton principal" id="valider">Valider</button>`
        : `<div class="choix">${q.choix.map((c, k) => `<button data-k="${k}">${c.html}</button>`).join('')}</div>${multiple ? '<button class="bouton principal" id="valider">Valider</button>' : ''}`}
      <div id="retour-q"></div></div>`;
    const choisis = new Set();
    const corriger = () => {
      let juste;
      if (libre) {
        const v = document.getElementById('rep').value.trim().toLowerCase().replace(/\s+/g, ' ');
        juste = q.reponses.some((r) => r.toLowerCase() === v);
      } else {
        juste = q.choix.every((c, k) => c.juste === choisis.has(k));
        corps.querySelectorAll('.choix button').forEach((b) => {
          const c = q.choix[Number(b.dataset.k)];
          b.disabled = true;
          if (c.juste) b.classList.add('juste');
          else if (choisis.has(Number(b.dataset.k))) b.classList.add('faux');
        });
      }
      if (juste) score++;
      const v = document.getElementById('valider');
      if (v) v.remove();
      document.getElementById('retour-q').innerHTML = `<div class="correction ${juste ? 'ok' : 'ko'}">
        <b>${juste ? 'Juste' : 'Faux'}</b>${libre && !juste ? ` · réponse attendue : <code>${esc(q.reponses[0])}</code>` : ''}
        ${q.explicationHtml || ''}</div><button class="bouton principal" id="suivante">${i + 1 < ordre.length ? 'Question suivante' : 'Voir le score'}</button>`;
      document.getElementById('suivante').onclick = () => {
        i++;
        montrer();
      };
    };
    if (libre) {
      document.getElementById('valider').onclick = corriger;
      document.getElementById('rep').onkeydown = (e) => e.key === 'Enter' && corriger();
    } else {
      corps.querySelectorAll('.choix button').forEach((b) => {
        b.onclick = () => {
          const k = Number(b.dataset.k);
          if (!multiple) {
            choisis.add(k);
            return corriger();
          }
          if (choisis.has(k)) choisis.delete(k);
          else choisis.add(k);
          b.classList.toggle('choisi');
        };
      });
      if (multiple) document.getElementById('valider').onclick = corriger;
    }
  };
  montrer();
}

function ongletCartes(ch, corps) {
  corps.innerHTML = `<p class="aide">Touche une carte pour voir la réponse. ${D.prog().lus[ch.id] ? 'Ces cartes sont dans tes révisions.' : 'Marque le cours comme lu pour les ajouter à tes révisions.'}</p>
    <div class="paquet">${ch.cartes.map((c) => `<div class="flash"><div class="q">${c.qHtml}</div><div class="r">${c.rHtml}</div></div>`).join('')}</div>`;
  corps.querySelectorAll('.flash').forEach((f) => (f.onclick = () => f.classList.toggle('retournee')));
}

// ================= Exercice =================
function trouverExo(id) {
  for (const ch of Object.values(D.contenu.chapitres)) {
    const i = ch.exercices.findIndex((e) => e.id === id);
    if (i >= 0) return { ch, ex: ch.exercices[i], i };
  }
  return {};
}

function afficherResultat(zone, r, langage, verification) {
  const lignes = [];
  if (verification) {
    lignes.push(`<div class="verdict ${r.reussi ? 'ok' : 'ko'}">${r.reussi ? '✓ Réussi' : '✗ Pas encore'}</div>`);
    if (r.resultats.length) {
      lignes.push(`<ul class="tests">${r.resultats.map((t) => `<li class="${t.ok ? 'ok' : 'ko'}">${t.ok ? '✓' : '✗'} ${esc(t.msg)}${t.detail ? `<small>${esc(t.detail)}</small>` : ''}</li>`).join('')}</ul>`);
    }
  }
  if (r.erreur) {
    const exp = expliquer(langage, r.erreur.texte);
    lignes.push(`<div class="erreur ${r.erreur.douce ? 'douce' : ''}"><b>${esc(r.erreur.type)}</b><pre>${esc(r.erreur.texte)}</pre>${exp ? `<p class="explication"><b>En clair :</b> ${esc(exp)}</p>` : ''}</div>`);
  }
  if (r.sortie && r.sortie.trim()) lignes.push(`<div class="sortie"><small>Sortie</small><pre>${esc(r.sortie)}</pre></div>`);
  else if (!verification && !r.erreur) lignes.push('<p class="aide">Le programme s’est exécuté sans rien afficher.</p>');
  zone.innerHTML = lignes.join('');
  zone.hidden = false;
}

function pageExercice(id) {
  const { ch, ex, i } = trouverExo(id);
  if (!ex) return introuvable();
  const l = lg(ex.langage);
  definirTitre(`${ch.titre} · ex. ${i + 1}/${ch.exercices.length}`, `#/chapitre/${ch.id}/exercices`);
  activerOnglet('cours');
  const etat = D.etatExo(id);
  const dom = ex.type === 'dom';
  const distant = ['java', 'rust'].includes(ex.langage);
  let indicesVus = 0;
  app.innerHTML = `
  <section class="exercice" style="--c:${l.couleur}">
    <details class="consigne" open><summary>${esc(ex.titre)}</summary>${ex.consigneHtml}
      ${ex.entree ? `<div class="entree-fournie"><small>Entrée fournie au programme :</small><pre>${esc(ex.entree)}</pre></div>` : ''}
      ${ex.type === 'sortie' ? `<div class="entree-fournie"><small>Sortie attendue :</small><pre>${esc(ex.sortie)}</pre></div>` : ''}
    </details>
    ${ex.htmlFixeHtml ? `<details class="fixe"><summary>HTML de la page (fixe)</summary>${ex.htmlFixeHtml}</details>` : ''}
    ${ex.cssFixeHtml ? `<details class="fixe"><summary>CSS de la page (fixe)</summary>${ex.cssFixeHtml}</details>` : ''}
    ${dom ? '<nav class="onglets mini"><a data-vue="code" class="actif">Code</a><a data-vue="apercu">Aperçu</a></nav>' : ''}
    <div class="zone-edition">
      <div class="editeur" id="editeur"></div>
      ${dom ? '<div class="apercu" id="apercu" hidden><iframe id="cadre" title="Aperçu"></iframe></div>' : ''}
    </div>
    <div class="symboles" id="symboles"></div>
    <div class="actions-exo">
      <button class="bouton" id="executer">▶ Exécuter</button>
      <button class="bouton principal" id="verifier">✓ Vérifier</button>
      <button class="bouton discret" id="indice">💡 Indice</button>
      <button class="bouton discret" id="solution">Solution</button>
      <button class="bouton discret" id="reinit" title="Revenir au code de départ">↺</button>
    </div>
    <div id="indices"></div>
    <div class="resultat" id="resultat" hidden></div>
    <div id="suite"></div>
  </section>`;
  const editeur = creerEditeur(document.getElementById('editeur'), {
    langage: ex.langage,
    code: etat.code ?? ex.depart,
    surChangement: (c) => D.enregistrerCode(id, c),
  });
  nettoyages.push(() => editeur.detruire());
  barreSymboles(document.getElementById('symboles'), editeur, ex.langage);
  const zone = document.getElementById('resultat');
  const cadre = document.getElementById('cadre');

  const montrerVue = (vue) => {
    app.querySelectorAll('[data-vue]').forEach((x) => x.classList.toggle('actif', x.dataset.vue === vue));
    document.getElementById('editeur').hidden = vue !== 'code';
    document.getElementById('symboles').hidden = vue !== 'code';
    document.getElementById('apercu').hidden = vue !== 'apercu';
  };
  if (dom) {
    app.querySelectorAll('[data-vue]').forEach((a) => {
      a.onclick = () => {
        montrerVue(a.dataset.vue);
        if (a.dataset.vue === 'apercu') executerPage(cadre, ex.langage, editeur.lire(), ex);
      };
    });
  }
  const occupe = async (bouton, texte, f) => {
    const t = bouton.textContent;
    app.querySelectorAll('.actions-exo button').forEach((b) => (b.disabled = true));
    bouton.textContent = texte;
    try {
      await f();
    } catch (e) {
      afficherResultat(zone, { sortie: '', resultats: [], erreur: { type: 'Problème', texte: e.message } }, ex.langage, false);
    } finally {
      bouton.textContent = t;
      app.querySelectorAll('.actions-exo button').forEach((b) => (b.disabled = false));
    }
  };
  const attente = () => (ex.langage === 'python' && !pythonPret() ? 'Chargement de Python…' : distant ? 'Compilation…' : '…');

  document.getElementById('executer').onclick = (e) =>
    occupe(e.target, attente(), async () => {
      if (dom) {
        montrerVue('apercu');
        const r = await executerPage(cadre, ex.langage, editeur.lire(), ex);
        if (r.erreur || r.sortie) afficherResultat(zone, r, ex.langage, false);
        return;
      }
      const r = await executer(ex.langage, editeur.lire(), ex.entree || '');
      afficherResultat(zone, r, ex.langage, false);
      zone.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    });

  document.getElementById('verifier').onclick = (e) =>
    occupe(e.target, attente(), async () => {
      // L'aperçu doit être visible : une iframe masquée n'a pas de mise en page (largeurs, flex, grid, media queries).
      if (dom) montrerVue('apercu');
      const r = await verifier(ex, editeur.lire(), cadre);
      if (!(r.erreur && r.erreur.reseau)) D.enregistrerEssai(id, r.reussi);
      afficherResultat(zone, r, ex.langage, true);
      zone.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
      if (r.reussi) {
        const suivant = ch.exercices[i + 1];
        document.getElementById('suite').innerHTML = suivant
          ? `<a class="bouton principal large" href="#/exercice/${suivant.id}">Exercice suivant →</a>`
          : `<a class="bouton principal large" href="#/chapitre/${ch.id}/quiz">Tous les exercices sont faits : passe au quiz →</a>`;
      }
    });

  document.getElementById('indice').onclick = () => {
    if (!ex.indices.length) {
      document.getElementById('indices').innerHTML = '<p class="aide">Pas d’indice pour cet exercice : relis la consigne et le cours.</p>';
      return;
    }
    indicesVus = Math.min(indicesVus + 1, ex.indices.length);
    document.getElementById('indices').innerHTML = ex.indicesHtml
      .slice(0, indicesVus)
      .map((h, k) => `<div class="indice"><small>Indice ${k + 1}/${ex.indices.length}</small>${h}</div>`)
      .join('');
  };

  document.getElementById('solution').onclick = () => {
    const essais = D.etatExo(id).essais || 0;
    if (essais < 2 && !confirm('Tu n’as fait que ' + essais + ' vérification(s). On retient bien mieux en cherchant encore un peu. Voir la solution quand même ?')) return;
    const div = document.getElementById('indices');
    div.innerHTML = `<div class="indice solution"><small>Solution</small><pre><code>${esc(ex.solution)}</code></pre>
      <button class="bouton" id="copier-sol">Mettre dans l’éditeur</button>
      <p class="aide">Conseil : ferme la solution et retape-la de mémoire dans 10 minutes.</p></div>`;
    document.getElementById('copier-sol').onclick = () => editeur.ecrire(ex.solution);
  };

  document.getElementById('reinit').onclick = () => {
    if (confirm('Effacer ton code et revenir au code de départ ?')) editeur.ecrire(ex.depart);
  };
  if (ex.langage === 'python' && !pythonPret()) chargerPython().catch(() => {});
}

// ================= Bac à sable =================
const EXEMPLES = {
  python: 'nom = "Steve"\nfor i in range(3):\n    print(f"{i} : bonjour {nom}")\n',
  javascript: 'const blocs = ["terre", "pierre", "bois"];\nfor (const b of blocs) {\n  console.log(b.toUpperCase());\n}\n',
  html: '<!DOCTYPE html>\n<html lang="fr">\n<head>\n  <meta charset="utf-8">\n  <style>\n    body { font-family: sans-serif; padding: 16px; }\n  </style>\n</head>\n<body>\n  <h1>Bonjour</h1>\n  <button onclick="this.textContent = \'Cliqué !\'">Clique</button>\n</body>\n</html>\n',
  css: 'h1 {\n  color: tomato;\n}\n\n.carte {\n  padding: 12px;\n  border-radius: 8px;\n  background: #eef;\n}\n',
  java: 'class Main {\n    public static void main(String[] args) {\n        for (int i = 1; i <= 3; i++) {\n            System.out.println("Ligne " + i);\n        }\n    }\n}\n',
  rust: 'fn main() {\n    let blocs = vec!["terre", "pierre", "bois"];\n    for (i, b) in blocs.iter().enumerate() {\n        println!("{i} : {b}");\n    }\n}\n',
};
const PAGE_CSS = '<!DOCTYPE html>\n<html lang="fr"><head><meta charset="utf-8"></head><body>\n<h1>Titre</h1>\n<p>Un paragraphe avec un <a href="#">lien</a>.</p>\n<div class="carte">Une carte</div>\n<ul><li>Un</li><li>Deux</li><li>Trois</li></ul>\n</body></html>';

function pageBac(langage, essai) {
  const langs = ['python', 'html', 'css', 'javascript', 'java', 'rust'];
  if (!langs.includes(langage)) langage = 'python';
  definirTitre('Bac à sable');
  activerOnglet('bac');
  const p = D.prog();
  let code = p.bac[langage] ?? EXEMPLES[langage];
  if (essai) {
    const [cid, n] = essai.split('.');
    const e = D.contenu.chapitres[cid] && D.contenu.chapitres[cid].essais[Number(n)];
    if (e) code = e.code;
  }
  const web = langage === 'html' || langage === 'css';
  app.innerHTML = `
  <section class="bac">
    <nav class="puces">${langs.map((x) => `<a href="#/bac/${x}" class="${x === langage ? 'actif' : ''}" style="--c:${lg(x).couleur}">${esc(lg(x).nom)}</a>`).join('')}</nav>
    <div class="editeur" id="editeur"></div>
    <div class="symboles" id="symboles"></div>
    ${web ? '' : '<details class="entree"><summary>Entrée (pour input / prompt / Scanner / stdin)</summary><textarea id="entree" rows="3" placeholder="Une valeur par ligne"></textarea></details>'}
    <div class="actions-exo">
      <button class="bouton principal" id="executer">▶ Exécuter</button>
      <button class="bouton discret" id="exemple">Exemple</button>
      <button class="bouton discret" id="vider">Vider</button>
    </div>
    ${web ? '<div class="apercu"><iframe id="cadre" title="Aperçu"></iframe></div>' : ''}
    <div class="resultat" id="resultat" hidden></div>
    ${['java', 'rust'].includes(langage) ? '<p class="aide">Exécution sur un serveur (Internet requis). En Java, la classe qui contient main doit être la première du fichier.</p>' : ''}
  </section>`;
  const editeur = creerEditeur(document.getElementById('editeur'), {
    langage,
    code,
    surChangement: (c) => {
      p.bac[langage] = c;
      D.sauver();
    },
  });
  if (essai) {
    p.bac[langage] = code;
    D.sauver();
  }
  nettoyages.push(() => editeur.detruire());
  barreSymboles(document.getElementById('symboles'), editeur, langage);
  const zone = document.getElementById('resultat');
  const cadre = document.getElementById('cadre');
  const lancer = async (b) => {
    b.disabled = true;
    const t = b.textContent;
    b.textContent = langage === 'python' && !pythonPret() ? 'Chargement de Python…' : '…';
    try {
      if (web) {
        const r = await executerPage(cadre, langage, editeur.lire(), langage === 'css' ? { html: PAGE_CSS } : {});
        if (r.erreur || r.sortie) afficherResultat(zone, r, 'javascript', false);
        else zone.hidden = true;
      } else {
        const r = await executer(langage, editeur.lire(), document.getElementById('entree').value);
        afficherResultat(zone, r, langage, false);
      }
    } finally {
      b.disabled = false;
      b.textContent = t;
    }
  };
  document.getElementById('executer').onclick = (e) => lancer(e.target);
  document.getElementById('exemple').onclick = () => editeur.ecrire(EXEMPLES[langage]);
  document.getElementById('vider').onclick = () => confirm('Tout effacer ?') && editeur.ecrire('');
  if (web) lancer(document.getElementById('executer'));
}

// ================= Révisions =================
function pageRevisions() {
  definirTitre('Révisions');
  activerOnglet('revisions');
  const ids = D.cartesDues();
  let k = 0;
  let sues = 0;
  const montrer = () => {
    if (k >= ids.length) {
      const total = Object.keys(D.prog().cartes).length;
      app.innerHTML = `<section class="revisions"><div class="info">
        ${ids.length ? `<b>Séance terminée : ${sues}/${ids.length} sues.</b>` : '<b>Rien à réviser aujourd’hui.</b>'}
        <p>${total ? `Tu as ${total} cartes en tout. Une carte sue revient de plus en plus tard (1, 2, 4, 8, 16, 32 jours) ; une carte ratée revient demain.` : 'Les cartes d’un chapitre arrivent ici quand tu marques son cours comme lu.'}</p></div></section>`;
      return;
    }
    const { chapitre, carte } = D.carte(ids[k]);
    const l = lg(chapitre.langage);
    app.innerHTML = `<section class="revisions" style="--c:${l.couleur}">
      <small>${k + 1} / ${ids.length} · ${esc(l.nom)} · ${esc(chapitre.titre)}</small>
      <div class="flash grande"><div class="q">${carte.qHtml}</div><div class="r" id="r" hidden>${carte.rHtml}</div></div>
      <div class="actions-carte" id="actions"><button class="bouton principal large" id="voir">Afficher la réponse</button></div>
    </section>`;
    document.getElementById('voir').onclick = () => {
      document.getElementById('r').hidden = false;
      document.getElementById('actions').innerHTML = '<button class="bouton ko" id="non">À revoir</button><button class="bouton ok" id="oui">Je savais</button>';
      document.getElementById('non').onclick = () => {
        D.repondreCarte(ids[k++], false);
        montrer();
      };
      document.getElementById('oui').onclick = () => {
        sues++;
        D.repondreCarte(ids[k++], true);
        montrer();
      };
    };
  };
  montrer();
}

// ================= Recherche =================
function pageRecherche(q = '') {
  definirTitre('Recherche');
  activerOnglet('recherche');
  app.innerHTML = `<section class="recherche">
    <input id="q" type="search" placeholder="ex. boucle for, flexbox, ownership, HashMap…" value="${esc(q)}" autocapitalize="off">
    <div id="res"></div></section>`;
  const champ = document.getElementById('q');
  const res = document.getElementById('res');
  const normal = (s) => s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '');
  const chercher = () => {
    const v = champ.value.trim();
    history.replaceState(null, '', '#/recherche?q=' + encodeURIComponent(v));
    if (v.length < 2) {
      res.innerHTML = '<p class="aide">Cherche dans tous les cours, exercices et cartes. Tu peux aussi lancer la recherche dans la documentation officielle de chaque langage.</p>';
      return;
    }
    const mots = normal(v).split(/\s+/);
    const trouves = [];
    for (const ch of Object.values(D.contenu.chapitres)) {
      const texte = normal(`${ch.titre} ${ch.resume} ${ch.texte} ${ch.exercices.map((e) => e.titre + ' ' + e.consigne).join(' ')} ${ch.cartes.map((c) => c.q + ' ' + c.r).join(' ')}`);
      let score = 0;
      for (const m of mots) {
        const n = texte.split(m).length - 1;
        if (!n) {
          score = 0;
          break;
        }
        score += n + (normal(ch.titre).includes(m) ? 20 : 0);
      }
      if (score) {
        const brut = ch.texte;
        const pos = normal(brut).indexOf(mots[0]);
        const extrait = pos >= 0 ? brut.slice(Math.max(0, pos - 60), pos + 120) : ch.resume;
        trouves.push({ ch, score, extrait });
      }
    }
    trouves.sort((a, b) => b.score - a.score);
    const enc = encodeURIComponent(v);
    res.innerHTML = `
      ${trouves.length ? `<ul class="resultats">${trouves.slice(0, 30).map((t) => `<li><a href="#/chapitre/${t.ch.id}"><span class="pastille" style="background:${lg(t.ch.langage).couleur}">${esc(lg(t.ch.langage).nom)}</span><strong>${esc(t.ch.titre)}</strong><small>…${esc(t.extrait)}…</small></a></li>`).join('')}</ul>` : '<p class="aide">Rien dans les cours de l’appli.</p>'}
      <h3>Chercher « ${esc(v)} » dans la documentation officielle</h3>
      <ul class="liens">${D.contenu.langages.map((l) => `<li><a target="_blank" rel="noopener" href="${esc(l.rechercheDoc.replace('{q}', enc))}">${esc(l.nom)} — ${esc(l.nomDoc)}</a></li>`).join('')}
      <li><a target="_blank" rel="noopener" href="https://duckduckgo.com/?q=${enc}">Recherche web (DuckDuckGo)</a></li></ul>`;
  };
  let minuterie;
  champ.oninput = () => {
    clearTimeout(minuterie);
    minuterie = setTimeout(chercher, 200);
  };
  chercher();
  if (!q) champ.focus();
}

// ================= Réglages =================
function pageReglages() {
  definirTitre('Réglages', '#/');
  activerOnglet('');
  const taille = Number(localStorage.getItem('socle.police') || 15);
  app.innerHTML = `<section class="reglages">
    <h3>Taille du code</h3>
    <div class="ligne"><button class="bouton" id="moins">A−</button><span id="taille">${taille} px</span><button class="bouton" id="plus">A+</button></div>
    <h3>Sauvegarde de ta progression</h3>
    <p class="aide">Ta progression reste dans le téléphone. Copie ce texte pour la garder ailleurs (notes, mail), et colle-le ici pour la restaurer.</p>
    <textarea id="sauvegarde" rows="4"></textarea>
    <div class="ligne"><button class="bouton" id="exporter">Afficher ma sauvegarde</button><button class="bouton" id="importer">Restaurer</button></div>
    <h3>Remise à zéro</h3>
    <button class="bouton ko" id="raz">Effacer toute ma progression</button>
    <h3>À propos</h3>
    <p class="aide">Socle ${esc(D.contenu.version)}. Python tourne dans le téléphone (Pyodide, hors ligne). Java et Rust sont compilés en ligne par Wandbox et Rust Playground : ton code leur est envoyé, rien d’autre.
    Logiciels libres utilisés : Pyodide (MPL 2.0), CodeMirror (MIT), highlight.js (BSD), marked (MIT).</p>
  </section>`;
  const maj = (d) => {
    const t = Math.max(12, Math.min(22, Number(localStorage.getItem('socle.police') || 15) + d));
    localStorage.setItem('socle.police', t);
    document.getElementById('taille').textContent = t + ' px';
  };
  document.getElementById('moins').onclick = () => maj(-1);
  document.getElementById('plus').onclick = () => maj(1);
  document.getElementById('exporter').onclick = () => {
    const z = document.getElementById('sauvegarde');
    z.value = D.exporter();
    z.select();
  };
  document.getElementById('importer').onclick = () => {
    try {
      D.importer(document.getElementById('sauvegarde').value);
      alert('Progression restaurée.');
    } catch (e) {
      alert(e.message);
    }
  };
  document.getElementById('raz').onclick = () => {
    if (confirm('Effacer définitivement toute ta progression ?')) {
      D.reinitialiser();
      location.hash = '#/';
    }
  };
}

function introuvable() {
  definirTitre('Introuvable', '#/');
  app.innerHTML = '<p class="info">Cette page n’existe pas (ou plus). <a href="#/">Retour à l’accueil</a></p>';
}

// ================= Routeur =================
function router() {
  nettoyages.forEach((f) => f());
  nettoyages = [];
  const [chemin, requeteTxt] = location.hash.replace(/^#/, '').split('?');
  const params = new URLSearchParams(requeteTxt || '');
  const parts = chemin.split('/').filter(Boolean);
  document.body.dataset.page = parts[0] || 'accueil';
  document.body.classList.remove('saisie');
  const dernier = D.prog().dernier && D.contenu.chapitres[D.prog().dernier];
  document.querySelector('[data-nav="cours"]').href = '#/langage/' + (dernier ? dernier.langage : D.contenu.langages[0].id);
  switch (parts[0]) {
    case undefined:
      return accueil();
    case 'langage':
      return pageLangage(parts[1]);
    case 'chapitre':
      return pageChapitre(parts[1], parts[2]);
    case 'exercice':
      return pageExercice(parts[1]);
    case 'bac':
      return pageBac(parts[1], params.get('essai'));
    case 'revisions':
      return pageRevisions();
    case 'recherche':
      return pageRecherche(params.get('q') || '');
    case 'reglages':
      return pageReglages();
    default:
      return introuvable();
  }
}

// Masque la barre du bas pendant la saisie de code (le clavier prend déjà la place).
document.addEventListener('focusin', (e) => {
  if (e.target.closest && e.target.closest('.cm-editor, textarea')) document.body.classList.add('saisie');
});
document.addEventListener('focusout', () => setTimeout(() => {
  const a = document.activeElement;
  if (!(a && a.closest && a.closest('.cm-editor, textarea'))) document.body.classList.remove('saisie');
}, 100));

// Point d'entrée exposé pour les tests automatiques (outils/verifier.mjs).
window.__socle = { D, verifier, executer, chargerPython };

D.chargerContenu()
  .then(() => {
    window.addEventListener('hashchange', router);
    router();
  })
  .catch((e) => {
    app.innerHTML = `<p class="info">Impossible de charger les cours : ${esc(e.message)}</p>`;
  });
