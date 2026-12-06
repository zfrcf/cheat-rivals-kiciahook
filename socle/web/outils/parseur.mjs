// Lecture des fichiers de chapitres (contenu/<langage>/*.md).
// Format : en-tête --- clé: valeur ---, cours en Markdown, puis blocs
//   === exercice ID | Titre ... ===   === quiz ... ===   === cartes ... ===
import fs from 'node:fs';
import path from 'node:path';

export function lireChapitre(fichier) {
  const texte = fs.readFileSync(fichier, 'utf8').replace(/\r\n/g, '\n');
  const m = texte.match(/^---\n([\s\S]*?)\n---\n/);
  if (!m) throw new Error(`${fichier} : en-tête manquant`);
  const meta = {};
  for (const l of m[1].split('\n')) {
    const i = l.indexOf(':');
    if (i > 0) meta[l.slice(0, i).trim()] = l.slice(i + 1).trim();
  }
  const reste = texte.slice(m[0].length).split('\n');
  const cours = [];
  const exercices = [];
  let quiz = [];
  let cartes = [];
  let i = 0;
  let dansCode = false;
  while (i < reste.length) {
    const l = reste[i];
    if (l.startsWith('```')) dansCode = !dansCode;
    if (!dansCode && l.startsWith('=== ')) {
      const entete = l.slice(4).trim();
      const bloc = [];
      i++;
      let code = false;
      while (i < reste.length && !(reste[i] === '===' && !code)) {
        if (reste[i].startsWith('```')) code = !code;
        bloc.push(reste[i]);
        i++;
      }
      if (i >= reste.length) throw new Error(`${fichier} : bloc « ${entete} » non fermé`);
      i++;
      if (entete.startsWith('exercice')) exercices.push(lireExercice(entete, bloc, fichier, meta));
      else if (entete === 'quiz') quiz = quiz.concat(lireQuiz(bloc, fichier));
      else if (entete === 'cartes') cartes = cartes.concat(lireCartes(bloc));
      else throw new Error(`${fichier} : bloc inconnu « ${entete} »`);
      continue;
    }
    cours.push(l);
    i++;
  }
  return {
    id: meta.id,
    langage: meta.langage,
    ordre: Number(meta.ordre),
    titre: meta.titre,
    resume: meta.resume || '',
    duree: Number(meta.duree || 20),
    objectifs: (meta.objectifs || '').split(';').map((s) => s.trim()).filter(Boolean),
    cours: cours.join('\n'),
    exercices,
    quiz,
    cartes,
  };
}

function lireExercice(entete, lignes, fichier, meta) {
  const m = entete.match(/^exercice\s+(\S+)\s*\|\s*(.+)$/);
  if (!m) throw new Error(`${fichier} : en-tête d'exercice invalide « ${entete} »`);
  const ex = { id: m[1], titre: m[2].trim(), type: 'tests', langage: meta.langage, consigne: '', indices: [] };
  let section = 'consigne';
  let tampon = [];
  const fermer = () => {
    const t = tampon.join('\n');
    if (section === 'consigne') {
      const lignesC = t.split('\n');
      while (lignesC.length && /^(type|langage):/.test(lignesC[0])) {
        const [k, v] = lignesC.shift().split(':');
        ex[k.trim()] = v.trim();
      }
      ex.consigne = lignesC.join('\n').trim();
    } else if (section === 'indice') ex.indices.push(t.trim());
    else ex[section] = t.replace(/^\n+|\n+$/g, '');
    tampon = [];
  };
  for (const l of lignes) {
    const s = l.match(/^--- (depart|tests|solution|indice|sortie|entree|html|css)\s*$/);
    if (s) {
      fermer();
      section = s[1];
    } else tampon.push(l);
  }
  fermer();
  if (ex.solution === undefined) throw new Error(`${fichier} : ${ex.id} sans solution`);
  if (ex.type === 'tests' && !ex.tests) throw new Error(`${fichier} : ${ex.id} sans tests`);
  if (ex.type === 'sortie' && ex.sortie === undefined) throw new Error(`${fichier} : ${ex.id} sans sortie attendue`);
  if (ex.type === 'dom' && !ex.tests) throw new Error(`${fichier} : ${ex.id} (dom) sans tests`);
  if (ex.depart === undefined) ex.depart = '';
  return ex;
}

function lireQuiz(lignes, fichier) {
  const questions = [];
  let q = null;
  let code = false;
  for (const l of lignes) {
    if (l.startsWith('```')) code = !code;
    if (!code && l.startsWith('? ')) {
      q = { question: l.slice(2), choix: [], reponses: [], explication: '' };
      questions.push(q);
      continue;
    }
    if (!q) continue;
    if (!code && /^[+-] /.test(l)) q.choix.push({ texte: l.slice(2), juste: l[0] === '+' });
    else if (!code && l.startsWith('= ')) q.reponses.push(l.slice(2).trim());
    else if (!code && l.startsWith('> ')) q.explication += (q.explication ? '\n' : '') + l.slice(2);
    else if (!q.choix.length && !q.reponses.length && !q.explication) q.question += '\n' + l;
  }
  for (const x of questions) {
    if (!x.choix.length && !x.reponses.length) throw new Error(`${fichier} : question sans réponse : ${x.question}`);
    if (x.choix.length && !x.choix.some((c) => c.juste)) throw new Error(`${fichier} : question sans bonne réponse : ${x.question}`);
    x.question = x.question.trim();
  }
  return questions;
}

function lireCartes(lignes) {
  const cartes = [];
  let c = null;
  for (const l of lignes) {
    if (l.startsWith('Q: ')) {
      c = { q: l.slice(3), r: '' };
      cartes.push(c);
    } else if (c && l.startsWith('R: ')) c.r = l.slice(3);
    else if (c && c.r && l.trim()) c.r += '\n' + l;
  }
  return cartes;
}

export function lireTout(dossier) {
  const langages = JSON.parse(fs.readFileSync(path.join(dossier, 'langages.json'), 'utf8'));
  const chapitres = {};
  const ids = new Set();
  for (const lg of langages) {
    const rep = path.join(dossier, lg.id);
    const fichiers = fs.existsSync(rep) ? fs.readdirSync(rep).filter((f) => f.endsWith('.md')).sort() : [];
    lg.chapitres = [];
    for (const f of fichiers) {
      const ch = lireChapitre(path.join(rep, f));
      if (ch.langage !== lg.id) throw new Error(`${f} : langage ${ch.langage} ≠ ${lg.id}`);
      for (const id of [ch.id, ...ch.exercices.map((e) => e.id)]) {
        if (ids.has(id)) throw new Error(`identifiant en double : ${id}`);
        ids.add(id);
      }
      chapitres[ch.id] = ch;
      lg.chapitres.push(ch.id);
    }
    lg.chapitres.sort((a, b) => chapitres[a].ordre - chapitres[b].ordre);
  }
  return { langages, chapitres };
}
