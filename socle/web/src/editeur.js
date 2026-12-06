// Éditeur de code (CodeMirror 6) + barre de symboles pour le clavier du téléphone.
import { EditorView, keymap, lineNumbers, highlightActiveLine, drawSelection, highlightActiveLineGutter } from '@codemirror/view';
import { EditorState } from '@codemirror/state';
import { defaultKeymap, history, historyKeymap, indentWithTab, undo, redo } from '@codemirror/commands';
import { indentOnInput, bracketMatching, indentUnit, syntaxHighlighting, defaultHighlightStyle } from '@codemirror/language';
import { closeBrackets, closeBracketsKeymap } from '@codemirror/autocomplete';
import { oneDark } from '@codemirror/theme-one-dark';
import { python } from '@codemirror/lang-python';
import { javascript } from '@codemirror/lang-javascript';
import { html } from '@codemirror/lang-html';
import { css } from '@codemirror/lang-css';
import { java } from '@codemirror/lang-java';
import { rust } from '@codemirror/lang-rust';

const LANGUES = { python, javascript, html, css, java, rust };
const INDENT = { python: '    ', java: '    ', rust: '    ', javascript: '  ', html: '  ', css: '  ' };

const SYMBOLES = {
  commun: ['⇥', '(', ')', '{', '}', '[', ']', '"', "'", ':', ';', '=', '<', '>', '+', '-', '*', '/', '.', ',', '_', '!', '&', '|', '#', '%', '\\', '?', '←', '→', '↶', '↷'],
  python: ['⇥', ':', '(', ')', '[', ']', '{', '}', '"', "'", '=', '_', '.', ',', '<', '>', '+', '-', '*', '/', '#', '%', 'f"', '←', '→', '↶', '↷'],
  html: ['⇥', '<', '>', '/', '=', '"', '</', '!', '-', '#', '.', ':', ';', '{', '}', '(', ')', '←', '→', '↶', '↷'],
  css: ['⇥', '{', '}', ':', ';', '.', '#', '-', '%', '(', ')', ',', '"', '>', '*', '←', '→', '↶', '↷'],
  rust: ['⇥', '{', '}', '(', ')', ';', ':', '::', '&', '&mut ', '->', '=>', '<', '>', '"', '[', ']', '!', '.', ',', '=', '_', '|', '?', '←', '→', '↶', '↷'],
  java: ['⇥', '{', '}', '(', ')', ';', '"', '.', '=', '[', ']', '<', '>', '+', '-', '!', '&', '|', ',', ':', '?', '->', '←', '→', '↶', '↷'],
  javascript: ['⇥', '{', '}', '(', ')', ';', '=>', '`', '${', '"', "'", '.', '=', '[', ']', '<', '>', '!', '&', '|', ',', ':', '?', '←', '→', '↶', '↷'],
};

const PAIRES = { '(': ')', '[': ']', '{': '}', '"': '"', "'": "'", '`': '`', '${': '}', 'f"': '"' };

export function creerEditeur(parent, { langage, code = '', surChangement, lectureSeule = false }) {
  const taille = Number(localStorage.getItem('socle.police') || 15);
  const vue = new EditorView({
    parent,
    state: EditorState.create({
      doc: code,
      extensions: [
        lineNumbers(),
        highlightActiveLineGutter(),
        highlightActiveLine(),
        drawSelection(),
        history(),
        indentOnInput(),
        bracketMatching(),
        closeBrackets(),
        indentUnit.of(INDENT[langage] || '    '),
        EditorState.tabSize.of(4),
        keymap.of([...closeBracketsKeymap, ...defaultKeymap, ...historyKeymap, indentWithTab]),
        LANGUES[langage] ? LANGUES[langage]() : [],
        oneDark,
        syntaxHighlighting(defaultHighlightStyle, { fallback: true }),
        EditorView.lineWrapping,
        EditorState.readOnly.of(lectureSeule),
        EditorView.theme({
          '&': { fontSize: taille + 'px', height: '100%' },
          '.cm-scroller': { fontFamily: 'ui-monospace, "Roboto Mono", "DejaVu Sans Mono", monospace', lineHeight: '1.5' },
          '.cm-content': { paddingBottom: '40px' },
        }),
        EditorView.contentAttributes.of({ autocapitalize: 'off', autocorrect: 'off', spellcheck: 'false' }),
        EditorView.updateListener.of((u) => {
          if (u.docChanged && surChangement) surChangement(u.state.doc.toString());
        }),
      ],
    }),
  });
  return {
    vue,
    lire: () => vue.state.doc.toString(),
    ecrire: (t) => vue.dispatch({ changes: { from: 0, to: vue.state.doc.length, insert: t } }),
    detruire: () => vue.destroy(),
  };
}

export function barreSymboles(conteneur, editeur, langage) {
  const liste = SYMBOLES[langage] || SYMBOLES.commun;
  conteneur.innerHTML = liste.map((s) => `<button type="button" data-s="${s.replace(/"/g, '&quot;')}">${s.replace(/</g, '&lt;')}</button>`).join('');
  conteneur.addEventListener('mousedown', (e) => e.preventDefault()); // garde le focus et le clavier
  conteneur.addEventListener('click', (e) => {
    const b = e.target.closest('button');
    if (!b) return;
    const s = b.dataset.s;
    const v = editeur.vue;
    v.focus();
    const sel = v.state.selection.main;
    if (s === '↶') return undo(v);
    if (s === '↷') return redo(v);
    if (s === '←' || s === '→') {
      const pos = Math.max(0, Math.min(v.state.doc.length, sel.head + (s === '←' ? -1 : 1)));
      return v.dispatch({ selection: { anchor: pos } });
    }
    let texte = s === '⇥' ? INDENT[langage] || '    ' : s;
    let recul = 0;
    if (PAIRES[s] && sel.empty) {
      texte = s + PAIRES[s];
      recul = PAIRES[s].length;
    }
    v.dispatch({
      changes: { from: sel.from, to: sel.to, insert: texte },
      selection: { anchor: sel.from + texte.length - recul },
    });
  });
}
