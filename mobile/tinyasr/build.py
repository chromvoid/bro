"""Build the pinned arm64 recognizer and package VAD weights and separate offline test data."""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent
MODEL = json.loads((ROOT / 'model.json').read_text())
REV = MODEL['revision']
MODELS = {
    'en-ru-uk.tzf.gz': MODEL['sha256'],
    'silero_vad.onnx.gz': '4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13',
}
TARGET = 'aarch64-linux-android'


def build(ndk, work, assets, libraries, fixtures):
    # A normal clone would also fetch every other language and all prior model revisions.
    source = work / 'upstream'
    source.mkdir(parents=True, exist_ok=True)
    marker = work / 'revision'
    if not marker.is_file() or marker.read_text() != REV:
        def git(*args):
            subprocess.run(['git', *args], cwd=source, check=True)
        git('init', '-q')
        if not (source / '.git/config').read_text().count('[remote "origin"]'):
            git('remote', 'add', 'origin', 'https://github.com/dkaraush/tinyasr.git')
        git('config', 'remote.origin.promisor', 'true')
        git('config', 'remote.origin.partialclonefilter', 'blob:none')
        git('fetch', '--depth=1', '--filter=blob:none', 'origin', REV)
        git('checkout', REV, '--', 'src', 'Cargo.toml', 'LICENSE', *('models/' + n for n in MODELS))
        marker.write_text(REV)
    assets.mkdir(parents=True, exist_ok=True)
    fixtures.mkdir(parents=True, exist_ok=True)
    for name, digest in MODELS.items():
        model = source / 'models' / name
        if hashlib.sha256(model.read_bytes()).hexdigest() != digest:
            raise ValueError(f'TinyASR model checksum mismatch: {name}')
        destination = fixtures if name == 'en-ru-uk.tzf.gz' else assets
        shutil.copyfile(model, destination / (name + '.bin'))
    shutil.copyfile(ROOT.parent.parent / 'server/models/SILERO-LICENSE', assets / 'SILERO-LICENSE')
    shutil.copyfile(source / 'LICENSE', assets / 'TinyASR-GPL-3.txt')
    for name in ('Cargo.lock', 'Cargo.toml', 'src/lib.rs'):
        (work / name).parent.mkdir(exist_ok=True)
        shutil.copyfile(ROOT / name, work / name)
    host = {'darwin': 'darwin-x86_64', 'linux': 'linux-x86_64'}[sys.platform]
    linker = ndk / 'toolchains/llvm/prebuilt' / host / 'bin/aarch64-linux-android26-clang'
    env = dict(os.environ, CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=str(linker),
               CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS='-C link-arg=-Wl,-z,max-page-size=16384 -C link-arg=-Wl,-z,common-page-size=16384')
    subprocess.run(['cargo', '+1.97.1', 'build', '--locked', '--release', '--target', TARGET],
                   cwd=work, env=env, check=True)
    output = libraries / 'arm64-v8a'
    output.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(Path(env.get('CARGO_TARGET_DIR', work / 'target')) / TARGET / 'release/libbro_asr.so',
                    output / 'libbro_asr.so')


if __name__ == '__main__':
    build(*map(Path, sys.argv[1:]))
