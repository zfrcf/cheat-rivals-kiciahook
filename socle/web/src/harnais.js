// Construction des programmes de vérification, partagée entre l'appli
// et le script outils/verifier.mjs (aucune dépendance au DOM ici).
// Convention : les tests écrivent des lignes « @@OK message » ou
// « @@KO message @@ détail » sur la sortie standard.

export const MARQUEUR = '@@';

// Sépare les lignes de résultats des lignes de sortie normales.
export function lireMarqueurs(texte) {
  const resultats = [];
  const sortie = [];
  let exception = null;
  for (const ligne of (texte || '').split('\n')) {
    if (ligne.startsWith('@@OK ') || ligne.startsWith('@@KO ')) {
      const reste = ligne.slice(5);
      const i = reste.indexOf(' @@ ');
      const msg = i >= 0 ? reste.slice(0, i) : reste;
      const detail = i >= 0 ? reste.slice(i + 4) : null;
      resultats.push({ ok: ligne.startsWith('@@OK'), msg, detail });
    } else if (ligne.startsWith('@@EX ')) {
      exception = ligne.slice(5);
    } else {
      sortie.push(ligne);
    }
  }
  return { resultats, sortie: sortie.join('\n'), exception };
}

// Compare deux sorties en ignorant les espaces en fin de ligne
// et les lignes vides finales.
export function normaliserSortie(s) {
  return (s || '')
    .replace(/\r\n/g, '\n')
    .split('\n')
    .map((l) => l.replace(/\s+$/, ''))
    .join('\n')
    .replace(/\n+$/, '');
}

export function comparerSortie(obtenue, attendue) {
  const a = normaliserSortie(attendue);
  const o = normaliserSortie(obtenue);
  if (a === o) return { ok: true, msg: 'La sortie est exactement celle attendue' };
  const la = a.split('\n');
  const lo = o.split('\n');
  for (let i = 0; i < Math.max(la.length, lo.length); i++) {
    if (la[i] !== lo[i]) {
      return {
        ok: false,
        msg: `Ligne ${i + 1} différente`,
        detail: `attendu « ${la[i] ?? '(rien)'} », obtenu « ${lo[i] ?? '(rien)'} »`,
      };
    }
  }
  return { ok: false, msg: 'Sortie différente' };
}

// ---------- Java ----------
// Le code de l'élève est placé après une classe Main qui exécute les tests.
// Les « import » de l'élève sont remontés en tête du fichier.
export function programmeJava(code, tests) {
  if (!tests) return code;
  const imports = [];
  const corps = [];
  for (const ligne of code.split('\n')) {
    if (/^\s*import\s+[\w.*]+\s*;\s*$/.test(ligne)) imports.push(ligne.trim());
    else corps.push(ligne);
  }
  return [
    'import java.util.*;',
    ...imports,
    'class Main {',
    '  static void ok(boolean c, String m) { System.out.println((c ? "@@OK " : "@@KO ") + m); }',
    '  static void egal(Object obtenu, Object attendu, String m) {',
    '    boolean c = Objects.equals(obtenu, attendu);',
    '    System.out.println((c ? "@@OK " : "@@KO ") + m + (c ? "" : " @@ attendu " + attendu + ", obtenu " + obtenu));',
    '  }',
    '  public static void main(String[] args) {',
    '    try {',
    tests,
    '    } catch (Throwable t) { System.out.println("@@EX " + t); }',
    '  }',
    '}',
    ...corps,
  ].join('\n');
}

// ---------- Rust ----------
export function programmeRust(code, tests) {
  if (!tests) return code;
  return [
    code,
    '',
    '#[allow(dead_code)]',
    'fn ok(c: bool, m: &str) { println!("{} {}", if c { "@@OK" } else { "@@KO" }, m); }',
    '#[allow(dead_code)]',
    'fn egal<T: PartialEq + std::fmt::Debug>(obtenu: T, attendu: T, m: &str) {',
    '    if obtenu == attendu { println!("@@OK {}", m); }',
    '    else { println!("@@KO {} @@ attendu {:?}, obtenu {:?}", m, attendu, obtenu); }',
    '}',
    'fn main() {',
    tests,
    '}',
  ].join('\n');
}

