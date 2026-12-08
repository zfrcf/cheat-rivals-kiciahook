#!/usr/bin/env python3
"""Tape du texte dans la VM de test (Windows en clavier AZERTY) via le moniteur QEMU.
Usage : vm-type.py <dossier_vm> "<texte>" [--enter]   ;   {WIN}, {WIN+R}, {ESC}, {ENTER}, {TAB},
{DOWN}, {UP}, {BKSP} sont des touches spéciales."""
import re, socket, sys, time

LETTER = {'a': 'q', 'q': 'a', 'z': 'w', 'w': 'z', 'm': 'semicolon'}
PLAIN = {'&': '1', 'é': '2', '"': '3', "'": '4', '(': '5', '-': '6', 'è': '7', '_': '8', 'ç': '9',
         'à': '0', ')': 'minus', '=': 'equal', ',': 'm', ';': 'comma', ':': 'dot', '!': 'slash',
         ' ': 'spc', '*': 'backslash', '<': 'less', '$': 'bracket_right', 'ù': 'apostrophe'}
SHIFT = {'?': 'm', '.': 'comma', '/': 'dot', '§': 'slash', '+': 'equal', '%': 'apostrophe',
         '>': 'less', '°': 'minus', 'µ': 'backslash'}
ALTGR = {'\\': '8', '@': '0', '#': '3', '{': '4', '[': '5', '|': '6', '^': '9', ']': 'minus',
         '}': 'equal', '~': '2', '`': '7'}
SPECIAL = {'WIN': 'meta_l', 'WIN+R': 'meta_l-r', 'ESC': 'esc', 'ENTER': 'ret', 'TAB': 'tab',
           'DOWN': 'down', 'UP': 'up', 'BKSP': 'backspace', 'ALT+F4': 'alt-f4'}

def keys(text):
    for tok in re.split(r'(\{[A-Z0-9+]+\})', text):
        if tok.startswith('{') and tok[1:-1] in SPECIAL:
            yield SPECIAL[tok[1:-1]]; continue
        for c in tok:
            if c.isdigit(): yield 'shift-' + c
            elif 'a' <= c <= 'z': yield LETTER.get(c, c)
            elif 'A' <= c <= 'Z': yield 'shift-' + LETTER.get(c.lower(), c.lower())
            elif c in PLAIN: yield PLAIN[c]
            elif c in SHIFT: yield 'shift-' + SHIFT[c]
            elif c in ALTGR: yield 'alt_r-' + ALTGR[c]
            else: raise SystemExit(f'caractère non géré : {c!r}')

def main():
    d, text = sys.argv[1], sys.argv[2]
    if '--enter' in sys.argv[3:]: text += '{ENTER}'
    s = socket.socket(socket.AF_UNIX); s.connect(d + '/mon.sock'); time.sleep(0.2); s.recv(65536)
    for k in keys(text):
        s.sendall(f'sendkey {k}\n'.encode()); time.sleep(0.12)
        try: s.recv(65536)
        except Exception: pass
    s.close()

main()
