import sys
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from mobile_sync_acceptance import bind_stand, check_evidence, check_manifest


class StandTest(unittest.TestCase):
    def setUp(self):
        self.manifest = {'run':'abcdef0123456789', 'ordinary':31, 'linked':32}
        proof = dict(fid=101, commits=1, committed=True, denied=True, resumed_after_stop=True,
                     read_after_loss=True, independent_read=True,
                     office_write=True, pulled=True)
        self.evidence = dict(self.manifest, checks={'ordinary':proof,
                                                  'linked':dict(proof, database_history=True)})

    def test_normal_publication_check_rejects_missing_stand_even_if_case_is_listed(self):
        from mobile_test_support import check_publication_receipt
        from mobile_sync_acceptance import STAND_CLASS
        case = STAND_CLASS + '#verifyOrdinaryAfterRestart'
        receipt = {'scope':'full','status':'passed','source_fingerprint':'fixture',
                   'runs':[], 'checks':{}, 'passed_cases':[case]}
        with patch('mobile_build_identity.validate_basis'), self.assertRaisesRegex(ValueError,'SYNC-06'):
            check_publication_receipt(receipt,'fixture',{case})

    def test_requires_two_targets_and_all_four_directions(self):
        with self.assertRaises(ValueError):
            check_manifest(dict(self.manifest, linked=31))
        self.assertEqual(self.evidence, check_evidence(self.manifest, self.evidence))
        for key, checks in self.evidence['checks'].items():
            for field in checks:
                broken = dict(self.evidence, checks=dict(self.evidence['checks']))
                broken['checks'][key] = dict(checks)
                del broken['checks'][key][field]
                with self.subTest(layer=key, field=field), self.assertRaises(ValueError):
                    check_evidence(self.manifest, broken)

    @patch.dict('os.environ', {'MOBILE_SYNC_STAND_PORT':'19006'})
    def test_restart_cannot_use_a_different_run_or_another_resource(self):
        from mobile_sync_acceptance import resume_stand
        with patch('mobile_sync_acceptance.control', return_value={'run':self.manifest['run'], 'role':'linked'}) as call:
            with self.assertRaises(ValueError):
                resume_stand(self.manifest['run'], 'ordinary')
            with self.assertRaises(ValueError):
                resume_stand('f'*16, 'linked')
            resume_stand(self.manifest['run'], 'linked')
            call.assert_called_with(19006, 'resume/linked')
        with self.assertRaises(ValueError):
            check_evidence(self.manifest, dict(self.evidence, issues=[{'code':'unexpected'}]))

    def test_rejects_old_session_duplicate_commit_and_unverified_db(self):
        with self.assertRaises(ValueError):
            check_evidence(self.manifest,dict(self.evidence, run='f'*16))
        self.evidence['checks']['ordinary']['commits'] = 2
        with self.assertRaises(ValueError):
            check_evidence(self.manifest,self.evidence)
        self.evidence['checks']['ordinary']['commits'] = 1
        self.evidence['checks']['linked']['database_history'] = False
        with self.assertRaises(ValueError):
            check_evidence(self.manifest,self.evidence)

    @patch.dict('os.environ', {'MOBILE_SYNC_STAND_PORT':'19006'})
    def test_no_phone_no_rebinding_and_removal_even_on_failure(self):
        runner = Mock(emulator='emulator-5556',phone='usb',adb='adb',checks={})
        with self.assertRaises(ValueError), bind_stand(runner,'usb'):
            self.fail('Phone was accepted')
        runner.command.assert_not_called()
        with patch('mobile_sync_acceptance.control',return_value=self.manifest):
            with self.assertRaises(RuntimeError), bind_stand(runner,runner.emulator):
                raise RuntimeError('Native test failed')
        self.assertIn('--no-rebind',runner.command.call_args_list[0].args[0])
        self.assertEqual(['--remove','tcp:18541'],runner.command.call_args.args[0][-2:])
        self.assertNotIn('sync_06',runner.checks)
