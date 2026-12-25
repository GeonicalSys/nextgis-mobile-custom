"""Only the 232 candidate uses the emulator for the disconnected MVT test."""
from pathlib import Path
import re

OFFLINE = 'com.nextgis.mobile.rendering.DirectVectorTilesOfflineTest'
CASE = OFFLINE + '#offlineQuarterAcrossTileSeamsRetainsOneInteriorLabelAndFillOutlinePixels'
DECISION = {'version_code': 232, 'owner_decision': '2026-12-25', 'case': CASE,
            'device': 'emulator', 'phone_airplane_mode': 'waived'}


def full_route(root: Path, plan, catalog):
    # Keep the ordinary roster and all Related runs independent of this one release.
    source = (root / 'app/build.gradle').read_text(encoding='utf-8')
    codes = re.findall(r'(?m)^def productionVersionCode\s*=\s*(\d+)\s*$', source)
    if codes != ['232']:
        return plan
    if (catalog.get(OFFLINE) != {CASE} or plan['phone'].count(OFFLINE) != 1
            or OFFLINE in plan['emulator'] or OFFLINE in plan['diagnostics']):
        raise ValueError('Review the single 232 offline assignment before running Full')
    return {**plan, 'phone': [entry for entry in plan['phone'] if entry != OFFLINE],
            'emulator': [*plan['emulator'], OFFLINE], 'offline_routing': dict(DECISION)}


def check_route(plan, checks):
    if checks.get('offline_routing') != plan.get('offline_routing'):
        raise ValueError('The offline device does not match the release scope')
    if 'offline_routing' in plan and 'manual_offline' in checks:
        raise ValueError('Unexpected manual airplane mode evidence')
