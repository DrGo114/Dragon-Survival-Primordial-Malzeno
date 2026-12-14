"""Check shared recipes and each edition's own data and language files."""

import argparse
import tomllib
import json
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
BUILDS = {"native": "malzeno-1.0.0-native.jar", "beloong-1.4": "malzeno-1.0.0-beloong-1.4.jar"}


def documents(folder):
    return {p.relative_to(folder).as_posix(): json.loads(p.read_bytes())
            for p in folder.rglob("*.json")}


def compare(expected, actual, label):
    changed = [key for key in expected.keys() | actual.keys()
               if key not in expected or key not in actual or expected[key] != actual[key]]
    if changed:
        raise ValueError(f"{label} mismatch: {sorted(changed)}")


def check(jars):
    native = documents(ROOT / "native/src/main/resources/data/malzeno/recipe")
    required = {"bunny_dango", "inactive_qurio", "moon_hook", "sun_hook", "moon_sword", "sun_blade"}
    missing = {name + ".json" for name in required} - native.keys()
    if missing:
        raise ValueError(f"Missing Native recipes: {sorted(missing)}")
    for edition, filename in BUILDS.items():
        root = ROOT / edition
        resources = root / "src/main/resources"
        meta = "META-INF/neoforge.mods.toml"
        version = tomllib.loads((resources / meta).read_text(encoding="utf-8"))["mods"][0]["version"]
        if version != "1.0.0" or not filename.startswith(f"malzeno-{version}-"):
            raise ValueError(f"Version mismatch in {edition}")
        data = documents(resources / "data")
        compare(native, documents(resources / "data/malzeno/recipe"), edition + " recipes")
        compare(data, documents(root / "Malzeno-CB-Datapack/data"), edition + " data pack")
        lang = documents(resources / "assets/malzeno/lang")
        diff = lang["zh_cn.json"].keys() ^ lang["en_us.json"].keys()
        if diff:
            raise ValueError(f"{edition} translation keys: {sorted(diff)}")
        if jars:
            with ZipFile(root / filename) as jar:
                if jar.read(meta) != (resources / meta).read_bytes():
                    raise ValueError(f"Stale metadata in {filename}")
                if jar.testzip() or len(jar.namelist()) != len(set(jar.namelist())):
                    raise ValueError(f"Invalid archive: {filename}")
                packaged = {n[5:]: json.loads(jar.read(n)) for n in jar.namelist()
                            if n.startswith("data/") and n.endswith(".json")}
                compare(data, packaged, filename)
                for name, content in lang.items():
                    if content != json.loads(jar.read("assets/malzeno/lang/" + name)):
                        raise ValueError(f"{filename} outdated translation: {name}")
        print(f"{edition} OK ({len(native)} recipes, {len(data)} data files, jars={jars})")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--jars", action="store_true", help="also verify both built JARs")
    check(parser.parse_args().jars)
