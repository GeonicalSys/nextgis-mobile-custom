"""SYNC-06 binds an isolated emulator to a single host-owned fixture for this run."""
import contextlib
import http.client
import json
import os
import re

STAND_CLASS = 'com.nextgis.mobile.reliability.IsolatedSyncStandTest'


def check_manifest(data):
    if (not isinstance(data, dict) or not isinstance(data.get('run'), str)
            or not re.fullmatch('[a-f0-9]{16}', data['run'])
            or any(type(data.get(key)) is not int or data[key] <= 0 for key in ('ordinary', 'linked'))
            or data['ordinary'] == data['linked']):
        raise ValueError('Missing distinct isolated resources for SYNC-06')
    return {k: data[k] for k in ('run', 'ordinary', 'linked')}


def check_evidence(manifest, evidence):
    if evidence.get('issues'):
        raise ValueError('Unexpected operations on the isolated stand')
    if check_manifest(evidence) != manifest:
        raise ValueError('Stand identity changed')
    for key in ('ordinary', 'linked'):
        item = evidence.get('checks', {}).get(key, {})
        if not (item.get('committed') is True and item.get('denied') is True
                and item.get('resumed_after_stop') is True
                and item.get('read_after_loss') is True and item.get('independent_read') is True
                and item.get('office_write') is True and item.get('pulled') is True
                and type(item.get('fid')) is int and item['fid'] >= 0
                and type(item.get('commits')) is int and item['commits'] == 1
                and (key != 'linked' or item.get('database_history') is True)):
            raise ValueError('Incomplete SYNC-06 proof for ' + key)
    return {**manifest, 'checks': {key: {field: evidence['checks'][key][field]
            for field in ('fid', 'commits', 'committed', 'denied', 'resumed_after_stop',
                                           'read_after_loss', 'independent_read', 'office_write', 'pulled')
            + (('database_history',) if key == 'linked' else ())} for key in ('ordinary', 'linked')}}


def control(port, part):
    client = http.client.HTTPConnection('127.0.0.1', port, timeout=8)
    try:
        client.request('GET', '/stand/' + part)
        response = client.getresponse()
        if response.status != 200:
            raise ValueError('Stand did not return ' + part)
        return json.loads(response.read(16384))
    finally:
        client.close()


def resume_stand(run_id, role):
    """The adapter withholds the result until the harness has stopped the first process."""
    if role not in ('ordinary', 'linked'):
        raise ValueError('Unexpected SYNC-06 target')
    port = int(os.environ['MOBILE_SYNC_STAND_PORT'])
    if not 1024 <= port <= 65535 or control(port, 'resume/' + role) != {'run': run_id, 'role': role}:
        raise ValueError('Unexpected SYNC-06 restart boundary')


@contextlib.contextmanager
def bind_stand(runner, serial):
    if serial != getattr(runner, 'emulator', None) or serial == getattr(runner, 'phone', None):
        raise ValueError('SYNC-06 requires the owned emulator')
    port = int(os.environ.get('MOBILE_SYNC_STAND_PORT', '0'))
    if not 1024 <= port <= 65535:
        raise ValueError('Start the isolated SYNC-06 host adapter before this check')
    manifest = check_manifest(control(port, 'manifest'))
    args = [runner.adb, '-s', serial, 'reverse']
    runner.command(args + ['--no-rebind', 'tcp:18541', 'tcp:' + str(port)])
    try:
        yield manifest['run']
        runner.checks['sync_06'] = check_evidence(manifest, control(port, 'evidence'))
    finally:
        runner.command(args + ['--remove', 'tcp:18541'])
