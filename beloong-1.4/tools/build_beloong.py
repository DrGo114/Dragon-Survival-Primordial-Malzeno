"""Build the BeLoong candidate from a clean directory and a verified classpath."""

from hashlib import sha256
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile
import argparse
import json
import os
import subprocess


def build(root, jdk, game, output):
    reference = json.loads((root / "tools/beloong-classpath.lock.json").read_bytes())
    deps = []
    for entry in reference:
        path = game / entry["path"]
        if not path.is_file() or sha256(path.read_bytes()).hexdigest() != entry["sha256"]:
            raise ValueError(f"Missing or different dependency: {path}")
        deps.append(path.as_posix())
    sources = sorted((root / "src/main/java").rglob("*.java"))
    resources = root / "src/main/resources"
    with TemporaryDirectory(prefix="malzeno-beloong-") as directory:
        temp = Path(directory)
        classes = temp / "classes"
        args = temp / "javac.args"
        java_files = "\n".join(f'"{path.as_posix()}"' for path in sources)
        classpath = os.pathsep.join(deps)
        args.write_text(f'-proc:none -encoding UTF-8 --release 21 -Xlint:-removal -classpath "{classpath}"\n'
                        f'-d "{classes.as_posix()}"\n{java_files}', "utf-8")
        subprocess.run([jdk / ("javac.exe" if os.name == "nt" else "javac"), f"@{args}"], check=True)
        artifact = temp / output.name
        with ZipFile(artifact, "w", ZIP_DEFLATED) as archive:
            for tree in (classes, resources):
                for file in sorted(tree.rglob("*")):
                    if not file.is_file() or any(suffix.startswith(".bak") for suffix in file.suffixes):
                        continue
                    if file.suffix in (".json", ".mcmeta"):
                        json.loads(file.read_bytes())
                    archive.write(file, file.relative_to(tree).as_posix())
        with ZipFile(artifact) as archive:
            if archive.testzip() or len(set(archive.namelist())) != len(archive.namelist()):
                raise ValueError("JAR integrity check failed")
            print(f"{len(sources)} Java files, {len(archive.namelist())} JAR entries")
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_bytes(artifact.read_bytes())
    print(f"{sha256(output.read_bytes()).hexdigest()}  {output}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--jdk-bin", type=Path, required=True)
    parser.add_argument("--game", type=Path, required=True)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    root = Path(__file__).resolve().parent.parent
    build(root, args.jdk_bin, args.game, args.output or root / "malzeno-1.0.0-beloong-1.4.jar")
