"""Build the native Dragon Survival version and refresh its development datapack."""

from argparse import ArgumentParser
from hashlib import sha256
import json
import os
from pathlib import Path
import shutil
import subprocess
from tempfile import TemporaryDirectory
from uuid import uuid4
from zipfile import ZIP_DEFLATED, ZipFile


def build(root, game, jdk, output):
    entries = json.loads((root / "tools/native-classpath.lock.json").read_bytes())
    classpath = []
    for entry in entries:
        path = game / entry["path"]
        if not path.is_file() or sha256(path.read_bytes()).hexdigest() != entry["sha256"]:
            raise ValueError(f"Missing or different native build dependency: {path}")
        classpath.append(path.as_posix())

    sources = sorted((root / "src/main/java").rglob("*.java"))
    resources = root / "src/main/resources"
    with TemporaryDirectory(prefix="malzeno-native-") as temporary:
        directory = Path(temporary)
        classes = directory / "classes"
        args = directory / "javac.args"
        java_files = "\n".join(f'"{source.as_posix()}"' for source in sources)
        args.write_text(
            f'-proc:none -encoding UTF-8 --release 21 -classpath "{os.pathsep.join(classpath)}"\n'
            f'-d "{classes.as_posix()}"\n{java_files}', "utf-8")
        subprocess.run([jdk / ("javac.exe" if os.name == "nt" else "javac"), f"@{args}"], check=True)

        jar = directory / output.name
        with ZipFile(jar, "w", ZIP_DEFLATED) as archive:
            for tree in (classes, resources):
                for file in sorted(tree.rglob("*")):
                    if not file.is_file() or any(suffix.startswith(".bak") for suffix in file.suffixes):
                        continue
                    if file.suffix in {".json", ".mcmeta"}:
                        json.loads(file.read_bytes())
                    archive.write(file, file.relative_to(tree).as_posix())
        with ZipFile(jar) as archive:
            if archive.testzip() or len(set(archive.namelist())) != len(archive.namelist()):
                raise ValueError("JAR integrity check failed")
            print(f"{len(sources)} Java files, {len(archive.namelist())} JAR entries")
        output.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(jar, output)

    pack = root / "Malzeno-CB-Datapack"
    for old in pack.rglob("*"):
        if old.is_file() and not (resources / old.relative_to(pack)).is_file():
            backup = root / "verification/retired-pack-files" / uuid4().hex / old.relative_to(pack)
            backup.parent.mkdir(parents=True, exist_ok=True)
            old.rename(backup)
    shutil.copytree(resources / "data", pack / "data", dirs_exist_ok=True)
    shutil.copyfile(resources / "pack.mcmeta", pack / "pack.mcmeta")
    print(f"{sha256(output.read_bytes()).hexdigest()}  {output}")


if __name__ == "__main__":
    parser = ArgumentParser()
    parser.add_argument("--game", type=Path, required=True)
    parser.add_argument("--jdk-bin", type=Path, required=True)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    root = Path(__file__).resolve().parent
    build(root, args.game, args.jdk_bin, args.output or root / "malzeno-1.0.0-native.jar")
