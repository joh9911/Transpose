#!/usr/bin/env python3
"""Run production native signal tests and ORT parity against the bundled model."""
import argparse
import json
from pathlib import Path
import platform
import subprocess
import tempfile

parser = argparse.ArgumentParser()
parser.add_argument('--ort-library', type=Path, required=True)
parser.add_argument('--java-home', type=Path, required=True)
parser.add_argument('--cxx', default='c++')
parser.add_argument('--sysroot', type=Path)
args = parser.parse_args()
tests = Path(__file__).resolve().parent
root = tests.parents[3]
ort = args.ort_library.resolve()
jni = args.java_home.resolve() / 'include'
with tempfile.TemporaryDirectory(prefix='transpose-native-test-') as directory:
    executable = Path(directory) / 'vocal-test'
    command = [args.cxx, '-std=c++17', '-O3', '-ffast-math',
               '-I', str(tests / 'stubs'), '-I', str(jni),
               '-I', str(jni / ('darwin' if platform.system() == 'Darwin' else 'linux'))]
    if args.sysroot:
        command += ['-isysroot', str(args.sysroot)]
    command += [str(tests / 'VocalRemovalNativeTest.cpp'), str(ort),
                '-Wl,-rpath,' + str(ort.parent), '-o', str(executable)]
    subprocess.run(command, check=True)
    subprocess.run([str(executable), str(root / 'media/src/main/assets/vocal_separation_core.bin'), str(Path(directory) / 'profile')], check=True)
    profiles = list(Path(directory).glob('profile*.json'))
    assert profiles, 'ORT did not finalize a profile'
    assert any(event.get('cat') == 'Node' for event in json.loads(profiles[0].read_text())), 'ORT profile has no node events'
    print('PASS: opt-in ORT profile finalized with node events')
