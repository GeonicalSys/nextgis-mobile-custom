"""Keep original Full attempts immutable and replay only outstanding device checks."""
from __future__ import annotations

import hashlib
import itertools
import json
import os
import re
from dataclasses import dataclass
from pathlib import Path

from mobile_build_identity import recipe, sha256, validate_basis
from mobile_render_acceptance import STRESS_CASE, STRESS_CLASS, STRESS_SEED, check_stress_matrix
from mobile_test_support import PACKAGE, expand_selectors, native_catalog, parse_instrumentation, source_fingerprint

DENIED = 'com.nextgis.mobile.reliability.StakeoutForegroundServiceTest#deniedLocationStopsGuidanceWithoutCrashOrLeakedGps'
OFFLINE = 'com.nextgis.mobile.rendering.DirectVectorTilesOfflineTest'
CHOOSER = 'com.nextgis.mobile.reliability.LayerSelectionDialogTest#allChoicesAndCancelRemainTouchableAtLargeScales'
LARGE = 'com.nextgis.mobile.reliability.LargeTextLayoutTest#'
WINDOW_TESTS = {
    'native': LARGE + 'realMapCloseAndDialogActionsStayReachable',
    'compat': LARGE + 'realMapCloseAndDialogActionsStayReachable',
    'settings': LARGE + 'realSettingsAndSecondaryScreensRetainCompleteLabels',
}
RELIABLE = 'com.nextgis.mobile.reliability.ReliableChangesNativeTest#'
RESTART = (RELIABLE + 'seedAcceptedReceiptBeforeProcessDeath',
           RELIABLE + 'acceptedReceiptCompletesAfterRealProcessRestartWithoutAnotherPost')
NOISE = 'com.nextgis.mobile.util.DiagnosticsNoiseTest#'
BACKLOG = (NOISE + 'seedObsoleteEndpointAndLargeLocalBacklog',
           NOISE + 'coldStartRetainsBacklogAndDelegatingHandlerWithoutRemoteUpload')
FATAL = {'crashWhileOffline', 'hardKillWithoutSdkEnvelopeWhileOffline', 'nativeAbortWhileOffline'}
HTTP_RETRY = 'com.nextgis.mobile.util.DiagnosticsDeliveryTest#workerRetriesTemporaryServerFailureWithoutNetworkChange'
RECEIVER = 'diagnostic-receiver'
SEAL = 'full-attempt.json'
HOST = ('units', 'docs', 'versions')
TEST_ROOTS = ('app/src/androidTest/', 'app/src/test/', 'maplib/src/test/', 'maplibui/src/test/', 'tools/tests/')


def require(ok, message):
    if not ok:
        raise ValueError(message)


def read(path):
    return json.loads(path.read_bytes())


def write(path, value):
    data = json.dumps(value, ensure_ascii=False, indent=2)
    tmp = path.with_name(path.name + '.pending')
    tmp.write_text(data, encoding='utf-8')
    os.replace(tmp, path)


def digest(value):
    return hashlib.sha256(json.dumps(value, sort_keys=True, ensure_ascii=False,
                                     separators=(',', ':')).encode()).hexdigest()


def input_stamp(root, fingerprint):
    """Compare *every* fingerprint input. Only test code and its prose can differ."""
    files = {}
    require(source_fingerprint(root, files=files) == fingerprint, 'Inputs changed while collecting Full evidence')
    tests = {name: value for name, value in files.items() if name.startswith(TEST_ROOTS)}
    product = {name: value for name, value in files.items()
               if name not in tests and not name.startswith('agent-system/knowledge/documentation/')}
    releases = {}
    for brand in ('lisa', 'belka'):
        folder = root / 'app/build/outputs/apk' / brand / 'release'
        paths = list(folder.glob('*.apk'))
        require(len(paths) == 1, 'Exactly one signed APK expected for ' + brand)
        releases[brand] = sha256(paths[0])
    return {'fingerprint': fingerprint, 'protected': digest(product),
            'tests': tests, 'releases': releases,
            'catalog': digest({name: sorted(cases) for name,cases in native_catalog(root).items()})}


def edited_tests(previous, current):
    require(previous['protected'] == current['protected'],
            'Program, version, build recipe, runner or plan changed: start a new Full')
    require(previous['catalog'] == current['catalog'], 'Native catalogue changed: start a new Full')
    require(previous['releases'] == current['releases'], 'Release APK changed: start a new Full')
    a, b = previous['tests'], current['tests']
    changed = sorted(k for k in a.keys() | b.keys() if a.get(k) != b.get(k))
    require(changed and previous['fingerprint'] != current['fingerprint'],
            'Retry requires a recorded test code change after the failed Full')
    require(all(n.startswith(TEST_ROOTS) and '..' not in Path(n).parts for n in changed),
            'Changes outside test sources cannot be accepted')
    return changed


