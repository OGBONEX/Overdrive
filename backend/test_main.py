import os
import unittest
from unittest.mock import patch

from fastapi import HTTPException
import main


class LauncherFeedTests(unittest.TestCase):
    def tearDown(self):
        for key in ("OVERDRIVE_LAUNCHER_VERSION", "OVERDRIVE_LAUNCHER_URL", "OVERDRIVE_LAUNCHER_SHA256", "OVERDRIVE_LAUNCHER_NOTES", "OVERDRIVE_LAUNCHER_DOWNLOADS"):
            os.environ.pop(key, None)

    def test_release_manifest_maps_only_files_with_checksum(self):
        filename="AstraX-2.4.0-windows-x64-update.zip"
        releases=[{"draft":False,"tag_name":"v2.4.0","body":"Release notes","assets":[
            {"name":"SHA256SUMS.txt","browser_download_url":"https://github.com/OGBONEX/Overdrive/releases/download/v2.4.0/SHA256SUMS.txt"},
            {"name":filename,"browser_download_url":"https://github.com/OGBONEX/Overdrive/releases/download/v2.4.0/"+filename},
            {"name":"AstraX-2.4.0-linux-x64-update.zip","browser_download_url":"https://github.com/OGBONEX/Overdrive/releases/download/v2.4.0/linux.zip"}
        ]}]
        result=main.build_release_manifest(releases,"d"*64+"  "+filename)
        self.assertEqual(result["version"],"2.4.0")
        self.assertIn("windows-x64",result["downloads"])
        self.assertNotIn("linux-x64",result["downloads"])

    def test_configured_platform_feed(self):
        import json
        packages={"windows-x64":{"downloadUrl":"https://downloads.example.com/astrax.zip","sha256":"a"*64}}
        with patch.dict(os.environ,{"OVERDRIVE_LAUNCHER_VERSION":"1.2.3","OVERDRIVE_LAUNCHER_DOWNLOADS":json.dumps(packages)}):
            result=main.launcher_latest()
        self.assertEqual(result["version"],"1.2.3")
        self.assertEqual(result["downloads"]["windows-x64"]["sha256"],"a"*64)

    def test_rejects_non_https_package(self):
        import json
        packages={"linux-x64":{"downloadUrl":"http://example.com/astrax.zip","sha256":"b"*64}}
        with patch.dict(os.environ,{"OVERDRIVE_LAUNCHER_VERSION":"1.2.3","OVERDRIVE_LAUNCHER_DOWNLOADS":json.dumps(packages)}):
            with self.assertRaises(HTTPException): main.launcher_latest()

    def test_rejects_invalid_checksum(self):
        import json
        packages={"linux-x64":{"downloadUrl":"https://example.com/astrax.zip","sha256":"bad"}}
        with patch.dict(os.environ,{"OVERDRIVE_LAUNCHER_VERSION":"1.2.3","OVERDRIVE_LAUNCHER_DOWNLOADS":json.dumps(packages)}):
            with self.assertRaises(HTTPException): main.launcher_latest()


if __name__ == "__main__":
    unittest.main()
