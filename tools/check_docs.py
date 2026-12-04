#!/usr/bin/env python3
"""Docs/code consistency (no device): python3 -B -I tools/check_docs.py
Checks README.md:
 1. Paths and Class.method names in backticks exist in the repository / sources.
 2. No trailing spaces, no truncated file (missing final newline), no unpaired code fences, no \\r or broken encoding.
 3. Every permanent log literal (Log.* with the tag adbwifi in src) is mentioned in README in backticks.
Exit code: 0 consistent, 1 mismatches."""
import os, re, sys

APP = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
SRC_DIR = os.path.join(APP, 'src', 'app', 'adbwifi', 'control')
README = os.path.join(APP, 'README.md')
errors = []

SRC = {f[:-5]: open(os.path.join(SRC_DIR, f), encoding='utf-8').read() for f in os.listdir(SRC_DIR) if f.endswith('.java')}


def shape(path):
    name = os.path.relpath(path, APP)
    text = open(path, 'rb').read().decode('utf-8')
    if not text.endswith('\n'):
        errors.append('%s: no final newline (truncated file?)' % name)
    for i, line in enumerate(text.split('\n'), 1):
        if line != line.rstrip():
            errors.append('%s:%d: trailing whitespace' % (name, i))
    if text.count('```') % 2:
        errors.append('%s: unpaired code fence ```' % name)
    if '\r' in text or '�' in text:
        errors.append('%s: \\r or broken encoding' % name)


def backticks(path):
    name = os.path.relpath(path, APP)
    text = open(path, encoding='utf-8').read()
    for m in re.finditer(r'`([^`\n]+)`', text):
        tok = m.group(1).strip()
        if re.fullmatch(r'[\w./-]+\.(java|py|sh|json|xml|md)', tok) and '/' in tok and not tok.startswith(('..', '/')):
            if not os.path.exists(os.path.join(APP, tok)):
                errors.append('%s: path in backticks not found: %s' % (name, tok))
        mm = re.fullmatch(r'([A-Z][A-Za-z0-9]+)\.([a-zA-Z_][A-Za-z0-9_]*)(?:\(.*\))?', tok)
        if mm and mm.group(2) not in ('java', 'py', 'sh', 'md', 'xml', 'json') and mm.group(1) in SRC and not re.search(r'\b%s\b' % re.escape(mm.group(2)), SRC[mm.group(1)]):
            errors.append('%s: class %s has no "%s": `%s`' % (name, mm.group(1), mm.group(2), tok))


def logs():
    readme = open(README, encoding='utf-8').read()
    lits = set()
    for body in SRC.values():
        lits.update(re.findall(r'Log\.[a-z]\(\s*"adbwifi"\s*,\s*"([^"]+)"', body))
    for lit in sorted(lits):
        if '`%s`' % lit not in readme:
            errors.append('README.md: permanent log "%s" is not mentioned in backticks' % lit)
    if not lits:
        errors.append('no Log.* with the tag adbwifi found (is this check outdated?)')


shape(README)
backticks(README)
logs()
for e in errors:
    print('check_docs: ' + e)
print('check_docs: ' + ('mismatches (%d)' % len(errors) if errors else 'OK'))
sys.exit(1 if errors else 0)