def completed_methods(text, expected):
    """Only retain unambiguous START → OK pairs from a completed, failed JUnit group."""
    if 'FAILURES!!!' not in text or 'INSTRUMENTATION_FAILED' in text or 'Process crashed' in text:
        return set()
    fields, started, finished = {}, set(), {}
    for line in text.splitlines():
        if line.startswith('INSTRUMENTATION_STATUS: '):
            key, _, value = line[len('INSTRUMENTATION_STATUS: '):].partition('=')
            fields[key] = value.strip()
        elif line.startswith('INSTRUMENTATION_STATUS_CODE: '):
            method = fields.get('class', '') + '#' + fields.get('test', '')
            fields = {}
            code = line.rsplit(':', 1)[1].strip()
            if method not in expected or method in finished:
                return set()
            if code == '1':
                if method in started:
                    return set()
                started.add(method)
            elif code in ('0', '-1', '-2', '-3', '-4') and method in started:
                finished[method] = code
            else:
                return set()
    summary = re.search(r'Tests run:\s*(\d+),\s*Failures:\s*(\d+)', text)
    failed = sum(code in ('-1', '-2') for code in finished.values())
    if not summary or not failed or int(summary[2]) != failed or int(summary[1]) > len(expected):
        return set()
    if started != set(finished) or int(summary[1]) != sum(c != '-4' for c in finished.values()):
        return set()
    return {case for case, code in finished.items() if code == '0'}


@dataclass(frozen=True)
class Work:
    role: str
    cases: tuple[str, ...]
    kind: str = 'method'


def profiles():
    for density, font, theme, orientation in itertools.product(
            (420, 540, 617), ('1.0', '1.3', '2.0'), ('light', 'dark'), ('portrait', 'landscape')):
        yield f'chooser-{density}-{font}-{theme}-{orientation}', CHOOSER
    for orientation in ('portrait', 'landscape'):
        for style, test in WINDOW_TESTS.items():
            yield f'real-window-{orientation}-{style}', test


def work_plan(plan, catalog):
    """Profile names are part of identity. A phone method cannot replace a window probe."""
    work = {}
    for role in ('emulator', 'phone'):
        for selector in plan[role]:
            for case in sorted(expand_selectors([selector], catalog)):
                work[case] = Work(role, (case,), 'denied' if case == DENIED else 'method')
    for role, cases, kind in [('phone', (STRESS_SEED, STRESS_CASE), 'stress'),
                              ('phone', BACKLOG, 'backlog'), ('emulator', RESTART, 'restart')]:
        if not any(c in work for c in cases):
            continue
        require(all(c in work and work[c].role == role for c in cases), 'Incomplete restart test assignment')
        for c in cases:
            del work[c]
        work[kind] = Work(role, cases, kind)
    from mobile_sync_acceptance import STAND_CLASS
    stand = tuple(sorted(catalog.get(STAND_CLASS, ())))
    if stand:
        require(len(stand) == 4 and all(work[c].role == 'emulator' for c in stand),
                'Review SYNC-06 restart pairs')
        for c in stand:
            del work[c]
        work['sync_06'] = Work('emulator', stand, 'sync_06')
    delivery = expand_selectors(plan['diagnostics'], catalog)
    require(len(delivery) == 9 and HTTP_RETRY in delivery, 'Review diagnostic delivery protocol before reusing results')
    work['diagnostics'] = Work('emulator', tuple(sorted(delivery - {HTTP_RETRY})), 'diagnostics')
    work[HTTP_RETRY] = Work('emulator', (HTTP_RETRY,))
    for name, test in profiles():
        require(test in work, 'Missing UI test in the native plan: ' + test)
        work[name] = Work('emulator', (test,), 'window')
    for key in sorted(k for k, t in work.items() if t.cases[0].startswith(OFFLINE+'#')):
        work[key] = work.pop(key)
    return work


