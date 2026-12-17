#!/usr/bin/env node
/** Check the mobile geometry against the locked upstream package. */
import { deepStrictEqual } from 'node:assert'
import { readFile } from 'node:fs/promises'
import { resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const root = fileURLToPath(new URL('../..', import.meta.url))
const assetDirectory = resolve(root, 'mobile/androidApp/src/main/assets')
const licensePath = resolve(assetDirectory, 'licenses/Lucide-LICENSE.txt')
const icons = [
  'house',
  'utensils',
  'mic',
  'list-todo',
  'message-circle',
  'arrow-left',
  'monitor-smartphone',
  'bell',
  'chevron-right',
  'timer',
  'audio-lines',
  'users',
  'dumbbell',
  'user',
  'route',
  'settings',
  'blocks',
  'monitor',
  'sun',
  'moon',
  'log-out',
  'scale',
  'chevron-left',
  'check',
  'search',
  'refresh-cw',
  'ellipsis',
  'rotate-ccw-clock',
  'user-round',
  'plug',
  'goal',
  'share-2',
  'bell-ring',
  'map-pin',
  'layout-grid',
  'shield-check',
  'external-link',
  'calendar-days',
  'plus',
  'lock',
  'chevron-up',
  'reply',
  'paperclip',
  'send-horizontal',
  'x',
  'circle-alert',
  'chevron-down',
  'clock-3',
  'copy',
  'volume-2',
  'library',
  'info',
  'sliders-horizontal',
  'arrow-up',
  'columns-3',
  'list',
  'archive',
  'calendar-clock',
  'image-plus',
]

function number(attributes, key, fallback) {
  const value = attributes[key] ?? fallback
  if (value === undefined || value === '' || !Number.isFinite(Number(value))) {
    throw new Error(`Expected a finite number for ${key}, got ${value}`)
  }
  return Number(value)
}

function format(value) {
  return String(Number(value.toFixed(12)))
}

function ellipse(cx, cy, rx, ry) {
  if (rx < 0 || ry < 0) throw new Error('Ellipse radii must be nonnegative')
  const left = format(cx - rx)
  const right = format(cx + rx)
  const y = format(cy)
  const radii = `${format(rx)} ${format(ry)}`
  return `M${right} ${y} A${radii} 0 1 0 ${left} ${y} A${radii} 0 1 0 ${right} ${y} Z`
}

function rectangle(attributes) {
  const x = number(attributes, 'x', 0)
  const y = number(attributes, 'y', 0)
  const width = number(attributes, 'width')
  const height = number(attributes, 'height')
  if (width < 0 || height < 0) throw new Error('Rectangle dimensions must be nonnegative')
  const rx = Math.min(number(attributes, 'rx', attributes.ry ?? 0), width / 2)
  const ry = Math.min(number(attributes, 'ry', attributes.rx ?? 0), height / 2)
  if (rx < 0 || ry < 0) throw new Error('Rectangle radii must be nonnegative')
  const right = x + width
  const bottom = y + height
  if (rx === 0 || ry === 0) {
    return `M${format(x)} ${format(y)} H${format(right)} V${format(bottom)} H${format(x)} Z`
  }
  const arc = `A${format(rx)} ${format(ry)} 0 0 1`
  return [
    `M${format(x + rx)} ${format(y)}`,
    `H${format(right - rx)} ${arc} ${format(right)} ${format(y + ry)}`,
    `V${format(bottom - ry)} ${arc} ${format(right - rx)} ${format(bottom)}`,
    `H${format(x + rx)} ${arc} ${format(x)} ${format(bottom - ry)}`,
    `V${format(y + ry)} ${arc} ${format(x + rx)} ${format(y)} Z`,
  ].join(' ')
}

function pointsPath(points, closed) {
  if (typeof points !== 'string' || !points.trim()) throw new Error('Expected SVG points')
  const values = points
    .trim()
    .split(/[\s,]+/)
    .map(Number)
  if (values.length < 4 || values.length % 2 !== 0 || !values.every(Number.isFinite)) {
    throw new Error(`Invalid SVG points: ${points}`)
  }
  const pairs = []
  for (let index = 0; index < values.length; index += 2) {
    pairs.push(`${format(values[index])} ${format(values[index + 1])}`)
  }
  return `M${pairs.join(' L')}${closed ? ' Z' : ''}`
}

function pathData([tag, attributes]) {
  const allowed = {
    path: ['d'],
    line: ['x1', 'y1', 'x2', 'y2'],
    circle: ['cx', 'cy', 'r'],
    ellipse: ['cx', 'cy', 'rx', 'ry'],
    rect: ['x', 'y', 'width', 'height', 'rx', 'ry'],
    polyline: ['points'],
    polygon: ['points'],
  }[tag]
  if (!allowed) throw new Error(`Unsupported Lucide node: ${tag}`)
  for (const key of Object.keys(attributes)) {
    if (key !== 'key' && !allowed.includes(key)) {
      throw new Error(`Unsupported Lucide ${tag} attribute: ${key}`)
    }
  }
  switch (tag) {
    case 'path':
      if (typeof attributes.d !== 'string' || !attributes.d.trim()) {
        throw new Error('Expected nonempty SVG path data')
      }
      return attributes.d
    case 'line':
      return [
        `M${format(number(attributes, 'x1', 0))} ${format(number(attributes, 'y1', 0))}`,
        `L${format(number(attributes, 'x2', 0))} ${format(number(attributes, 'y2', 0))}`,
      ].join(' ')
    case 'circle': {
      const radius = number(attributes, 'r')
      return ellipse(number(attributes, 'cx', 0), number(attributes, 'cy', 0), radius, radius)
    }
    case 'ellipse':
      return ellipse(
        number(attributes, 'cx', 0),
        number(attributes, 'cy', 0),
        number(attributes, 'rx'),
        number(attributes, 'ry'),
      )
    case 'rect':
      return rectangle(attributes)
    case 'polyline':
    case 'polygon':
      return pointsPath(attributes.points, tag === 'polygon')
  }
}

async function main() {
  const lucide = resolve(root, 'web/node_modules/@lucide/vue')
  const lock = JSON.parse(await readFile(resolve(root, 'web/package-lock.json'), 'utf8'))
  const expectedVersion = lock.packages['node_modules/@lucide/vue']?.version
  const metadata = JSON.parse(await readFile(resolve(lucide, 'package.json'), 'utf8'))
  if (
    !expectedVersion ||
    metadata.name !== '@lucide/vue' ||
    metadata.version !== expectedVersion ||
    metadata.license !== 'ISC'
  ) {
    throw new Error(`Expected @lucide/vue ${expectedVersion} (ISC), got ${metadata.version}`)
  }
  const paths = {}
  for (const name of icons) {
    const moduleUrl = pathToFileURL(resolve(lucide, `dist/esm/icons/${name}.mjs`))
    const { __iconData } = await import(moduleUrl.href)
    if (__iconData?.name !== name) throw new Error(`Unexpected Lucide icon data for ${name}`)
    if (__iconData.size !== 24) throw new Error(`Expected 24px Lucide geometry for ${name}`)
    paths[name] = __iconData.node.map(pathData)
  }
  const catalog = JSON.parse(await readFile(resolve(root, 'mobile/assets/lucide.json'), 'utf8'))
  deepStrictEqual(catalog, { source: metadata.name, version: expectedVersion, size: 24, paths })
  deepStrictEqual(await readFile(licensePath), await readFile(resolve(lucide, 'LICENSE')))
}

await main()
