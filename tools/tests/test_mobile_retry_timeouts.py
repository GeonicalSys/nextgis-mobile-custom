"""The next release grants slower fixtures time, without changing the product SLA."""
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import Mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import run_mobile_tests
import test_mobile_native_failures as native


ROOT = Path(__file__).resolve().parents[2]
JAVA = ROOT / 'app/src/androidTest/java/com/nextgis/mobile'


class StartupAndReadinessTest(unittest.TestCase):
    def test_emulator_handshake_is_longer_but_never_disables_the_watchdog(self):
        with TemporaryDirectory() as directory:
            runner = native.NativeFailureCollectionTest().runner(directory)
            for device, expected in ((runner.emulator,180), (runner.phone,60)):
                with self.subTest(device=device):
                    runner.command = Mock(return_value=native.output(0))
                    result = runner.native(device, [native.CASE], 'probe-'+device)
                    self.assertEqual(result['passed'], [native.CASE])
                    self.assertEqual(runner.command.call_args.kwargs['native_startup_timeout'], expected)

    def test_startup_has_one_budget_and_still_requires_real_basemap_and_workspace(self):
        text = (JAVA/'util/VerificationTestRunner.java').read_bytes().decode('utf-8')
        self.assertIn('VerificationEnvironment.isEmulator() ? 90L : 30L', text)
        self.assertIn('startupCallbacks.await(seconds,', text)
        self.assertIn('remaining = deadline - android.os.SystemClock.uptimeMillis()', text)
        self.assertIn('!basemap.awaitIdle(remaining)', text)
        self.assertIn('ProjectOperationCoordinator.isBusy()', text)
        self.assertIn('uptimeMillis() >= deadline', text)
        driver = Path(run_mobile_tests.__file__).read_bytes().decode('utf-8')
        self.assertIn('until=time.monotonic()+540', driver)
        self.assertIn('deadline = time.monotonic() + 600', driver)
        self.assertIn('timeout=900', driver)

    def test_radio_reconnect_and_restore_have_a_bound_and_a_real_connection(self):
        text = (JAVA/'reliability/EmulatorNetworkFixture.java').read_bytes().decode('utf-8')
        self.assertEqual(2,text.count('SystemClock.elapsedRealtime() + 45000'))
        self.assertIn('getType() == ConnectivityManager.TYPE_WIFI && info.isConnected()',text)
        self.assertIn('Isolated emulator only',text)
        self.assertIn('assertTrue("Fixture connectivity did not reach ',text)
        self.assertIn('restoration", expectedState, wifiManager.getWifiState()',text)

    def test_window_and_render_readiness_do_not_relax_the_visual_checks(self):
        profiles = {
            'reliability/CascadingFormsTest.java': ('+30000, stableSince=0', 'Gesture window did not settle'),
            'rendering/TrackControlsTest.java': ('+ 90000', 'Track UI/native source did not settle'),
            'rendering/TrackStopConfirmationTest.java': ('+ 90000', 'Recording/confirmation did not settle'),
            'rendering/NativeStyleTouch.java': ('+45000', 'Target bounds must remain stable'),
            'rendering/VectorStyleRenderingTest.java': ('frame.await(45,TimeUnit.SECONDS)', 'native frame and glyphs must finish'),
            'rendering/NativeSqliteVectorRenderingTest.java': ('deadline = started + 90000', 'Actual pixel oracle did not settle'),
            'rendering/LocationOrbitTest.java': ('+ 90_000', 'Native MapLibre state did not settle'),
        }
        for path, requirements in profiles.items():
            code = (JAVA/path).read_bytes().decode('utf-8')
            with self.subTest(path=path):
                for token in requirements:
                    self.assertIn(token,code)
