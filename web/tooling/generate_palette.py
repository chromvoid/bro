#!/usr/bin/env python3
"""Check the browser metadata against the shared mobile palette."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import re
import sys
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / 'mobile/assets'))
import palette as mobile
from palette import (
    GENERATED, SOURCE, SPLASH_MARK, PaletteError, color_hex, ios_splash_geometry,
    mobile_color_violations, mobile_palette, mobile_text_scale, read_themes, resolve,
    rgb, splash_group, static_color, synchronize, text_scale_constants,
)
COMMAND = 'python3 web/tooling/generate_palette.py'


def metadata(html: str, colors: dict[str, str]) -> str:
    beginning = '    <!-- BEGIN GENERATED PALETTE META -->'
    end = '    <!-- END GENERATED PALETTE META -->'
    generated = '\n'.join([
        beginning,
        f'    <!-- {GENERATED} -->',
        *(f'    <meta name="theme-color" media="(prefers-color-scheme: {scheme})" content="{value.lower()}" />'
          for scheme, value in colors.items()),
        end,
    ])
    marked = re.compile(r'^    <!-- BEGIN GENERATED PALETTE META -->.*?^    <!-- END GENERATED PALETTE META -->', re.MULTILINE | re.DOTALL)
    if marked.search(html):
        result, count = marked.subn(lambda _: generated, html)
    else:
        pattern = re.compile(r'^    <meta name="theme-color" media="\(prefers-color-scheme: light\)" content="[^"]*" />\n'
                             r'    <meta name="theme-color" media="\(prefers-color-scheme: dark\)" content="[^"]*" />', re.MULTILINE)
        result, count = pattern.subn(lambda _: generated, html)
    if count != 1:
        raise PaletteError('Expected one light/dark theme-color metadata pair in web/index.html')
    return result


def boot_mark(html: str, moods: dict) -> str:
    """index.html #boot: the same thinking mark, plus the smile and the pieces the dots flow into.

    Each piece is its dot (d) and names its third of the smile (data-to); boot.ts moves the points
    (brandMerge.ts). No SMIL: WebKit's page process died as an <animate> of d ended."""
    body, dots = splash_group(moods)
    beginning, end = '      <!-- BEGIN GENERATED BOOT MARK -->', '      <!-- END GENERATED BOOT MARK -->'
    generated = '\n'.join([
        beginning,
        f'      <!-- {GENERATED} The mark is mobile/assets/bro/moods.json; boot.ts plays it. -->',
        '      <!-- prettier-ignore -->',
        f'      <svg viewBox="0 0 256 256" width="{SPLASH_MARK}" height="{SPLASH_MARK}" focusable="false">',
        f'        <path d="{body}" fill-rule="evenodd" />',
        '        <g class="dots">',
        *(f'          <path d="{dot}" />' for dot in dots),
        '        </g>',
        f'        <path class="smile" d="{moods["ok"]}" />',
        '        <g class="merge">',
        *(f'          <path d="{piece["from"]}" data-to="{piece["to"]}" />' for piece in moods['merge']),
        '        </g>',
        '      </svg>',
        end,
    ])
    marked = re.compile(r'^      <!-- BEGIN GENERATED BOOT MARK -->.*?^      <!-- END GENERATED BOOT MARK -->', re.MULTILINE | re.DOTALL)
    if marked.search(html):
        result, count = marked.subn(lambda _: generated, html)
    else:
        result, count = re.subn(r'^      <img src="/icon-192\.png"[^\n]*/>', lambda _: generated, html, flags=re.MULTILINE)
    if count != 1:
        raise PaletteError('Expected one boot mark inside #boot in web/index.html')
    return result


def manifest_colors(source: str, color: str, splash: str) -> str:
    """theme_color is the app's background; background_color is the launch screen an installed PWA opens on."""
    json.loads(source)
    for key, value in (('background_color', splash), ('theme_color', color)):
        source, count = re.subn(rf'("{key}"\s*:\s*")[^"]*(")', lambda match: match[1] + value.lower() + match[2], source)
        if count != 1:
            raise PaletteError(f'Expected one {key} in web/public/manifest.webmanifest')
    marker = '  "_generated_palette": ' + json.dumps(GENERATED) + ','
    pattern = re.compile(r'^  "_generated_palette":.*,$', re.MULTILINE)
    if pattern.search(source):
        source = pattern.sub(lambda _: marker, source)
    else:
        source = source.replace('{\n', '{\n' + marker + '\n', 1)
    return source


def expected_outputs(root: Path) -> dict[Path, str]:
    outputs = mobile.expected_outputs(root)
    palette = json.loads(outputs[root / 'mobile/assets/palette.generated.json'])
    boundaries = {scheme: palette[scheme] for scheme in ('light', 'dark')}
    # A browser favicon cannot inherit the application's CSS tokens. Export both
    # palette roles around the outlined small-size master rather than storing colors there.
    symbol = ElementTree.parse(root / 'mobile/assets/bro/symbol-small.svg').getroot()
    paths = list(symbol.iter('{http://www.w3.org/2000/svg}path'))
    if len(paths) != 1 or symbol.get('viewBox') != '0 0 256 256':
        raise PaletteError('Expected one outlined path on the 256px Bro small-size canvas')
    favicon = ElementTree.Element('svg', {'xmlns': 'http://www.w3.org/2000/svg',
                                         'viewBox': '0 0 256 256'})
    ElementTree.SubElement(favicon, 'title').text = 'Bro'
    favicon.append(ElementTree.Comment(GENERATED))
    ElementTree.SubElement(favicon, 'rect', {'width': '256', 'height': '256', 'rx': '52',
                                           'fill': palette['icon_background']})
    ElementTree.SubElement(favicon, 'path', {'d': paths[0].get('d', ''), 'fill-rule': 'evenodd',
                                           'fill': palette['icon_foreground'],
                                           'transform': 'translate(6.4 6.4) scale(0.95)'})
    outputs[root / 'web/public/favicon.svg'] = ElementTree.tostring(favicon, encoding='unicode') + '\n'
    moods = json.loads((root / 'mobile/assets/bro/moods.json').read_text())
    html = root / 'web/index.html'
    outputs[html] = boot_mark(metadata(html.read_text(), {scheme: values['background'] for scheme, values in boundaries.items()}),
                              moods)
    manifest = root / 'web/public/manifest.webmanifest'
    outputs[manifest] = manifest_colors(manifest.read_text(), boundaries['light']['background'],
                                        boundaries['light']['splash-background'])
    return outputs


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true', help='Fail on stale generated palette data without writing')
    args = parser.parse_args()
    try:
        stale = synchronize(expected_outputs(ROOT), args.check)
        if args.check and (violations := mobile_color_violations(ROOT)):
            raise PaletteError('\n'.join(violations))
    except (PaletteError, OSError, json.JSONDecodeError) as error:
        print(f'Palette error: {error}', file=sys.stderr)
        return 1
    if args.check and stale:
        print(f'Stale palette outputs; run {COMMAND}:', file=sys.stderr)
        for path in stale:
            print('  ' + str(path.relative_to(ROOT)), file=sys.stderr)
        return 1
    print(f'Palette {"check passed" if args.check else "generated"}: {len(stale)} {"stale" if args.check else "updated"} outputs')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
