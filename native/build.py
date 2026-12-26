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


def timed_clips(file, lengths):
    """Bake fast variants from authored keyframes without changing shared controllers."""
    import copy
    doc = json.loads(file.read_bytes())
    clips = doc["animations"]
    def scaled(clip, factor):
        fast = copy.deepcopy(clip)
        fast["animation_length"] = round(clip["animation_length"] * factor, 6)
        def retime(track):
            if isinstance(track, dict) and all(k.replace(".", "", 1).isdigit() for k in track):
                return {str(round(float(k) * factor, 6)): v for k, v in track.items()}
            return track
        for bone in fast.get("bones", {}).values():
            for channel in bone:
                bone[channel] = retime(bone[channel])
        for key in ("timeline", "sound_effects", "particle_effects"):
            if key in fast:
                fast[key] = retime(fast[key])
        return fast

    if file.name == "primordial.json":
        # Keep the authored wing tuck and recovery, but roll only once over seven ticks.
        original = clips["fly_spin"]
        spin = scaled(original, .35 / original["animation_length"])
        spin["bones"]["torso"]["rotation"] = {
            str(i * .0875): [0, 0, 90*i] for i in range(5)
        }
        spin["loop"] = False
        clips["Skill3_Wyrmspin"] = spin
        # Replace any in-flight roll immediately, including a collision before its last key.
        clips["WyrmBrake"] = {"loop": False, "animation_length": .05,
                              "bones": {"torso": {"rotation": [0, 0, 0]}}}
    for name, clip in list(clips.items()):
        if not name.startswith(("Skill1_", "Skill2_Ruin", "Skill2_Ripper", "Skill2_Moon",
                                "Skill3_", "Skill6_", "Skill0_", "skill0_", "SP_Skill_", "SpecialSkill_Through")):
            continue
        if "animation_length" not in clip:
            continue
        lengths[name] = round(clip["animation_length"] * 20)
        clips[name + "_flow"] = scaled(clip, .8)
    return json.dumps(doc, separators=(",", ":"))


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
            lengths = {}
            for tree in (classes, resources):
                for file in sorted(tree.rglob("*")):
                    if not file.is_file() or any(suffix.startswith(".bak") for suffix in file.suffixes):
                        continue
                    if file.suffix in {".json", ".mcmeta"}:
                        json.loads(file.read_bytes())
                    path = file.relative_to(tree).as_posix()
                    if path in ("assets/malzeno/animations/maiden.json", "assets/malzeno/animations/primordial.json"):
                        archive.writestr(path, timed_clips(file, lengths))
                    else:
                        archive.write(file, path)
            archive.writestr("malzeno-clip-ticks.json", json.dumps(lengths))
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
    build(root, args.game, args.jdk_bin, args.output or root / "malzeno-1.0.1-native.jar")
