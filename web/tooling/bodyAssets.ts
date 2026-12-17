import { createHash } from 'node:crypto'
import type { Plugin } from 'vite'
import {
  bodyDirectory,
  collectBodyAssets,
  type BodyAssetsManifest,
} from '../../mobile/assets/bodyAssets.mts'

export { bodyAssetFile, type BodyAssetsManifest } from '../../mobile/assets/bodyAssets.mts'

/**
 * Publishes the shared body catalog without putting it in an APK. Imported body files and the
 * native manifest use one content-addressed output; metadata and notices retain their exact bytes.
 */
export function bodyAssets(
  directory = bodyDirectory,
  notices: Record<string, string> = {},
): Plugin {
  const outputs = new Map<string, string>()
  let manifest: BodyAssetsManifest = { version: 1, files: {} }
  return {
    name: 'assistant-body-assets',
    apply: 'build',
    config: () => ({
      build: {
        rolldownOptions: {
          output: {
            assetFileNames(asset: { source: string | Uint8Array }) {
              const digest = createHash('sha256').update(asset.source).digest('hex')
              return outputs.get(digest) ?? 'assets/[name]-[hash][extname]'
            },
          },
        },
      },
    }),
    async buildStart() {
      outputs.clear()
      manifest = await collectBodyAssets(
        (path, file, source, name) => {
          outputs.set(file.sha256, file.path.slice(1))
          this.addWatchFile(path)
          // Named assets deduplicate with Vite imports of the same model or poster.
          this.emitFile({ type: 'asset', name, source })
        },
        directory,
        notices,
      )
    },
    generateBundle() {
      this.emitFile({
        type: 'asset',
        fileName: 'body-assets.json',
        source: `${JSON.stringify(manifest)}\n`,
      })
    },
  }
}