// ---------- Python (exécution distante, secours si Pyodide indisponible) ----------
export function programmePython(code, tests) {
  if (!tests) return code;
  return [
    code,
    '',
    '__code_eleve = ' + JSON.stringify(code),
    'def relancer(avant, apres):',
    '    ns2 = {"__name__": "__main__", "print": lambda *a, **k: None}',
    '    exec(__code_eleve.replace(avant, apres, 1), ns2)',
    '    return ns2',
    'def ok(c, m):',
    '    print(("@@OK " if c else "@@KO ") + str(m))',
    'def egal(obtenu, attendu, m):',
    '    if obtenu == attendu: print("@@OK " + str(m))',
    '    else: print("@@KO " + str(m) + " @@ attendu " + repr(attendu) + ", obtenu " + repr(obtenu))',
    'try:',
    tests.split('\n').map((l) => '    ' + l).join('\n'),
    'except BaseException as _e:',
    '    print("@@EX " + type(_e).__name__ + ": " + str(_e))',
  ].join('\n');
}

// Exécuteur Python local (Pyodide) : défini une fois au chargement.
export const RUNNER_PYTHON = `
import sys, io, time, traceback, json

class _SocleDelai(BaseException):
    pass

def _socle_executer(code, tests, entree, delai):
    sortie = io.StringIO()
    resultats = []
    lignes = iter(entree.split("\\n")) if entree else iter(())
    def _input(invite=""):
        sortie.write(str(invite))
        try:
            l = next(lignes)
        except StopIteration:
            raise EOFError("input() n'a plus rien à lire : ajoute des lignes dans le champ « Entrée »")
        return l
    def ok(c, m):
        resultats.append([bool(c), str(m), None])
    def egal(obtenu, attendu, m):
        c = obtenu == attendu
        resultats.append([c, str(m), None if c else "attendu " + repr(attendu) + ", obtenu " + repr(obtenu)])
    ns = {"__name__": "__main__", "input": _input}
    debut = time.monotonic()
    compte = [0]
    def trace(frame, event, arg):
        compte[0] += 1
        if compte[0] % 2000 == 0 and time.monotonic() - debut > delai:
            raise _SocleDelai()
        return trace
    erreur = None
    o_out, o_err = sys.stdout, sys.stderr
    sys.stdout = sortie
    sys.stderr = sortie
    sys.settrace(trace)
    phase = "code"
    try:
        exec(compile(code, "<ton code>", "exec"), ns)
        if tests:
            phase = "tests"
            ns_tests = dict(ns)
            def relancer(avant, apres):
                # Réexécute ton code avec une valeur changée : vérifie que tu n'as pas écrit le résultat « en dur ».
                ns2 = {"__name__": "__main__", "input": _input, "print": lambda *a, **k: None}
                exec(compile(code.replace(avant, apres, 1), "<ton code>", "exec"), ns2)
                return ns2
            ns_tests.update({"ok": ok, "egal": egal, "sortie": sortie.getvalue, "relancer": relancer})
            exec(compile(tests, "<tests>", "exec"), ns_tests)
    except _SocleDelai:
        erreur = {"type": "Delai", "texte": "Ton programme tourne depuis plus de " + str(delai) + " s : probablement une boucle infinie (un while dont la condition ne devient jamais fausse ?)."}
    except BaseException as e:
        tb = traceback.TracebackException.from_exception(e)
        tb.stack = traceback.StackSummary.from_list([f for f in tb.stack if f.filename in ("<ton code>", "<tests>")])
        texte = "".join(tb.format())
        if isinstance(e, SyntaxError) or isinstance(e, IndentationError):
            texte = "".join(traceback.format_exception_only(type(e), e))
        erreur = {"type": type(e).__name__, "texte": texte, "phase": phase}
    finally:
        sys.settrace(None)
        sys.stdout, sys.stderr = o_out, o_err
    return json.dumps({"sortie": sortie.getvalue(), "resultats": resultats, "erreur": erreur})
`;
