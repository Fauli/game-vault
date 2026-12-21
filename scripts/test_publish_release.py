"""Exercise the real publish sequence against an in-memory FTP directory."""

import ftplib
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import MagicMock, patch
from zipfile import ZipFile

import publish_release as release


def files(version, code):
    return {
        ".htaccess": b"cache settings",
        "top-left-logo.png": b"logo",
        release.APK: f"apk-{code}".encode(),
        release.PAGE: f"<span>v{version} · Build {code}</span>".encode(),
    }


class FakeFTP:
    def __init__(self, initial):
        self.data = initial.copy()
        self.directories = set()
        self.activated = []

    def cwd(self, path):
        self.path = path

    def pwd(self):
        return self.path

    def mkd(self, path):
        if path in self.directories:
            raise ftplib.error_perm("550 Already exists")
        self.directories.add(path)

    def rmd(self, path):
        if any(k.startswith(path + "/") for k in self.data):
            raise ftplib.error_perm("550 Not empty")
        self.directories.remove(path)

    def storbinary(self, command, stream, blocksize):
        self.data[command.removeprefix("STOR ")] = stream.read()

    def retrbinary(self, command, write, blocksize):
        write(self.data[command.removeprefix("RETR ")])

    def rename(self, src, dest):
        if dest in release.FILES:
            self.activated.append(dest)
        self.data[dest] = self.data.pop(src)

    def delete(self, path):
        if path not in self.data:
            raise ftplib.error_perm("550 Not found")
        del self.data[path]


class PublishTest(unittest.TestCase):
    def setUp(self):
        self.old = files("1.9.1", 11)
        self.new = files("1.10", 12)
        self.ftp = FakeFTP(self.old)
        verify = patch.object(release, "verify_public")
        self.verify = verify.start()
        self.addCleanup(verify.stop)

    def check_clean(self, expected):
        self.assertEqual(self.ftp.data, expected)
        self.assertEqual(self.ftp.directories, set())

    def test_activates_apk_before_page_and_verifies(self):
        release.deploy(self.ftp, self.new, stage_only=False)
        self.check_clean(self.new)
        self.assertEqual(self.ftp.activated, [release.APK, release.PAGE])
        self.verify.assert_called_once_with(self.new)

    def test_staging_only(self):
        release.deploy(self.ftp, self.new, stage_only=True)
        self.check_clean(self.old)
        self.assertEqual(self.ftp.activated, [])

    def test_concurrent_release_is_left_alone(self):
        self.ftp.mkd(release.LOCK)
        with self.assertRaises(ftplib.error_perm):
            release.deploy(self.ftp, self.new, stage_only=False)
        self.assertEqual(self.ftp.directories, {release.LOCK})
        self.assertEqual(self.ftp.data, self.old)

    def test_refuses_downgrade_or_reused_versions(self):
        for version, code in [("1.9", 10), ("1.9", 12), ("1.10", 11), ("1.9.1", 12)]:
            with self.subTest(version=version), self.assertRaises(ValueError):
                release.deploy(self.ftp, files(version, code), stage_only=False)
            self.check_clean(self.old)

    def test_repeating_live_build_verifies_without_replacing(self):
        release.deploy(self.ftp, self.old, stage_only=False)
        self.verify.assert_called_once_with(self.old)
        self.check_clean(self.old)
        self.assertEqual(self.ftp.activated, [])

    def test_truncated_upload_is_never_activated(self):
        store = self.ftp.storbinary

        def truncate(command, stream, blocksize):
            store(command, stream, blocksize)
            if command.endswith(release.APK):
                self.ftp.data[command[5:]] = b"short"

        self.ftp.storbinary = truncate
        with self.assertRaisesRegex(ValueError, "Upload verification"):
            release.deploy(self.ftp, self.new, stage_only=False)
        self.check_clean(self.old)
        self.assertEqual(self.ftp.activated, [])

    def test_page_rename_failure_restores_apk(self):
        rename = self.ftp.rename

        def reject_page(src, dest):
            if dest == release.PAGE:
                raise ftplib.error_perm("550 Rename failed")
            rename(src, dest)

        self.ftp.rename = reject_page
        with self.assertRaises(ftplib.error_perm):
            release.deploy(self.ftp, self.new, stage_only=False)
        self.check_clean(self.old)

    def test_failed_public_check_rolls_back_every_changed_file(self):
        self.new[".htaccess"] = b"updated cache settings"
        self.verify.side_effect = ValueError("stale page")
        with self.assertRaisesRegex(ValueError, "stale page"):
            release.deploy(self.ftp, self.new, stage_only=False)
        self.check_clean(self.old)

    def test_bundle_includes_cache_rule_and_only_public_files(self):
        with TemporaryDirectory() as folder:
            release.package(self.new, "1.10", Path(folder))
            with ZipFile(Path(folder) / "Game-Vault-1.10-server.zip") as bundle:
                self.assertEqual({n: bundle.read(n) for n in bundle.namelist()}, self.new)
            self.assertEqual((Path(folder) / "Game-Vault-1.10.apk").read_bytes(), self.new[release.APK])


class VerificationTest(unittest.TestCase):
    def test_untrusted_signer(self):
        manifest = "package: name='ch.sbebe.boardgames' versionCode='12' versionName='1.10'"
        certs = "Signer #1 certificate SHA-256 digest: 123"
        with patch.object(release.subprocess, "check_output", side_effect=[manifest, certs]):
            with self.assertRaisesRegex(ValueError, "release key"):
                release.release_files(Path("sdk"), "1.10", 12)

    def test_mismatched_apk(self):
        with patch.object(release.subprocess, "check_output", return_value="package: name='another.app'"):
            with self.assertRaisesRegex(ValueError, "APK does not match"):
                release.release_files(Path("sdk"), "1.10", 12)

    def test_public_download_must_match_and_revalidate(self):
        expected = files("1.10", 12)

        def response(name, data, cache="no-cache"):
            mock = MagicMock()
            mock.__enter__.return_value = mock
            mock.status = 200
            mock.url = release.SITE + name
            mock.headers = {"Cache-Control": cache}
            mock.read.return_value = data
            return mock

        for apk, cache, problem in [(b"old apk", "no-cache", "differs"),
                                    (expected[release.APK], "public", "cache rule")]:
            requests = [response("", expected[release.PAGE]), response(release.APK, apk, cache)]
            with self.subTest(problem=problem), patch.object(release, "urlopen", side_effect=requests):
                with self.assertRaisesRegex(ValueError, problem):
                    release.verify_public(expected)


if __name__ == "__main__":
    unittest.main()