def captured_files(folder, result):
    proof = {}
    for item in result['runs']:
        name = item['name']
        require(re.fullmatch(r'[\w.$#-]+', name), 'Invalid native log name')
        file = name + ('.json' if name == RECEIVER else '.log')
        require(file not in proof, 'Duplicate execution in one attempt: ' + name)
        proof[file] = sha256(folder / file)
    if 'test_project' in result['checks']:
        proof['test-project-layers.json'] = sha256(folder / 'test-project-layers.json')
    return proof


def check_cleanup(clean, devices):
    require(not clean.get('cleanup_error') and not clean.get('restore_error')
            and not clean.get('angle_restore_error') and not clean.get('resource_guard_error')
            and not clean.get('forced_stop'), 'Previous cleanup failed')
    if 'emulator' in devices:
        require(clean.get('settings_restored') is True, 'Emulator settings were not restored')
        if clean.get('owned_emulator'):
            require(clean['owned_emulator'] == devices['emulator']['serial']
                    and clean.get('owned_console_closed') is True
                    and clean.get('owned_process_exited') is True
                    and not clean.get('owned_job_remaining'), 'Emulator cleanup incomplete')
            if 'owned_console_verified' in clean:
                require(clean['owned_console_verified'] and clean.get('angle_restored') is not False,
                        'Emulator identity or ANGLE restoration missing')


def seal_attempt(runner, root, parent=None, reason=''):
    """Called only after the normal Full cleanup. Keep raw failures and original bindings."""
    folder = runner.output.resolve()
    path = folder / SEAL
    require(not path.exists(), 'Full output directory has already been used')
    runner.assert_build_pair()
    data = read(folder / ('round.json' if parent else 'result.json'))
    require(data['scope'] == 'full' and data['runs'] == runner.results, 'Full run changed')
    clean = read(folder/'cleanup.json')
    check_cleanup(clean, data['devices'])
    require(all(data['checks'].get(k) for k in HOST), 'Host gates incomplete')
    require(not data.get('cleanup_error') and not data.get('restore_error'), 'Attempt cleanup failed')
    require(data['source_fingerprint'] == runner.fingerprint, 'Wrong source for attempt')
    record = {'schema': 1, 'parent': parent, 'reason': reason,
              'input': input_stamp(root, runner.fingerprint),
              'evidence': captured_files(folder, data), 'cleanup': sha256(folder/'cleanup.json'),
              'result': sha256(folder/('round.json' if parent else 'result.json'))}
    write(path, record)
    return {'file': str(path), 'sha256': sha256(path)}


def attempts(ref):
    seen, rows = set(), []
    while ref:
        p = Path(ref['file']).resolve(strict=True)
        require(p.name == SEAL and p not in seen and sha256(p) == ref['sha256'], 'Incomplete or changed Full lineage')
        seen.add(p)
        record = read(p)
        require(record.get('schema') == 1, 'Unknown Full attempt format')
        folder = p.parent
        target = folder / ('round.json' if record['parent'] else 'result.json')
        require(record['result'] == sha256(target) and record['cleanup'] == sha256(folder/'cleanup.json'),
                'Original result or cleanup changed')
        result = read(target)
        require(result['scope'] == 'full' and result['source_fingerprint'] == record['input']['fingerprint'],
                'Can only reuse a Full with its original fingerprint')
        require(captured_files(folder, result) == record['evidence'], 'Original native logs changed')
        check_cleanup(read(folder/'cleanup.json'), result['devices'])
        validate_basis(result['build_basis'], result['source_fingerprint'])
        require(all(result['checks'].get(k) for k in HOST), 'Original host checks did not pass')
        rows.append((folder, record, result))
        ref = record['parent']
    require(rows and not rows[-1][1]['parent'] and rows[-1][2]['status'] == 'failed',
            'The chain must begin with a failed Full')
    return list(reversed(rows))

def role_for(item, devices):
    names = [key for key, d in devices.items() if item.get('device') == d['serial']]
    require(len(names) == 1, 'Log belongs to the wrong device')
    return names[0]


def validate_device(role, device, old=None):
    require(role in ('emulator', 'phone') and device.get('serial') and device.get('hardware')
            and device.get('fingerprint'), 'Incomplete device identity')
    require((device['hardware'] in ('ranchu', 'goldfish')) == (role == 'emulator'), 'Wrong device class')
    if old:
        keys = ['hardware', 'sdk', 'fingerprint']
        if role == 'phone':
            keys.append('serial')
        require(all(device[k] == old[k] for k in keys), 'Full retry requires the same ' + role + ' identity')


