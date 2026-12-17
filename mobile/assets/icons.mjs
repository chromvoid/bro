#!/usr/bin/env node
/** Generate Android VectorDrawables from shared Lucide paths. */
import { mkdir, readFile, readdir, unlink, writeFile } from 'node:fs/promises'
import { dirname, relative, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { parseArgs } from 'node:util'

const root = fileURLToPath(new URL('../..', import.meta.url))
const drawableDirectory = resolve(root, 'mobile/design/src/main/res/drawable')
const command = 'node mobile/assets/icons.mjs'
function xmlAttribute(value) {
  return value.replaceAll('&', '&amp;').replaceAll('"', '&quot;').replaceAll('<', '&lt;')
}

function drawable(name, pathsData, version) {
  if (!/^[a-z0-9-]+$/.test(name) || !Array.isArray(pathsData) || pathsData.length === 0) {
    throw new Error(`Invalid Lucide icon: ${name}`)
  }
  const paths = pathsData.map(
    (node) => `    <path
        android:strokeColor="@color/foreground"
        android:strokeWidth="2"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="${xmlAttribute(node)}" />`,
  )
  return `<?xml version="1.0" encoding="utf-8"?>
<!-- Generated from @lucide/vue ${version}, ${name}, by ${command}; do not edit.
     Lucide ISC and Feather MIT notices: androidApp/src/main/assets/licenses/Lucide-LICENSE.txt -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
${paths.join('\n')}
</vector>
`
}

async function readExisting(path) {
  try {
    return await readFile(path, 'utf8')
  } catch (error) {
    if (error.code === 'ENOENT') return null
    throw error
  }
}

async function main() {
  const { values } = parseArgs({ options: { check: { type: 'boolean' } } })
  const catalog = JSON.parse(await readFile(new URL('./lucide.json', import.meta.url), 'utf8'))
  const icons = Object.entries(catalog.paths)
  if (catalog.size !== 24 || !icons.length) throw new Error('Expected non-empty 24px Lucide catalog')
  const outputs = new Map()
  for (const [name, paths] of icons) {
    const filename = `lucide_${name.replaceAll('-', '_')}.xml`
    outputs.set(resolve(drawableDirectory, filename), drawable(name, paths, catalog.version))
  }
  const stale = []
  for (const [path, expected] of outputs) {
    if ((await readExisting(path)) === expected) continue
    stale.push(path)
    if (!values.check) {
      await mkdir(dirname(path), { recursive: true })
      await writeFile(path, expected)
    }
  }
  const files = await readdir(drawableDirectory)
  for (const filename of files) {
    const path = resolve(drawableDirectory, filename)
    const generatedIcon = filename.startsWith('lucide_') && filename.endsWith('.xml')
    if (!generatedIcon || outputs.has(path)) continue
    stale.push(path)
    if (!values.check) await unlink(path)
  }
  if (values.check && stale.length > 0) {
    const paths = stale.map((path) => relative(root, path)).join('\n')
    throw new Error(`Stale Android icons; run ${command}:\n${paths}`)
  }
  console.log(
    `Android icons ${values.check ? 'check passed' : 'generated'}: ` +
      `${icons.length} icons, ${stale.length} ${values.check ? 'stale' : 'updated'} outputs`,
  )
}

main().catch((error) => {
  console.error(`Icon generation error: ${error.message}`)
  process.exitCode = 1
})
