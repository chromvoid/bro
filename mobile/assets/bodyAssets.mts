import { createHash } from 'node:crypto'
import { readFile, readdir } from 'node:fs/promises'
import { extname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

export const bodyDirectory = fileURLToPath(new URL('./body/', import.meta.url))
const mediaTypes: Record<string, string> = {
  '.glb': 'model/gltf-binary',
  '.json': 'application/json',
  '.md': 'text/markdown; charset=utf-8',
  '.png': 'image/png',
  '.webp': 'image/webp',
}

export interface BodyAssetFile {
  path: string
  sha256: string
  bytes: number
  content_type: string
}

export interface BodyAssetsManifest {
  version: 1
  files: Record<string, BodyAssetFile>
}

/** Hash uncompressed bytes so clients verify the same content across transfer encodings. */
export function bodyAssetFile(name: string, source: Uint8Array): BodyAssetFile {
  const contentType = mediaTypes[extname(name)]
  if (!contentType || !/^[A-Za-z0-9][A-Za-z0-9._-]*$/.test(name)) {
    throw new Error(`Unsupported body asset: ${name}`)
  }
  const sha256 = createHash('sha256').update(source).digest('hex')
  return {
    path: `/assets/body-${sha256}-${name}`,
    sha256,
    bytes: source.byteLength,
    content_type: contentType,
  }
}

export async function collectBodyAssets(
  emit: (path: string, file: BodyAssetFile, source: Uint8Array, name: string) => Promise<void> | void,
  directory = bodyDirectory,
  notices: Record<string, string> = {},
): Promise<BodyAssetsManifest> {
  const files: Record<string, BodyAssetFile> = {}
  const names = await readdir(directory)
  const sources = {
    ...Object.fromEntries(names.map((name) => [name, join(directory, name)])),
    ...notices,
  }
  for (const name of Object.keys(sources).sort()) {
    const path = sources[name]!
    const source = await readFile(path)
    const file = bodyAssetFile(name, source)
    await emit(path, file, source, name)
    files[name] = file
  }
  return { version: 1, files }
}