def replay(folder, data, work, catalog, pending):
    """Recheck logs instead of accepting a copied list of successes."""
    owner = {c: k for k, job in work.items() if job.kind != 'window' for c in job.cases}
    checks = data['checks']
    devices = data['devices']
    observed, passed = set(), set()
    receiver = False
    for item in data['runs']:
        name = item['name']
        role = role_for(item, devices)
        if name == RECEIVER:
            require(role == 'emulator' and 'diagnostics' in pending and item.get('host_check')
                    and read(folder/(name+'.json')) == item, 'Invalid receiver evidence')
            receiver = not item['failed'] and item['received_reports'] >= 2 and checks.get('process_exit_delivery') is True
            continue
        expected = expand_selectors(item['selectors'], catalog)
        require(expected and expected == set(item['expected_cases']), 'Changed selectors or empty run')
        text = (folder/(name+'.log')).read_text(encoding='utf-8', errors='replace')
        if item.get('failed'):
            require(item['status'] == 'failed', 'Conflicting failure status')
            successes = completed_methods(text, expected) if item.get('phase') == 'completed' else set()
        else:
            require(item.get('phase') == 'completed' and item.get('status') == 'passed', 'Missing end of native execution')
            fatal = next((c for c in expected if c.partition('#')[2] in FATAL and owner.get(c) == 'diagnostics'), None)
            if fatal:
                require(expected == {fatal}, 'Expected fatal probe must run alone')
            raw = parse_instrumentation(text, expected, fatal=fatal)
            require(all(item[k] == v for k, v in raw.items()), 'Native log and reported result differ')
            successes = set(raw['passed'])
        for case in sorted(expected):
            if case == DENIED and name != 'stakeout-location-denied':
                continue  # The normal permission-granted group cannot satisfy this probe.
            if name in work and work[name].kind == 'window':
                key = name
            else:
                require(not name.startswith(('real-window-', 'chooser-')), 'Unknown window profile')
                key = owner[case]
            job = work[key]
            require(key in pending and case in job.cases and role == job.role, 'Unexpected retry or wrong assignment: '+key)
            require((key, case) not in observed, 'Multiple results for the same test in one attempt: '+key)
            observed.add((key, case))
            if case in successes:
                passed.add((key, case))
    if data['status'] == 'passed':
        require(not any(r.get('failed') for r in data['runs']), 'A failed round cannot be marked passed')
    complete = {k for k in pending if all((k, case) in passed for case in work[k].cases)}
    if not receiver:
        complete.discard('diagnostics')
    if 'stress' in complete:
        check_stress_matrix(checks['render_stress'], data['source_fingerprint'], devices['phone'])
    if 'sync_06' in complete:
        from mobile_sync_acceptance import check_manifest, check_evidence
        proof = checks.get('sync_06')
        check_evidence(check_manifest(proof), proof)
    if any(key.startswith(OFFLINE+'#') and work[key].role == 'phone' for key in complete):
        offline = checks.get('manual_offline', {})
        require(offline.get('serial') == devices['phone']['serial'] and offline.get('transport') == 'usb'
                and offline.get('airplane_mode') is True and offline.get('wifi') is False,
                'Manual USB offline evidence missing')
    return complete


