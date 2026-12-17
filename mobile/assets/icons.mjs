#!/usr/bin/env node
/** Generate Compose vectors and Android VectorDrawables from shared Lucide paths. */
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

function composeIcons(icons, version) {
  const properties = icons.map(([name, paths]) => {
    const property = name.replace(/-([a-z0-9])/g, (_, c) => c.toUpperCase())
    const data = paths.map((path) => '            ' + JSON.stringify(path) + ',').join('\n')
    return `    val ${property}: ImageVector by lazy {
        icon("${name}",
${data}
        )
    }`
  })
  return `// Generated from @lucide/vue ${version} by ${command}; do not edit.
// Lucide ISC and Feather MIT notices: androidApp/src/main/assets/licenses/Lucide-LICENSE.txt
package assistant.mobile.design

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object Lucide {
    private fun icon(name: String, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        val ink = SolidColor(GeneratedColors.light.getValue("foreground"))
        for (path in paths) builder.addPath(
            pathData = addPathNodes(path), stroke = ink, strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
        return builder.build()
    }

${properties.join('\n\n')}
}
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
  const compose = resolve(root, 'mobile/design/src/commonMain/kotlin/assistant/mobile/design/Lucide.kt')
  outputs.set(compose, composeIcons(icons, catalog.version))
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
    throw new Error(`Stale mobile icons; run ${command}:\n${paths}`)
  }
  console.log(
    `mobile icons ${values.check ? 'check passed' : 'generated'}: ` +
      `${icons.length} icons, ${stale.length} ${values.check ? 'stale' : 'updated'} outputs`,
  )
}

main().catch((error) => {
  console.error(`Icon generation error: ${error.message}`)
  process.exitCode = 1
})
