import { mkdir, writeFile } from 'node:fs/promises'
import { join } from 'node:path'
import { collectBodyAssets } from './bodyAssets.mts'

const output = process.argv[2]
if (!output || process.argv.length !== 3) throw new Error('Expected one output directory')
await mkdir(join(output, 'assets'), { recursive: true })
const manifest = await collectBodyAssets(async (_path, file, source) => {
  await writeFile(join(output, file.path.slice(1)), source)
})
await writeFile(join(output, 'body-assets.json'), JSON.stringify(manifest) + '\n')
