"""Fail-closed parsing, source coverage and publication receipts for Android verification."""
from __future__ import annotations
import hashlib
import json
from pathlib import Path
import re
import subprocess

PACKAGE = 'com.nextgis.mobile.verification.debug'
RUNNER = PACKAGE + '.test/com.nextgis.mobile.util.VerificationTestRunner'
METHOD = re.compile(r'@Test(?:\([^)]*\))?.*?(?:public\s+void\s+|fun\s+)(\w+)\s*\(', re.S)


def phone_unlocked(trust_dump: str) -> bool:
    """Read the active Android user's keyguard state, never another profile's state."""
    for line in trust_dump.splitlines():
        if re.match(r'^\s*User .*\(id=\d+,[^)]*\)\s+\(current\):', line):
            state = re.search(r'\bdeviceLocked=(true|false|0|1)\b', line)
            if state:
                return state.group(1) in ('false', '0')
    raise ValueError('Cannot determine the selected phone lock state; UI verification cannot start')


def native_catalog(root: Path) -> dict[str, set[str]]:
    result = {}
    for path in sorted((root / 'app/src/androidTest/java').rglob('*')):
        if path.suffix not in ('.java', '.kt'):
            continue
        text = path.read_text(encoding='utf-8-sig')
        methods = set(METHOD.findall(text))
        if methods:
            package = re.search(r'^package\s+([\w.]+)', text, re.M).group(1)
            name = package + '.' + path.stem
            result[name] = {name + '#' + method for method in methods}
    return result


def avd_names(listing: str) -> list[str]:
    # Some Windows emulator builds merge crash-reporter diagnostics into -list-avds output.
    return [line.strip() for line in listing.splitlines() if re.fullmatch(r'[\w.-]+',line.strip(),re.ASCII)]


def expand_selectors(selectors: list[str], catalog: dict[str, set[str]]) -> set[str]:
    result = set()
    for selector in selectors:
        name, _, method = selector.partition('#')
        if name not in catalog:
            raise ValueError('Unknown native test class: ' + name)
        cases = catalog[name] if not method else {selector}
        if not cases <= catalog[name]:
            raise ValueError('Unknown native test method: ' + selector)
        result.update(cases)
    return result


def validate_plan(plan: dict, catalog: dict[str, set[str]]) -> set[str]:
    classified = set(plan['phone']) | set(plan['emulator']) | set(plan['diagnostics'])
    if classified != set(catalog):
        raise ValueError('Native test routing is incomplete: missing=' + str(sorted(set(catalog)-classified))
                         + ' obsolete=' + str(sorted(classified-set(catalog))))
    if set(plan['phone']) & (set(plan['emulator']) | set(plan['diagnostics'])):
        raise ValueError('A test class is routed to both phone and emulator')
    if not set(plan.get('isolated_methods', [])) <= classified:
        raise ValueError('Unknown class in per-method isolation routing')
    for selectors in plan['areas'].values():
        expand_selectors(selectors, catalog)
    for area,selectors in plan.get('related_phone_areas',{}).items():
        if area not in plan['areas']:
            raise ValueError('Unknown Related phone area: '+area)
        if not expand_selectors(selectors,catalog) <= expand_selectors(plan['areas'][area],catalog):
            raise ValueError('Related phone cases must belong to their selected area: '+area)
    return set().union(*catalog.values())


def parse_instrumentation(text: str, expected: set[str], *, fatal: str | None = None) -> dict:
    fields, passed, skipped, failed, started = {}, set(), set(), set(), set()
    for line in text.splitlines():
        if line.startswith('INSTRUMENTATION_STATUS: '):
            key, _, value = line[len('INSTRUMENTATION_STATUS: '):].partition('=')
            fields[key] = value.strip()
        elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
            code = int(line.rsplit(':', 1)[1])
            case = fields.get('class', '') + '#' + fields.get('test', '')
            if code == 1: started.add(case)
            elif code == 0: passed.add(case)
            elif code == -4: skipped.add(case)
            else: failed.add(case)
            fields = {}
    if fatal:
        if fatal not in started or 'shortMsg=Process crashed' not in text or 'FAILURES!!!' in text:
            raise ValueError('The explicitly selected fatal phase did not terminate as expected')
        return {'passed': [fatal], 'skipped': [], 'expected_crash': True}
    if failed or 'FAILURES!!!' in text or 'INSTRUMENTATION_FAILED' in text or 'Process crashed' in text:
        raise ValueError('Android instrumentation failed: ' + ', '.join(sorted(failed)))
    count = re.search(r'OK \((\d+) tests?\)', text)
    if not count or int(count.group(1)) <= 0 or passed | skipped != expected:
        raise ValueError('No complete native result for every requested test: missing='
                         + str(sorted(expected-passed-skipped)))
    if passed & skipped or not passed:
        raise ValueError('No successfully executed native cases')
    return {'passed': sorted(passed), 'skipped': sorted(skipped), 'expected_crash': False}