class History:
    """Successful units from each sealed attempt retain their own source and device."""
    def __init__(self, root, ref, plan, catalog):
        self.plan, self.catalog = plan, catalog
        self.work = work_plan(plan, catalog)
        self.pending = set(self.work)
        self.credits, self.devices, self.checks = {}, {}, {}
        self.history, self.inputs, self.app_sha = [], None, None
        self.ref = ref
        for folder, record, data in attempts(ref):
            stamp = record['input']
            basis = data['build_basis']
            require(basis['recipe'] == recipe(root), 'Verification build recipe changed')
            app_sha = basis['apks']['app']['sha256']
            changed = []
            if self.inputs:
                require(self.pending and self.last['status'] == 'failed', 'Unneeded or invalid retry')
                require(app_sha == self.app_sha, 'Verification app changed, rerun Full')
                changed = edited_tests(self.inputs, stamp)
                require(record.get('reason', '').strip(), 'Missing reason for test repair')
            else:
                self.app_sha = app_sha
                require(set(data['devices']) == {'phone','emulator'}, 'Missing original device')
            for role, identity in data['devices'].items():
                validate_device(role, identity, self.devices.get(role))
                self.devices.setdefault(role, identity)
            require(self.devices['phone']['serial'] != self.devices['emulator']['serial'], 'Ambiguous device identity')
            from mobile_full_scope import check_route
            check_route(plan, data['checks'])
            if 'offline_routing' in plan:
                self.checks['offline_routing'] = plan['offline_routing']
            project = data['checks'].get('test_project')
            if project:
                require(project.get('snapshot_sha256') == record['evidence']['test-project-layers.json'],
                        'Project policy snapshot changed')
                if 'test_project' in self.checks:
                    require(self.checks['test_project'] == project, 'Project policy differs from earlier Full')
                self.checks['test_project'] = project
            require(self.checks.get('test_project'), 'Missing permitted project')
            cleared = replay(folder, data, self.work, catalog, self.pending)
            failures = [x['name'] for x in data['runs'] if x.get('failed')]
            require(data['status'] in ('failed','passed'), 'Unfinished Full attempt')
            require(record['input']['catalog'] == digest({k: sorted(v) for k,v in catalog.items()}),
                    'Native catalogue differs from the original attempt')
            for key in sorted(cleared):
                self.credits[key] = len(self.history)
                if key == 'stress':
                    self.checks['render_stress'] = data['checks']['render_stress']
                if key == 'sync_06':
                    self.checks[key] = data['checks'][key]
                if key.startswith(OFFLINE+'#') and self.work[key].role == 'phone':
                    self.checks['manual_offline'] = data['checks']['manual_offline']
            self.pending.difference_update(cleared)
            self.history.append({'attempt_sha256': sha256(folder/SEAL), 'source': stamp['fingerprint'],
                                 'result_sha256': record['result'], 'failed': failures,
                                 'reason': record['reason'], 'test_changes': changed,
                                 'remaining': len(self.pending)})
            self.inputs, self.last = stamp, data

    def summary(self):
        require(not self.pending and self.last['status'] == 'passed' and len(self.history) >= 2,
                'Incomplete Full, no publication receipt')
        coverage = {c for job in self.work.values() for c in job.cases}
        checks = {**self.checks, **{k: True for k in HOST}, 'ui_matrix': True,
                  'real_window_matrix': True, 'process_exit_delivery': True}
        return {'schema_version': 3, 'scope':'full', 'status':'passed', 'mode':'test-repair',
                'source_fingerprint':self.last['source_fingerprint'], 'build_basis':self.last['build_basis'],
                'created_at':self.last['created_at'], 'devices':self.devices, 'checks':checks,
                'passed_cases': sorted(coverage), 'completion_attempt':self.credits,
                'history':self.history, 'lineage':self.ref}


def check_repaired(receipt, root, fingerprint, required, required_phone, required_emulator):
    """A second, independent replay for Check-Publication, including historical failures."""
    from mobile_test_support import native_catalog, validate_plan
    from mobile_full_scope import full_route
    catalog = native_catalog(root)
    plan = full_route(root, read(root/'tools/mobile-test-plan.json'), catalog)
    require(validate_plan(plan, catalog) == set(required), 'Different native catalogue')
    require(set(required_phone) == expand_selectors(plan['phone'], catalog)
            and set(required_emulator) == set(required)-set(required_phone), 'Changed native routing')
    state = History(root, receipt['lineage'], plan, catalog)
    require(state.inputs == input_stamp(root, fingerprint), 'Current APKs or source differ from accepted Full')
    require(receipt == state.summary(), 'Full retry coverage or history differs from sealed native logs')

def run_pending(runner, history):
    """Execute actual native checks on their original side. Preserve grouped preconditions."""
    remaining = history.pending
    jobs = {key: task for key, task in history.work.items() if key in remaining}
    for role in ('emulator', 'phone'):
        if role not in runner.full_targets:
            continue
        serial = runner.devices[role]['serial']
        for key, task in jobs.items():
            if task.role != role or task.kind != 'method':
                continue
            case, = task.cases
            label = role + '-' + case.rsplit('.', 1)[1].replace('#', '-')
            if role == 'phone':
                if case.startswith(OFFLINE+'#'):
                    continue
                runner.phone_native(case, label)
            else:
                runner.native(serial, [case], label)
        if role == 'emulator':
            if 'sync_06' in jobs:
                from mobile_sync_acceptance import STAND_CLASS
                runner.native(serial, [STAND_CLASS], 'emulator-IsolatedSyncStandTest')
            if 'restart' in jobs:
                seed = runner.native(serial, [RESTART[0]], 'emulator-ReliableChangesNativeTest-seed')
                if not seed['failed']:
                    for package in (PACKAGE, PACKAGE + '.test'):
                        runner.shell(serial, 'am', 'force-stop', package)
                    runner.native(serial, [RESTART[1]], 'emulator-ReliableChangesNativeTest-restart', reset=False)
            if DENIED in jobs:
                runner.grant_and_deny(serial)
            if 'diagnostics' in jobs:
                runner.diagnostics(include_http_retry=False)
            if any(key.startswith('chooser-') for key in jobs):
                runner.ui_matrix(only=remaining)
            if any(key.startswith('real-window-') for key in jobs):
                runner.real_window_matrix(only=remaining)
        else:
            if 'stress' in jobs:
                runner.native(serial, [STRESS_CLASS], 'phone-MapRenderStressTest')
            if 'backlog' in jobs:
                seed = runner.native(serial, [BACKLOG[0]], 'phone-DiagnosticsNoiseTest-seed')
                if not seed['failed']:
                    runner.native(serial, [BACKLOG[1]], 'phone-DiagnosticsNoiseTest-restart', reset=False)
            for key in jobs:
                if key.startswith(OFFLINE+'#') and jobs[key].role == 'phone':
                    runner.phone_native(key, 'phone-' + key.rsplit('.', 1)[1].replace('#', '-'))


