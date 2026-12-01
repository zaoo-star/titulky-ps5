"""Připraví ověřené vydání vedle běžící aplikace. Spouští ho přibalený Python."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import sys
import tempfile
import urllib.request
import zipfile

REPO = "zaoo-star/titulky-ps5"
API = f"https://api.github.com/repos/{REPO}/releases/tags/pc"
ZIP = f"https://github.com/{REPO}/releases/download/pc/TitulkyPS5-PC.zip"
BUILD = re.compile(r"([1-9][0-9]{0,15})-([0-9a-f]{40})")
REQUIRED = ("TitulkyPS5.exe", "app/recaption-pc.jar", "app/cteni.py", "app/python/python.exe",
            "runtime/bin/server/jvm.dll", "app/TitulkyPS5.cfg")


def read_build(directory):
    if not all((directory / f).is_file() for f in REQUIRED):
        raise ValueError("neúplný balíček")
    with zipfile.ZipFile(directory / "app/recaption-pc.jar") as jar:
        build = jar.read("pc-build.txt").decode("ascii").strip()
    if not BUILD.fullmatch(build):
        raise ValueError("neplatné označení sestavení")
    return build


def extract(archive, target):
    with zipfile.ZipFile(archive) as z:
        for member in z.infolist():
            name = member.filename.replace("\\", "/")
            parts = name.rstrip("/").split("/")
            if parts[0] != "TitulkyPS5" or any(
                p in ("", ".", "..") or ":" in p or p.endswith((" ", ".")) or Path(p).is_reserved()
                for p in parts
            ):
                raise ValueError("neplatná cesta v balíčku")
            path = target.joinpath(*parts[1:])
            if name.endswith("/"):
                path.mkdir(parents=True, exist_ok=True)
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                with z.open(member) as src, path.open("xb") as dst:
                    shutil.copyfileobj(src, dst)


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "TitulkyPS5-PC"}), timeout=45)


def update(cache, local, fetch=get):
    pointer = cache / "aktivni.txt"
    active = pointer.read_text().strip() if pointer.is_file() else ""
    if not BUILD.fullmatch(active) or not all((cache / active / f).is_file() for f in REQUIRED):
        active = ""
    if active and int(active.split("-")[0]) > int(local.split("-")[0]):
        return "READY"
    with fetch(API) as reply:
        release = json.load(reply)
    commit = release["target_commitish"]
    if commit == local.split("-")[1] or not re.fullmatch("[0-9a-f]{40}", commit):
        return ""
    asset = next(a for a in release["assets"] if a["name"] == "TitulkyPS5-PC.zip")
    digest = asset.get("digest") or ""
    if asset["browser_download_url"] != ZIP or not re.fullmatch("sha256:[0-9a-f]{64}", digest):
        raise ValueError("chybí ověřitelný balíček")
    with tempfile.TemporaryDirectory(dir=cache, prefix="priprava-") as tmp:
        tmp = Path(tmp)
        archive = tmp / "balicek.zip"
        h = hashlib.sha256()
        with fetch(ZIP) as src, archive.open("wb") as dst:
            while chunk := src.read(1024 * 1024):
                dst.write(chunk)
                h.update(chunk)
        if archive.stat().st_size != asset["size"] or digest != "sha256:" + h.hexdigest():
            raise ValueError("stažený balíček nesouhlasí s vydáním")
        target = tmp / "hotovo"
        extract(archive, target)
        build = read_build(target)
        number, sha = build.split("-")
        if sha != commit:
            raise ValueError("vydání se během stahování změnilo")
        if int(number) <= int(local.split("-")[0]):
            return ""
        final = cache / build
        if not final.exists():
            target.rename(final)
        elif read_build(final) != build:
            raise ValueError("neplatná uložená verze")
        new_pointer = tmp / "aktivni.txt"
        new_pointer.write_text(build, encoding="ascii")
        os.replace(new_pointer, pointer)
    # Ponechat běžící a novou verzi. Zamčený soubor uklidí některá další aktualizace.
    for old in cache.iterdir():
        if BUILD.fullmatch(old.name) and old.name not in (build, local, active) and old.is_dir():
            shutil.rmtree(old, ignore_errors=True)
    return "READY"


def main():
    import msvcrt
    cache, local = Path(sys.argv[1]), sys.argv[2]
    if not BUILD.fullmatch(local):
        return
    cache.mkdir(parents=True, exist_ok=True)
    with (cache / "stahovani.lock").open("a+b") as lock:
        lock.seek(0)
        try:
            msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
        except OSError:
            return
        print(update(cache, local))


if __name__ == "__main__":
    main()
