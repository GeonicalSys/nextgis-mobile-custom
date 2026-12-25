"""One release changes the offline device, never the test catalogue."""
import copy
import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from mobile_full_scope import CASE, DECISION, OFFLINE, check_route, full_route
from mobile_test_support import expand_selectors, native_catalog, validate_plan


class FullScopeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        root = Path(__file__).resolve().parents[2]
        cls.catalog = native_catalog(root)
        cls.plan = json.loads((root / 'tools/mobile-test-plan.json').read_text(encoding='utf-8', newline=None))

    def route(self, code=232, catalog=None):
        with TemporaryDirectory() as directory:
            root = Path(directory)
            (root / 'app').mkdir()
            (root / 'app/build.gradle').write_text('def productionVersionCode = '+str(code)+'\n', encoding='utf-8', newline='\n')
            return full_route(root, self.plan, catalog or self.catalog)

    def test_one_case_moves_and_all_other_tests_keep_their_devices(self):
        original = copy.deepcopy(self.plan)
        changed = self.route()
        self.assertEqual(validate_plan(original, self.catalog), validate_plan(changed, self.catalog))
        self.assertEqual(self.plan, original)
        for role in ('phone', 'emulator'):
            before = expand_selectors(original[role], self.catalog)
            after = expand_selectors(changed[role], self.catalog)
            self.assertEqual(before ^ after, {CASE})
        self.assertIn(OFFLINE, changed['emulator'])
        self.assertNotIn(OFFLINE, changed['phone'])
        self.assertEqual(changed['offline_routing'], DECISION)
        self.assertEqual(changed['diagnostics'], original['diagnostics'])
        self.assertEqual(changed['related_phone_areas'], original['related_phone_areas'])

    def test_exception_does_not_extend_to_any_other_build_or_case(self):
        for code in (231, 233, 2320):
            self.assertEqual(self.plan, self.route(code))
        with self.assertRaises(ValueError):
            self.route(catalog={**self.catalog, OFFLINE: {CASE, OFFLINE + '#extra'}})

    def test_disallow_missing_mismatched_and_claimed_manual_check(self):
        plan = self.route()
        check_route(plan, {'offline_routing': dict(DECISION)})
        for checks in ({}, {'offline_routing': {**DECISION, 'version_code': 233}},
                       {'offline_routing': DECISION, 'manual_offline': {}}):
            with self.assertRaises(ValueError):
                check_route(plan, checks)
        with self.assertRaises(ValueError):
            check_route(self.plan, {'offline_routing': DECISION})
