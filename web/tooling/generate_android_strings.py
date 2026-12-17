"""Verify the Vue locale tree and plural rules against the independent mobile catalog."""
from __future__ import annotations

import ast
from dataclasses import dataclass
import json
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'mobile/assets'))
import generate_strings as mobile
from generate_strings import (
    StringsError, TRADING_SOURCE, android_text, flatten, merge_scoped, parse_message,
    parse_trading_message, record_origins, synchronize, trading_outputs,
)

SOURCE = 'web/src/i18n.ts'
# These dictionaries are shared with Compose after the Android web bridge UI was removed.
# Keep their messages independent of whether a Vue component still imports them.
NATIVE_LOCALE_SOURCES = (
    'mobile/assets/locales/app-update-ru.json',
    'mobile/assets/locales/ring-device-ru.json',
    'mobile/assets/locales/ring-events-ru.json',
    'mobile/assets/locales/ring-host-gestures-ru.json',
    'mobile/assets/locales/ring-live-workout-ru.json',
    'mobile/assets/locales/ring-measurement-ru.json',
    'mobile/assets/locales/ring-ota-ru.json',
    'mobile/assets/locales/wearables-ru.json',
)
LEXEME = re.compile(r'''\s+|//[^\n]*|/\*.*?\*/|'(?:\\.|[^'\\])*'|"(?:\\.|[^"\\])*"|\.\.\.|[A-Za-z_$][\w$]*|\d+(?:\.\d+)?|.''', re.DOTALL)
IDENTIFIER = re.compile(r'[A-Za-z_$][\w$]*')
VUE_SCRIPT = re.compile(r'<script\b[^>]*>(.*?)</script\s*>', re.DOTALL | re.IGNORECASE)


@dataclass(frozen=True)
class Reference:
    name: str


def tokens(source: str) -> list[str]:
    return [token for token in LEXEME.findall(source)
            if not token.isspace() and not token.startswith(('//', '/*'))]


class StaticObject:
    """A small static object-expression reader, not a JavaScript evaluator."""

    def __init__(self, source: list[str], imports: dict):
        self.source, self.imports, self.index = source, imports, 0

    def take(self, expected: str | None = None) -> str:
        if self.index >= len(self.source):
            raise StringsError('Incomplete static i18n object')
        value = self.source[self.index]
        self.index += 1
        if expected is not None and value != expected:
            raise StringsError(f'Expected {expected!r}, got {value!r} in i18n object')
        return value

    def value(self):
        token = self.take()
        if token == '{':
            result = {}
            while self.source[self.index] != '}':
                name = self.take()
                if name == '...':
                    reference = self.value()
                    if not isinstance(reference, dict):
                        raise StringsError('i18n spread must be an imported JSON object or static object')
                    result.update(reference)
                else:
                    if name.startswith(('"', "'")):
                        name = ast.literal_eval(name)
                    elif not IDENTIFIER.fullmatch(name):
                        raise StringsError(f'Unsupported static i18n property {name!r}')
                    self.take(':')
                    result[name] = self.value()
                if self.source[self.index] == ',':
                    self.take(',')
                elif self.source[self.index] != '}':
                    raise StringsError('Dynamic expressions are not supported in the i18n messages tree')
            self.take('}')
            return result
        if token.startswith(('"', "'")):
            return ast.literal_eval(token)
        if token in ('true', 'false'):
            return token == 'true'
        if token.isdigit():
            return int(token)
        if IDENTIFIER.fullmatch(token):
            return self.imports.get(token, Reference(token))
        raise StringsError(f'Unsupported static i18n expression {token!r}')


RUSSIAN_RULE = '''
export function russianPlural(choice: number, choicesLength: number): number {
  if (choicesLength < 3) return Math.min(choice === 1 ? 0 : 1, choicesLength - 1)
  if (choicesLength === 4) return choice === 0 ? 0 : forms[russian.select(choice)] + 1
  return forms[russian.select(choice)]
}
'''


