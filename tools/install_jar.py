"""JAR inspection and transactional file replacement for install_test_instance.ps1."""

import hashlib
import json
import shutil
import sys
import tempfile
import zipfile
from pathlib import Path

if sys.version_info < (3, 11):
    sys.exit("The installer needs Python 3.11 or later.")
import tomllib


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def declared_mods(archive):
    metadata = "META-INF/mods.toml"
    if metadata not in archive.namelist():
        return []
    return tomllib.loads(archive.read(metadata).decode("utf-8-sig"))["mods"]


def luminancy_jars(directory, mod_id):
    matches = []
    for path in directory.glob("*.jar"):
        try:
            with zipfile.ZipFile(path) as archive:
                mods = declared_mods(archive)
                if not any(mod["modId"] == mod_id for mod in mods):
                    continue
                if len(mods) != 1 or path.is_symlink():
                    raise ValueError("cannot safely replace a linked or multi-mod JAR")
                matches.append(path)
        except Exception as error:
            raise ValueError(f"Cannot verify {path}: {error}") from error
    return matches


def verify_build(path, mod_id, version):
    with zipfile.ZipFile(path) as archive:
        mods = declared_mods(archive)
        if len(mods) != 1 or (mods[0]["modId"], mods[0]["version"]) != (mod_id, version):
            raise ValueError(f"Unexpected mod ID or version in {path}")
        if archive.read("dev/luminancy/Luminancy.class")[:4] != bytes.fromhex("CAFEBABE"):
            raise ValueError(f"Missing entry point in {path}")
        manifest = archive.read("META-INF/MANIFEST.MF").decode().splitlines()
        if f"Implementation-Version: {version}" not in manifest:
            raise ValueError(f"Manifest version mismatch in {path}")
        if json.loads(archive.read("pack.mcmeta"))["pack"]["pack_format"] != 15:
            raise ValueError(f"Unexpected pack format in {path}")
        if archive.testzip() is not None:
            raise ValueError(f"Damaged JAR: {path}")


def install(instance, artifact, mod_id, version):
    mods = instance / "mods"
    if not mods.is_dir() or mods.resolve() != instance.resolve() / "mods":
        raise ValueError(f"Expected an existing local mods directory: {mods}")
    verify_build(artifact, mod_id, version)
    digest = sha256(artifact)
    target = mods / artifact.name
    previous = luminancy_jars(mods, mod_id)
    if target.exists() and target not in previous:
        raise ValueError(f"Destination belongs to another file: {target}")
    if previous == [target] and sha256(target) == digest:
        print(f"Already installed: {target}\nSHA-256: {digest}")
        return

    # Stage on the same volume so publishing and rollback use filesystem renames.
    with tempfile.TemporaryDirectory(prefix=".luminancy-stage-", dir=instance) as staging:
        staged = Path(staging) / artifact.name
        shutil.copyfile(artifact, staged)
        if sha256(staged) != digest:
            raise ValueError("Staged JAR hash differs from the build.")

        moved = []
        published = False
        try:
            if previous:
                backup_root = instance / ".luminancy-backups"
                if backup_root.resolve() != instance.resolve() / backup_root.name:
                    raise ValueError(f"Backup directory is linked: {backup_root}")
                backup_root.mkdir(exist_ok=True)
                backup = Path(tempfile.mkdtemp(prefix=f"{version}-", dir=backup_root))
                print(f"Backup directory: {backup}", flush=True)
                for old in previous:
                    saved = backup / old.name
                    old.rename(saved)
                    moved.append((old, saved))
            staged.rename(target)
            published = True
            if luminancy_jars(mods, mod_id) != [target] or sha256(target) != digest:
                raise ValueError("Installed mod count or SHA-256 differs from the build.")
        except BaseException:
            if published:
                target.rename(staged)
            for original, saved in reversed(moved):
                saved.rename(original)
            raise
    print(f"Installed: {target}\nSHA-256: {digest}")


if __name__ == "__main__":
    try:
        instance, artifact, mod_id, version = sys.argv[1:]
        install(Path(instance), Path(artifact), mod_id, version)
    except Exception as error:
        sys.exit(str(error))
