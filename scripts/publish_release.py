"""Publish the four Game Vault download files. Invoked by :app:publishRelease."""

import argparse
import ftplib
import getpass
import hashlib
import io
import os
from pathlib import Path
import re
import secrets
import ssl
import subprocess
import sys
import tempfile
from urllib.request import urlopen
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[1]
SITE = "https://sbebe.ch/boardgames/"
HOST = "quarz.metanet.ch"  # The provider's certificate covers this hostname.
DIRECTORY = "/sbebe.ch/boardgames"
SERVICE = "ch.sbebe.boardgames.publish"
SIGNER = "2c124757d755d8c4415954f88cbe3d659c7b126c2929b3f1699089ed1bf97a6c"
APK = "gamevault.apk"
PAGE = "index.html"
FILES = (".htaccess", "top-left-logo.png", APK, PAGE)  # Advertise the build last.
LOCK = ".gamevault-publishing"


def page_version(page):
    match = re.search(r"<span>v(\d+(?:\.\d+)+) · Build (\d+)</span>", page.decode())
    if not match:
        raise ValueError("Missing Game Vault version and build badge")
    return match[1], int(match[2])


def release_files(tools, version, code):
    apk = ROOT / "app/build/outputs/apk/release/app-release.apk"
    manifest = subprocess.check_output([tools / "aapt", "dump", "badging", apk], text=True)
    expected = f"package: name='ch.sbebe.boardgames' versionCode='{code}' versionName='{version}'"
    if not manifest.startswith(expected):
        raise ValueError("APK does not match the configured Game Vault release")
    certs = subprocess.check_output(
        [tools / "apksigner", "verify", "--print-certs", apk], text=True
    )
    if re.findall(r"Signer #\d+ certificate SHA-256 digest: (\w+)", certs) != [SIGNER]:
        raise ValueError("APK was not signed with the Game Vault release key")

    files = {
        name: (apk if name == APK else ROOT / "assets" / name).read_bytes()
        for name in FILES
    }
    page = files[PAGE].decode()
    if (page_version(files[PAGE]) != (version, code)
            or f"<title>Game Vault {version} for Android</title>" not in page
            or f'href="{APK}" download="Game-Vault-{version}.apk"' not in page
            or page.partition("<h4>")[2].partition("</h4>")[0] != f"v{version}"):
        raise ValueError("Update the title, download, build badge and changelog in assets/index.html")
    return files


def package(files, version, destination):
    stem = f"Game-Vault-{version}"
    archive = destination / f"{stem}-server.zip"
    with ZipFile(archive, "w") as bundle:
        for name, data in files.items():
            bundle.writestr(name, data)
    (destination / f"{stem}.apk").write_bytes(files[APK])
    print(f"Packaged {archive.name}", flush=True)


def retrieve(ftp, path):
    data = io.BytesIO()
    ftp.retrbinary("RETR " + path, data.write, blocksize=256 * 1024)
    return data.getvalue()


def upload(ftp, path, data):
    ftp.storbinary("STOR " + path, io.BytesIO(data), blocksize=256 * 1024)
    if retrieve(ftp, path) != data:
        raise ValueError(f"Upload verification failed for {path}")


def verify_public(files):
    for name in (PAGE, APK, "top-left-logo.png"):
        url = SITE if name == PAGE else SITE + name
        with urlopen(url, timeout=60) as response:
            if response.status != 200 or response.url != url:
                raise ValueError(f"Unexpected response at {url}")
            if name != "top-left-logo.png" and "no-cache" not in response.headers.get("Cache-Control", ""):
                raise ValueError(f"Missing cache rule at {url}")
            if response.read() != files[name]:
                raise ValueError(f"Public file differs from release at {url}")
    print(f"Verified {SITE} and APK SHA-256 {hashlib.sha256(files[APK]).hexdigest()}")