def source_fingerprint(root: Path, *, files: dict | None = None) -> str:
    digest = hashlib.sha256()
    for prefix in ('', 'maplib/', 'maplibui/', 'easypicker/'):
        directory = root / prefix
        listing = subprocess.check_output(['git', '-C', str(directory), 'ls-files', '-z',
                                           '--cached', '--others', '--exclude-standard'])
        for relative in sorted(set(listing.decode('utf-8').split('\0'))):
            path = directory / relative
            if not relative or not path.is_file(): continue
            # Local secrets/build products are ignored by Git. Docs-only edits do not stale code tests.
            if relative.startswith(('docs/', 'update-reports/')) or '/docs/' in relative or path.suffix.lower() == '.md': continue
            body = path.read_bytes()
            digest.update((prefix + relative).encode('utf-8') + b'\0')
            digest.update(body)
            if files is not None:
                files[prefix + relative] = hashlib.sha256(body).hexdigest()
    return digest.hexdigest()


def check_publication_receipt(receipt: dict, fingerprint: str, required: set[str], *,
                              required_phone: frozenset[str] = frozenset(),
                              required_emulator: frozenset[str] = frozenset(),
                              root: Path | None = None) -> None:
    if receipt.get('scope') != 'full' or receipt.get('status') != 'passed':
        raise ValueError('Publication requires a successful full run, not a related/CI run')
    if receipt.get('source_fingerprint') != fingerprint:
        raise ValueError('The application or test sources changed after the full run')
    from mobile_build_identity import validate_basis
    validate_basis(receipt.get('build_basis'),fingerprint)
    if receipt.get('schema_version') == 3 or 'lineage' in receipt or receipt.get('mode') == 'test-repair':
        from mobile_full_retry import check_repaired
        check_repaired(receipt, root or Path(__file__).resolve().parents[1], fingerprint,
                       required, required_phone, required_emulator)
        return
    if any(result.get('failed') for result in receipt.get('runs', [])):
        raise ValueError('The full run contains a failed native attempt, even if a repeat passed')
    from mobile_sync_acceptance import STAND_CLASS, check_evidence, check_manifest
    if any(case.partition('#')[0] == STAND_CLASS for case in required):
        proof = receipt.get('checks', {}).get('sync_06')
        check_evidence(check_manifest(proof), proof)
    if not required <= set(receipt.get('passed_cases', [])):
        raise ValueError('The full run did not execute every native case successfully')
    if not all(receipt.get('checks', {}).get(key) for key in ('units', 'docs', 'versions', 'ui_matrix', 'real_window_matrix', 'test_project')):
        raise ValueError('Unit/docs/version/UI acceptance is incomplete')
    devices = receipt.get('devices', {})
    physical_device = devices.get('phone')
    if not physical_device or not devices.get('emulator'):
        raise ValueError('The emulator and selected physical device results are required')
    if required_phone:
        serial = physical_device.get('serial')
        hardware = physical_device.get('hardware')
        if not serial or not hardware or hardware in ('ranchu', 'goldfish'):
            raise ValueError('Publication requires a real verification physical device identity')
        physical_cases = {case for row in receipt.get('runs', []) if row.get('device') == serial
                          for case in row.get('passed', [])}
        if not required_phone <= physical_cases:
            raise ValueError('The selected physical device did not complete every assigned case')
    if required_emulator:
        emulator = devices['emulator']
        emulator_serial = emulator.get('serial')
        if (not emulator_serial or emulator.get('hardware') not in ('ranchu', 'goldfish')
                or emulator_serial == physical_device.get('serial')):
            raise ValueError('Publication requires a distinct verification emulator identity')
        emulator_cases = {case for row in receipt.get('runs', []) if row.get('device') == emulator_serial
                          for case in row.get('passed', [])}
        if not required_emulator <= emulator_cases:
            raise ValueError('The selected emulator did not complete every assigned case')
    from mobile_render_acceptance import STRESS_CASE, check_stress_matrix
    if STRESS_CASE in required:
        check_stress_matrix(receipt.get('checks', {}).get('render_stress'), fingerprint, physical_device)