def retry_after_test_fix(runner, root):
    """Repeat a failed Full's missing work after a documented instrumentation-only fix."""
    args = runner.args
    require(args.scope == 'full' and not args.skip_build and not args.phone_only,
            'Retry requires Full, a fresh build and automatic role selection')
    reason = (args.test_fix_reason or '').strip()
    require(0 < len(reason) <= 1000, 'Explain the test-only fix, up to 1000 characters')
    folder = runner.output.resolve()
    require(not any(folder.iterdir()), 'Choose a new empty output directory for a retry')
    original = Path(args.retry_failed_from).resolve(strict=True)
    require(original.is_dir() and original != folder, 'Keep all previous Full attempts')
    p = original / SEAL
    ref = {'file': str(p), 'sha256': sha256(p)}
    prior = History(root, ref, runner.plan, runner.catalog)
    require(prior.pending and prior.last['status'] == 'failed', 'A completed Full cannot be retried')
    gate = root/'build/verification/full-passed.json'
    gate.unlink(missing_ok=True)
    runner.full_targets = {prior.work[k].role for k in prior.pending}
    runner.full_retry_project = any('ProjectLayerSelectionTest#' in case
                                    for k in prior.pending for case in prior.work[k].cases)
    print('Full retry: '+str(len(prior.pending))+' checks requiring '+', '.join(sorted(runner.full_targets)), flush=True)
    try:
        try:
            runner.build()
            runner.assert_build_pair()
            edited_tests(prior.inputs, input_stamp(root, runner.fingerprint))
            require(runner.build_basis['apks']['app']['sha256'] == prior.app_sha,
                    'Verification app changed. Rerun Full.')
            runner.select_devices()
            require(set(runner.devices) == runner.full_targets, 'Unexpected retry device selection')
            for role, current in runner.devices.items():
                validate_device(role, current, prior.devices[role])
            if runner.full_retry_project:
                require(runner.checks['test_project'] == prior.checks['test_project'], 'Test project policy changed')
            for role in ('emulator','phone'):
                if role in runner.full_targets:
                    runner.install(runner.devices[role]['serial'])
                    if role == 'emulator':
                        runner.configure_emulator_graphics()
            run_pending(runner, prior)
            runner.assert_build_pair()
        finally:
            runner.restore()
        runner.assert_build_pair()
        pending = prior.pending - replay(folder, runner.receipt('running'), prior.work,
                                         runner.catalog, prior.pending)
        failed = bool(pending) or any(x.get('failed') for x in runner.results)
        write(folder/'round.json', runner.receipt('failed' if failed else 'passed'))
        latest = seal_attempt(runner, root, ref, reason)
        if failed:
            raise RuntimeError('Full retry still has incomplete checks: '+', '.join(sorted(pending)))
        combined = History(root, latest, runner.plan, runner.catalog).summary()
        check_repaired(combined, root, runner.fingerprint, runner.required,
                       runner.required_phone, runner.required - runner.required_phone)
        runner.assert_build_pair()
        write(folder/'result.json', combined)
        write(gate, combined)
        print('PASS Full after test-only repair: '+str(len(combined['passed_cases']))+' native cases', flush=True)
    except Exception as error:
        receipt = runner.receipt('failed')
        receipt.update(error=str(error), retry_of=ref)
        write(folder/'result.json', receipt)
        raise
