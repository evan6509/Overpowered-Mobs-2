#!/usr/bin/env python3
"""Check the installable Fabric JARs against the pinned Minecraft targets."""

import argparse
import json
import os
from pathlib import Path
import subprocess
from zipfile import ZipFile


def properties(path):
    return dict(line.strip().split("=", 1) for line in path.read_text().splitlines()
                if "=" in line and not line.lstrip().startswith("#"))


def verify(path, version, minecraft, target):
    with ZipFile(path) as jar:
        if jar.testzip() is not None:
            raise ValueError("JAR failed its ZIP integrity check")
        metadata = json.loads(jar.read("fabric.mod.json"))
        if metadata["id"] != "overpoweredmobs" or metadata["version"] != version:
            raise ValueError("JAR mod identity or version does not match this build")
        expected = {
            "minecraft": minecraft,
            "fabricloader": ">=" + target["loader_version"],
            "fabric-api": ">=" + target["fabric_version"].split("+")[0],
            "java": ">=25",
        }
        if metadata["depends"] != expected:
            raise ValueError(f"{path} dependencies do not match {expected}")
        mixins = json.loads(jar.read("overpoweredmobs.mixins.json"))
        classes = ["com/overpoweredmobs/OverpoweredMobs.class", "com/overpoweredmobs/OverpoweredMobsClient.class",
                   "com/overpoweredmobs/MinecraftCompat.class", "com/overpoweredmobs/command/CommandArguments.class"]
        classes += [mixins["package"].replace(".", "/") + "/" + mixin.replace(".", "/") + ".class"
                    for mixin in mixins.get("mixins", []) + mixins.get("client", [])]
        missing = [entry for entry in classes if entry not in jar.namelist()]
        if missing:
            raise ValueError(f"Missing mod classes: {missing}")
        if any(name.startswith("com/overpoweredmobs/bench/") for name in jar.namelist()):
            raise ValueError(f"{path} contains test classes")
    print(f"Verified {path} (Fabric mod version {version})")


def main():
    defaults = properties(Path("gradle.properties"))
    targets = {path.stem: properties(path) for path in Path("versions").glob("*.properties")}
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", nargs="?", type=Path, default=Path("build/libs"))
    selection = parser.add_mutually_exclusive_group()
    selection.add_argument("--all", action="store_true", help="Require one JAR per supported Minecraft version")
    selection.add_argument("--minecraft", choices=sorted(targets), default=defaults["minecraft_version"])
    args = parser.parse_args()
    version = os.environ.get("OPM_VERSION", defaults["mod_version"])
    count = subprocess.check_output(["git", "rev-list", "--count", "HEAD"], text=True).strip()
    expected = {f"{defaults['archives_base_name']}-{version}+mc{mc}-b{count}.jar": mc
                for mc in (targets if args.all else [args.minecraft])}
    jars = {path.name for path in args.directory.glob("*.jar") if not path.name.endswith("-sources.jar")}
    if not expected or jars != set(expected):
        raise ValueError(f"Expected installable JARs {sorted(expected)}, found {sorted(jars)}")
    for name, mc in sorted(expected.items()):
        verify(args.directory / name, version, mc, targets[mc])


if __name__ == "__main__":
    main()
