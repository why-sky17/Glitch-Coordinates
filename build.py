"""Build a standalone Minecraft 26.3 Fabric release using a local game installation."""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile

root = Path(__file__).resolve().parent
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("meta", type=Path, help="Modrinth App meta directory")
parser.add_argument("api", type=Path, help="Fabric API jar")
parser.add_argument("menu", type=Path, nargs="?", help="Mod Menu jar, for optional integration")
args = parser.parse_args()
version = "26.3-0.19.5"
meta = args.meta.resolve()
base = meta / "versions" / version / version
game = Path(str(base) + ".jar")
classpath = [game]
for lib in json.loads(Path(str(base) + ".json").read_bytes())["libraries"]:
    group, name, ver, *classifier = lib["name"].split(":")
    jar = meta / "libraries" / group.replace(".", "/") / name / ver / ("-".join([name, ver, *classifier]) + ".jar")
    if jar.is_file() and jar not in classpath:
        classpath.append(jar)

resources = root / "src/main/resources"
manifest = json.loads((resources / "fabric.mod.json").read_bytes())
assert game.exists() and manifest["depends"]["minecraft"] == "26.3"
output = root / "out" / (manifest["id"] + "-" + manifest["version"] + ".jar")
tools = Path(os.environ["JAVA_HOME"]) / "bin"


def run(tool, *params, cwd, capture=False):
    command = [str(tools / tool), *map(str, params)]
    return subprocess.run(command, cwd=cwd, check=True, text=True, errors="replace",
                          stdout=subprocess.PIPE if capture else None).stdout


def archive(target, *folders):
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as z:
        for folder in folders:
            for f in sorted(folder.rglob("*")):
                if f.is_file():
                    z.writestr(zipfile.ZipInfo(f.relative_to(folder).as_posix()), f.read_bytes(),
                               compress_type=zipfile.ZIP_DEFLATED)
        if target.name == "release.jar":
            z.writestr(zipfile.ZipInfo("LICENSE"), (root / "LICENSE").read_bytes())


def paths(items):
    return os.pathsep.join(str(p) for p in items)


with tempfile.TemporaryDirectory() as tmp:
    work = Path(tmp)
    deps = classpath.copy()
    loader = next(path for path in classpath if path.name.startswith("fabric-loader-"))
    with zipfile.ZipFile(loader) as fabric:
        for name in fabric.namelist():
            if name.startswith("META-INF/jars/mixinextras-") and name.endswith(".jar"):
                extras = work / "mixinextras.jar"
                extras.write_bytes(fabric.read(name))
                deps.append(extras)
    with zipfile.ZipFile(args.api) as api:
        for index, name in enumerate(api.namelist()):
            if name.startswith("META-INF/jars/") and name.endswith(".jar"):
                dep = work / f"api-{index}.jar"
                dep.write_bytes(api.read(name))
                deps.append(dep)
    if "modmenu" in manifest["entrypoints"]:
        if not args.menu or not args.menu.is_file():
            parser.error("Provide Mod Menu for compilation")
        deps.append(args.menu.resolve())

    def compile_java(files, dest):
        opts = ["-proc:none", "--release", "25", "-encoding", "UTF-8", "-d", dest,
                "-cp", paths(deps), *sorted(files)]
        argfile = work / "javac.args"
        argfile.write_text("\n".join('"' + str(o).replace(chr(92), "/") + '"' for o in opts), encoding="utf8")
        run("javac", "@javac.args", cwd=work)

    classes = work / "classes"
    compile_java((root / "src/main/java").rglob("*.java"), classes)
    deps.append(classes)
    if (root / "Generate.java").exists():
        run("java", "-cp", paths(deps), root / "Generate.java", game, classes, cwd=work)
    jar = work / "release.jar"
    archive(jar, classes, resources)
    with zipfile.ZipFile(jar) as z:
        assert z.testzip() is None and json.loads(z.read("fabric.mod.json")) == manifest
        for names in manifest["entrypoints"].values():
            for name in names:
                assert name.replace(".", "/") + ".class" in z.namelist()
    checks = root / "check"
    if checks.exists():
        tests = work / "tests"
        compile_java(checks.rglob("*.java"), tests)
        for f in sorted(checks.glob("*.java")):
            params = []
            main = f.stem
            if f.stem == "CheckChoices":
                main = "com.corne.trims.CheckChoices"
                params.append(work / "test.properties")
            if f.stem == "Verify":
                params.append(jar)
            if f.stem == "LogicCheck":
                dump = run("javap", "-v", "-cp", game, "net.minecraft.sounds.SoundEvents", cwd=work, capture=True)
                ids = sorted(set(re.findall(r"= Utf8 +([a-z0-9_]+\.[a-z0-9_.]+)$", dump, re.M)))
                (work / "sounds.txt").write_text("\n".join(ids))
                params.append("sounds.txt")
            run("java", "-cp", paths(deps + [tests]), main, *params, cwd=work)
        if (checks / "mixin").exists():
            probe = work / "probe.jar"
            archive(probe, tests, checks / "mixin/resources")
            mods = paths([jar, args.api.resolve(), probe])
            log = run("java", "-cp", paths(classpath), "-Dfabric.addMods=" + mods, "-Dfabric.noGui=true",
                      "net.fabricmc.loader.impl.launch.knot.KnotClient", "--version", "26.3",
                      "--accessToken", "0", "--gameDir", work, cwd=work, capture=True)
            result = re.search(r"MIXIN CHECK: [1-9]\d* passed, 0 failed", log)
            if not result:
                raise RuntimeError(log[-2000:])
            print(result.group())
    output.parent.mkdir(exist_ok=True)
    output.write_bytes(jar.read_bytes())
    print(output.name)