def effective_tree(root: Path) -> dict:
    source = tokens((root / SOURCE).read_text())
    imports = {}
    for index, token in enumerate(source):
        if token == 'import' and index + 3 < len(source) and source[index + 2] == 'from':
            target = ast.literal_eval(source[index + 3])
            if target.startswith('@/locales/') and target.endswith('.json'):
                path = (root / mobile.SOURCE / target.removeprefix('@/locales/')).resolve()
                if not path.is_relative_to((root / 'mobile/assets/locales').resolve()):
                    raise StringsError('Locale import escaped mobile/assets/locales')
                imports[source[index + 1]] = json.loads(path.read_text())
    # The common selector below mirrors this source rule. Refuse a changed rule
    # until both implementations are deliberately updated, including zero handling.
    rule = tokens(RUSSIAN_RULE)
    if not any(source[index:index + len(rule)] == rule for index in range(len(source))):
        raise StringsError('russianPlural changed: update the native selector and its contract tests')
    expected_forms = {'one': 0, 'few': 1, 'many': 2, 'other': 2, 'zero': 2, 'two': 2}
    forms_index = next((i + 2 for i in range(len(source) - 2)
                        if source[i:i + 2] == ['forms', '=']), None)
    if forms_index is None or StaticObject(source[forms_index:], imports).value() != expected_forms:
        raise StringsError('Russian plural category mapping changed')
    plural_bindings = [i for i in range(len(source) - 6)
                       if source[i:i + 7] == ['const', 'russian', '=', 'new', 'Intl', '.', 'PluralRules']]
    if (len(plural_bindings) != 1
            or source[plural_bindings[0] + 7:plural_bindings[0] + 10] != ['(', "'ru'", ')']):
        raise StringsError("Expected const russian = new Intl.PluralRules('ru') with default options")
    calls = [i for i in range(len(source) - 2) if source[i:i + 3] == ['createI18n', '(', '{']]
    if len(calls) != 1:
        raise StringsError('Expected one static createI18n({...}) call')
    config = StaticObject(source[calls[0] + 2:], imports).value()
    if config.get('locale') != 'ru' or config.get('fallbackLocale') != 'ru':
        raise StringsError('Native resources currently implement the effective Russian locale')
    messages = config.get('messages', {}).get('ru')
    if not isinstance(messages, dict) or not messages:
        raise StringsError('Expected nonempty messages.ru')
    # A scoped useI18n tree extends names already present in the global tree. The
    # global JavaScript spreads above have already settled their shallow overrides;
    # scoped imports must never silently replace a different global/scoped message.
    flatten(messages)
    origins = {}
    record_origins(messages, (), SOURCE, origins)
    locales = scoped_locale_imports(root)
    for source in NATIVE_LOCALE_SOURCES:
        locales.setdefault((root / source).resolve(), [])
    for path, components in sorted(locales.items()):
        scoped = json.loads(path.read_text())
        if not isinstance(scoped, dict):
            raise StringsError(f'Expected a locale object in {path.relative_to(root)}')
        flatten(scoped)
        usage = ('imported by ' + ', '.join(component.relative_to(root).as_posix() for component in components)
                 if components else 'shared native locale')
        source_name = f'{path.relative_to(root).as_posix()} ({usage})'
        merge_scoped(messages, scoped, (), source_name, origins)
    return messages


def scoped_locale_imports(root: Path) -> dict[Path, list[Path]]:
    """Only default JSON imports inside Vue script blocks contribute scoped messages."""
    root = root.resolve()
    web = root / 'web/src'
    locales = (root / mobile.SOURCE).resolve()
    imports: dict[Path, set[Path]] = {}
    for component in sorted(web.rglob('*.vue')):
        # Vue comments and template text are not JavaScript import declarations.
        component_source = re.sub(r'<!--.*?-->', '', component.read_text(), flags=re.DOTALL)
        for script in VUE_SCRIPT.findall(component_source):
            for binding, target in script_imports(script):
                if target.startswith('@/locales/'):
                    path = (locales / target.removeprefix('@/locales/')).resolve()
                elif target.startswith('.'):
                    path = (component.parent / target).resolve()
                else:
                    continue
                if not path.is_relative_to(locales):
                    if target.startswith('@/locales/'):
                        raise StringsError(f'Locale import escaped mobile/assets/locales in {component.relative_to(root)}: {target}')
                    continue
                location = f'{component.relative_to(root).as_posix()}: {target}'
                if path.suffix != '.json' or len(binding) != 1 or not IDENTIFIER.fullmatch(binding[0]):
                    raise StringsError(f'Expected a static default JSON locale import in {location}')
                imports.setdefault(path, set()).add(component)
    return {path: sorted(components) for path, components in sorted(imports.items())}


def script_imports(script: str):
    """Read import bindings without treating comments or quoted source text as code."""
    source = tokens(script)
    for index, token in enumerate(source):
        if token != 'import' or index + 1 >= len(source):
            continue
        following = source[index + 1]
        if following.startswith(('"', "'")):
            yield [], ast.literal_eval(following)
            continue
        if following == '(':
            if index + 2 < len(source) and source[index + 2].startswith(('"', "'")):
                yield [], ast.literal_eval(source[index + 2])
            continue
        end = index + 1
        while end < len(source) and (IDENTIFIER.fullmatch(source[end]) or source[end] in ('{', '}', '*', ',')):
            if source[end] == 'from':
                if end + 1 < len(source) and source[end + 1].startswith(('"', "'")):
                    yield source[index + 1:end], ast.literal_eval(source[end + 1])
                break
            end += 1


def expected_outputs(root: Path) -> dict[Path, str]:
    return mobile.expected_outputs(root, effective_tree(root))