def activate(ftp, stage, files, previous):
    changed = []
    try:
        for name in FILES:
            if files[name] != previous[name]:
                ftp.rename(stage + "/" + name, name)
                changed.append(name)
        print(f"Checking the public download at {SITE}", flush=True)
        verify_public(files)
    except BaseException:
        # Never write a partial APK to the public filename, even during recovery.
        if changed:
            print("Publication failed. Restoring the previous files.", file=sys.stderr)
        for name in reversed(changed):
            path = stage + "/" + name
            upload(ftp, path, previous[name])
            ftp.rename(path, name)
        raise


def deploy(ftp, files, stage_only):
    ftp.cwd(DIRECTORY)
    if ftp.pwd() != DIRECTORY:
        raise ValueError("Unexpected remote directory")
    # MKD fails if another publisher owns the lock. Never clean up its files.
    ftp.mkd(LOCK)
    stage = LOCK + "/" + secrets.token_hex(12)
    try:
        previous = {PAGE: retrieve(ftp, PAGE)}
        version, code = page_version(files[PAGE])
        current, live_code = page_version(previous[PAGE])
        same_release = (version, code) == (current, live_code)
        if same_release and not stage_only:
            print(f"Build {code} is already live. A new release requires a version bump.")
            verify_public(files)
            return
        newer_version = tuple(map(int, version.split("."))) > tuple(map(int, current.split(".")))
        if not same_release and (code <= live_code or not newer_version):
            raise ValueError(f"Live version is {current} build {live_code}. Bump both version fields.")

        ftp.mkd(stage)
        try:
            for name in FILES:
                print(f"Uploading and verifying {name} in staging", flush=True)
                upload(ftp, stage + "/" + name, files[name])
            if stage_only:
                # Exercise replacement by rename without touching the public names.
                ftp.rename(stage + "/" + PAGE, stage + "/top-left-logo.png")
                if retrieve(ftp, stage + "/top-left-logo.png") != files[PAGE]:
                    raise ValueError("Staged replacement check failed")
                print("Staging verified. Public files unchanged.")
                return
            print(f"Saving the previous release before switching to {version}", flush=True)
            for name in FILES:
                if name != PAGE:
                    previous[name] = retrieve(ftp, name)
            activate(ftp, stage, files, previous)
        finally:
            for name in FILES:
                try:
                    ftp.delete(stage + "/" + name)
                except ftplib.error_perm as exc:
                    if not str(exc).startswith("550"):
                        raise
            ftp.rmd(stage)
    finally:
        ftp.rmd(LOCK)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tools", type=Path)
    parser.add_argument("version")
    parser.add_argument("code", type=int)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--publish", action="store_true")
    mode.add_argument("--stage-only", action="store_true")
    args = parser.parse_args()
    files = release_files(args.tools, args.version, args.code)
    user = os.environ.get("GAMEVAULT_FTP_USER", getpass.getuser())
    # A rehearsal or rejected release must not replace the archived signed APK.
    with tempfile.TemporaryDirectory(dir=ROOT / "app/build") as tmp:
        output = Path(tmp)
        package(files, args.version, output)
        with ftplib.FTP_TLS(context=ssl.create_default_context(), timeout=90) as ftp:
            ftp.connect(HOST)
            ftp.auth()
            password = subprocess.check_output([
                "/usr/bin/security", "find-generic-password", "-a", user, "-s", SERVICE, "-w"
            ]).decode().removesuffix("\n")
            ftp.login(user, password)
            ftp.prot_p()
            deploy(ftp, files, args.stage_only)
        if not args.stage_only:
            for artifact in output.iterdir():
                artifact.replace(ROOT / artifact.name)
            (ROOT / "assets" / APK).write_bytes(files[APK])


if __name__ == "__main__":
    try:
        main()
    except (OSError, ftplib.Error, subprocess.CalledProcessError, ValueError) as exc:
        sys.exit(f"Release failed: {exc}")
