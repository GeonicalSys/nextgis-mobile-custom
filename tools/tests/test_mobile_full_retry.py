"""Full repair uses immutable per-method evidence and never substitutes Related."""
import copy
import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
from types import SimpleNamespace
import unittest
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import mobile_full_retry as retry
from mobile_test_support import check_publication_receipt, parse_instrumentation, expand_selectors
from mobile_build_identity import validate_basis
from run_mobile_tests import Verification
from test_mobile_test_support import valid_build_basis


PHONE = 'sample.PhoneTest#one'
EMU = 'sample.EmulatorTest#one'
OTHER = 'sample.EmulatorTest#two'
DIAGNOSTIC = 'com.nextgis.mobile.util.DiagnosticsDeliveryTest'
DEVICES = {
    'phone':dict(serial='real-usb', sdk=37, hardware='real', fingerprint='physical'),
    'emulator':dict(serial='emulator-5556', sdk=36, hardware='ranchu', fingerprint='image'),
}
CHECKS = dict(units=True, versions=True, docs=True, ui_matrix=True, real_window_matrix=True,
              process_exit_delivery=True)
INPUTS = dict(catalog='same-tests',protected='stable', tests={'app/src/androidTest/java/Test.java':'initial'},
              fingerprint='sourceA', releases={'lisa':'release1', 'belka':'release2'})


def output(cases, fail=(), fatal=False):
    lines=[]
    for c in sorted(cases):
        cls, method = c.split('#')
        for code in (1,) if fatal else (1, -2 if c in fail else 0):
            lines.extend(['INSTRUMENTATION_STATUS: class='+cls, 'INSTRUMENTATION_STATUS: test='+method,
                          'INSTRUMENTATION_STATUS_CODE: '+str(code)])
    if fail:
        lines += ['FAILURES!!!', f'Tests run: {len(cases)},  Failures: {len(fail)}']
    elif fatal:
        lines.append('INSTRUMENTATION_RESULT: shortMsg=Process crashed')
    else:
        lines.append(f'OK ({len(cases)} tests)')
    lines.append('INSTRUMENTATION_CODE: -1')
    return '\n'.join(lines)+'\n'


def record(folder, name, role, cases, fail=(), fatal=False):
    raw=output(cases,fail,fatal)
    (folder/(name+'.log')).write_text(raw, encoding='utf-8', newline='\n')
    payload=dict(name=name, selectors=list(cases), expected_cases=sorted(cases),
                 device=DEVICES[role]['serial'], phase='completed', status='failed' if fail else 'passed',
                 failed=bool(fail), passed=[], skipped=[], expected_crash=fatal)
    if not fail:
        payload.update(parse_instrumentation(raw,set(cases),fatal=cases[0] if fatal else None))
    return payload


class PerMethodTests(unittest.TestCase):
    def test_keep_eight_real_successes_in_a_nine_test_failure(self):
        cases=['example.Tracks#t'+str(i) for i in range(9)]
        text=output(cases,[cases[3]])
        self.assertEqual(set(cases)-{cases[3]},retry.completed_methods(text,set(cases)))

    def test_never_grant_unverified_or_ambiguous_methods(self):
        text=output([EMU,OTHER],[OTHER])
        for s in (text.replace('FAILURES!!!',''), text.replace('Failures: 1','Failures: 0'),
                  text.replace('CODE: 1','CODE: 0'),text+text,text+'Process crashed',
                  text.replace('CODE: 0','CODE: -4'), text.replace('test=one','test=unregistered')):
            self.assertFalse(retry.completed_methods(s,{EMU,OTHER}))

    def test_product_change_release_change_and_no_test_change_fail_closed(self):
        nxt=copy.deepcopy(INPUTS)
        nxt['tests']['app/src/androidTest/java/Test.java']='changed'
        nxt['fingerprint']='sourceB'
        self.assertEqual(list(nxt['tests']),retry.edited_tests(INPUTS,nxt))
        for item in [INPUTS,dict(nxt,protected='changed'),dict(nxt,catalog='other-tests'),dict(nxt,releases={}),
                     dict(nxt,tests={'app/src/main/java/App.java':'changed'}),
                     dict(nxt,tests={'app/src/androidTest/../main/java/App.java':'changed'})]:
            with self.assertRaises(ValueError):retry.edited_tests(INPUTS,item)

    def test_retry_only_one_window_and_keep_both_orientations_in_the_roster(self):
        v=Verification.__new__(Verification)
        v.prepare=Mock();v.results=[];v.checks={};v.emulator='emulator-5556'
        v.shell=Mock();v.native=Mock()
        slots=dict(retry.profiles())
        self.assertEqual(42,len(slots))
        names=['chooser-540-2.0-light-landscape','real-window-landscape-compat']
        v.ui_matrix(only=set(names))
        v.real_window_matrix(only=set(names))
        self.assertEqual(names,[c.args[2] for c in v.native.call_args_list])
        self.assertEqual('compat',v.native.call_args.kwargs['extra']['dialogStyle'])

    def test_schedule_only_the_failed_phone_or_emulator_case_or_both(self):
        jobs={PHONE:retry.Work('phone',(PHONE,)),EMU:retry.Work('emulator',(EMU,)),
              OTHER:retry.Work('emulator',(OTHER,))}
        for pending in ({PHONE},{OTHER},{OTHER,PHONE}):
            v=Mock();v.devices=DEVICES;v.full_targets={jobs[k].role for k in pending}
            retry.run_pending(v,SimpleNamespace(work=jobs,pending=pending))
            self.assertEqual([PHONE] if PHONE in pending else [],[c.args[0] for c in v.phone_native.call_args_list])
            self.assertEqual([[OTHER]] if OTHER in pending else [],[c.args[1] for c in v.native.call_args_list])
            v.diagnostics.assert_not_called()
            v.ui_matrix.assert_not_called()

    def test_no_other_device_needed_for_one_sided_retry(self):
        for side in ('emulator','phone'):
            v=Verification.__new__(Verification)
            v.args=SimpleNamespace(scope='full',phone_serial=None,emulator_serial=None,
                                   allow_emulator=side=='emulator',emulator_graphics='native')
            v.full_targets={side};v.full_retry_project=False;v.plan={'phone':[]}
            v.adb='adb';v.command=Mock(return_value='real-usb device' if side=='phone' else '')
            v.identity=Mock(side_effect=lambda s,k:s)
            v.select_project=Mock();v.start_emulator=Mock(side_effect=RuntimeError('emulator only'))
            if side=='emulator':
                with self.assertRaisesRegex(RuntimeError,'emulator only'):v.select_devices()
                v.identity.assert_not_called()
            else:
                v.select_devices();v.identity.assert_called_once_with('real-usb','phone')
                v.start_emulator.assert_not_called()
            v.select_project.assert_not_called()

    def test_restart_handshake_cannot_be_replaced_by_a_seed_alone(self):
        job=retry.Work('emulator',retry.RESTART,'restart')
        with TemporaryDirectory() as root:
            path=Path(root)
            item=record(path,'seed','emulator',[retry.RESTART[0]])
            data={'devices':DEVICES,'checks':CHECKS,'runs':[item],'status':'failed'}
            cat={retry.RELIABLE[:-1]:set(retry.RESTART)}
            pending={'restart'}
            self.assertFalse(retry.replay(path,data,{'restart':job},cat,pending))
            data['runs'].append(record(path,'reopen','emulator',[retry.RESTART[1]]))
            self.assertEqual(pending,retry.replay(path,data,{'restart':job},cat,pending))

    def test_manual_offline_is_bound_to_the_actual_usb_phone(self):
        c=retry.OFFLINE+'#one'
        job=retry.Work('phone',(c,))
        with TemporaryDirectory() as root:
            path=Path(root)
            info=dict(serial='real-usb',transport='usb',airplane_mode=True,wifi=False)
            data={'devices':DEVICES,'checks':dict(CHECKS,manual_offline=info),'status':'passed',
                  'runs':[record(path,'offline','phone',[c])]}
            def replay():return retry.replay(path,data,{c:job},{retry.OFFLINE:{c}},{c})
            self.assertEqual({c},replay())
            for bad in (dict(info,wifi=True),dict(info,airplane_mode=False),dict(info,serial='other')):
                data['checks']['manual_offline']=bad
                with self.assertRaisesRegex(ValueError,'USB'):replay()

    def test_offline_on_emulator_requires_original_emulator_log_and_never_calls_the_phone(self):
        c=retry.OFFLINE+'#one'
        job=retry.Work('emulator',(c,))
        with TemporaryDirectory() as root:
            path=Path(root)
            data={'devices':DEVICES,'checks':dict(CHECKS),'status':'passed',
                  'runs':[record(path,'offline','emulator',[c])]}
            def replay():return retry.replay(path,data,{c:job},{retry.OFFLINE:{c}},{c})
            self.assertEqual({c}, replay())
            data['runs']=[record(path,'offline','phone',[c])]
            with self.assertRaises(ValueError):replay()
            runner=Mock(devices=DEVICES, full_targets={'phone','emulator'})
            retry.run_pending(runner,SimpleNamespace(work={c:job},pending={c}))
            runner.native.assert_called_once()
            runner.phone_native.assert_not_called()

    def test_all_stand_methods_without_server_proof_are_rejected(self):
        from mobile_sync_acceptance import STAND_CLASS
        cases=tuple(STAND_CLASS+'#'+name for name in ('commitA','resumeA','commitB','resumeB'))
        with TemporaryDirectory() as root:
            path=Path(root)
            data={'devices':DEVICES,'checks':dict(CHECKS),'status':'passed',
                  'runs':[record(path,'stand','emulator',list(cases))]}
            job=retry.Work('emulator',cases,'sync_06')
            with self.assertRaisesRegex(ValueError,'SYNC-06'):
                retry.replay(path,data,{'sync_06':job},{STAND_CLASS:set(cases)},{'sync_06'})

    def test_stress_uses_the_original_device_and_original_fingerprint(self):
        cases=(retry.STRESS_SEED,retry.STRESS_CASE)
        with TemporaryDirectory() as root:
            path=Path(root);matrix={'schema_version':1,'entries':[]}
            data={'devices':DEVICES,'source_fingerprint':'old','checks':dict(CHECKS,render_stress=matrix),
                  'status':'passed','runs':[record(path,'stress','phone',list(cases))]}
            def replay():
                return retry.replay(path,data,{'stress':retry.Work('phone',cases,'stress')},
                                    {retry.STRESS_CLASS:set(cases)},{'stress'})
            with self.assertRaises(ValueError):replay()
            with patch('mobile_full_retry.check_stress_matrix') as gate:
                self.assertEqual({'stress'},replay())
                gate.assert_called_once_with(matrix,'old',DEVICES['phone'])


class ChainedAcceptanceTests(unittest.TestCase):
    def setUp(self):
        folder=TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root=Path(folder.name)
        self.tools=self.root/'tools';self.tools.mkdir()
        (self.root/'app').mkdir()
        (self.root/'app/build.gradle').write_text('def productionVersionCode = 231', encoding='utf-8', newline='\n')
        phone=[PHONE,retry.CHOOSER,*set(retry.WINDOW_TESTS.values())]
        diagnostic=[DIAGNOSTIC+'#'+name for name in
            ['queueHandledWhileOffline','crashWhileOffline','hardKillWithoutSdkEnvelopeWhileOffline',
             'previousHardKillReachesDurableFallbackWithOriginalIdentity','nativeAbortWhileOffline',
             'previousNativeAbortIncludesTheActualOsBacktrace','reportsSurviveOfflineRestart',
             'deliverWhenNetworkReturns','workerRetriesTemporaryServerFailureWithoutNetworkChange']]
        self.catalog={}
        for c in phone+[EMU,OTHER,retry.DENIED]+diagnostic:
            self.catalog.setdefault(c.partition('#')[0],set()).add(c)
        self.plan=dict(phone=sorted({c.split('#')[0] for c in phone}),emulator=[EMU.split('#')[0],retry.DENIED.split('#')[0]],
                       diagnostics=[DIAGNOSTIC],areas={})
        retry.write(self.tools/'mobile-test-plan.json',self.plan)
        self.jobs=retry.work_plan(self.plan,self.catalog)
        self.all=set.union(*self.catalog.values())
        self.phone=expand_selectors(self.plan['phone'],self.catalog)
        self.stamp=copy.deepcopy(INPUTS)
        self.stamp['catalog']=retry.digest({k:sorted(v) for k,v in self.catalog.items()})
        for ctx in (patch('mobile_full_retry.recipe',return_value=valid_build_basis()['recipe']),
                    patch('mobile_full_retry.input_stamp',side_effect=lambda root,fp:copy.deepcopy(self.stamp)),
                    patch('mobile_test_support.native_catalog',return_value=self.catalog)):
            ctx.start();self.addCleanup(ctx.stop)
        self.count=0

    def stage(self, pending, bad, parent=None):
        self.count+=1
        folder=self.root/('stage'+str(self.count));folder.mkdir()
        self.stamp['tests']['app/src/androidTest/java/Test.java']=str(self.count)
        fp=self.stamp['fingerprint']='s'+str(self.count)
        runner=SimpleNamespace(output=folder,results=[],assert_build_pair=Mock(),fingerprint=fp)
        checks=dict(CHECKS);devices={}
        for idx,key in enumerate(sorted(pending)):
            job=self.jobs[key];devices[job.role]=DEVICES[job.role]
            for j,case in enumerate(job.cases):
                name=key if job.kind=='window' else ('stakeout-location-denied' if job.kind=='denied' else f'case-{idx}-{j}')
                kill=case.partition('#')[2] in retry.FATAL
                runner.results.append(record(folder,name,job.role,[case],fail=[case] if key in bad else (),fatal=kill))
            if job.kind=='diagnostics':
                host=dict(name=retry.RECEIVER,device=DEVICES['emulator']['serial'],passed=[],skipped=[],failed=False,
                          received_reports=3,host_check=True)
                runner.results.append(host)
                retry.write(folder/(retry.RECEIVER+'.json'),host)
        if not parent:
            f=folder/'test-project-layers.json';retry.write(f,{'project_id':1403})
            checks['test_project']={'id':1403,'snapshot_sha256':retry.sha256(f)}
        result=dict(scope='full',status='failed' if bad else 'passed',runs=runner.results,
                    build_basis=valid_build_basis(fp),source_fingerprint=fp,checks=checks,devices=devices,created_at='fixture')
        validate_basis(result['build_basis'],fp)
        retry.write(folder/('round.json' if parent else 'result.json'),result)
        retry.write(folder/'cleanup.json',dict(settings_restored=True))
        return retry.seal_attempt(runner,self.root,parent,'fixture fix' if parent else '')

    def load(self,ref):return retry.History(self.root,ref,self.plan,self.catalog)

    def check(self,receipt):
        check_publication_receipt(receipt,self.stamp['fingerprint'],self.all,
                                  required_phone=self.phone,required_emulator=self.all-self.phone,root=self.root)

    def test_full_replays_failures_on_each_side_and_both_without_relaxing_the_gate(self):
        for bad in ({PHONE},{EMU},{EMU,PHONE},{'real-window-portrait-compat'},{'chooser-617-2.0-dark-portrait'}):
            ref=self.stage(set(self.jobs),bad)
            first=self.load(ref);self.assertEqual(bad,first.pending)
            with self.assertRaises(ValueError):first.summary()
            final=self.load(self.stage(first.pending,set(),ref)).summary()
            self.check(final)
            self.assertEqual(set(self.jobs),set(final['completion_attempt']))
            self.assertEqual(bad,{k for k,v in final['completion_attempt'].items() if v==1})
            self.assertTrue(final['history'][0]['failed'])
            altered=copy.deepcopy(final);altered['passed_cases'].pop()
            with self.assertRaises(ValueError):self.check(altered)

    def test_two_repairs_preserve_the_previous_success_and_the_failed_history(self):
        a=self.stage(set(self.jobs),{PHONE,EMU})
        b=self.stage({PHONE,EMU},{EMU},a)
        mid=self.load(b)
        self.assertEqual({EMU},mid.pending)
        c=self.stage({EMU},set(),b)
        result=self.load(c).summary()
        self.check(result)
        self.assertEqual(1,result['completion_attempt'][PHONE])
        self.assertEqual(2,result['completion_attempt'][EMU])
        self.assertEqual(3,len(result['history']))
        self.assertEqual(0,result['completion_attempt'][OTHER])

    def test_forged_coverage_missing_logs_and_cleanup_changes_are_rejected(self):
        a=self.stage(set(self.jobs),{EMU})
        b=self.stage({EMU},set(),a)
        result=self.load(b).summary()
        self.check(result)
        original=Path(a['file']).parent
        log=next(original.glob('*.log'));saved=log.read_bytes()
        log.write_bytes(b'changed')
        with self.assertRaisesRegex(ValueError,'logs'):self.check(result)
        log.write_bytes(saved)
        retry.write(original/'cleanup.json',{'settings_restored':False})
        with self.assertRaisesRegex(ValueError,'cleanup'):self.check(result)

    def test_changed_production_or_scope_is_never_a_test_repair(self):
        a=self.stage(set(self.jobs),{EMU})
        self.stamp['protected']='different app'
        b=self.stage({EMU},set(),a)
        with self.assertRaisesRegex(ValueError,'Program'):self.load(b)
        self.stamp['protected']='stable'
        data=self.load(self.stage({EMU},set(),a)).summary()
        data['scope']='related'
        with self.assertRaises(ValueError):self.check(data)

    def test_unrelated_success_cannot_fill_another_slot_or_hide_a_failed_attempt(self):
        a=self.stage(set(self.jobs),{EMU})
        with self.assertRaisesRegex(ValueError,'Unexpected retry'):self.load(self.stage({OTHER},set(),a))
        with self.assertRaisesRegex(ValueError,'same phone'):retry.validate_device('phone',dict(DEVICES['phone'],serial='other'),DEVICES['phone'])
        with self.assertRaises(ValueError):retry.check_cleanup({'forced_stop':True},DEVICES)

    def test_controller_publishes_only_rechecked_missing_method_and_can_verify_again(self):
        (self.root/'build/verification').mkdir(parents=True,exist_ok=True)
        with patch('run_mobile_tests.ROOT',self.root):
            for role,case in [('phone',PHONE),('emulator',OTHER)]:
                first=self.stage(set(self.jobs),{case})
                original=Path(first['file']).parent
                old_log=retry.sha256(original/'result.json')
                self.stamp['tests']['app/src/androidTest/java/Test.java']+='-repaired'
                fp=self.stamp['fingerprint']='repair-'+role
                directory=self.root/('only-'+role)
                directory.mkdir()
                runner=Verification.__new__(Verification)
                runner.output=directory
                runner.args=SimpleNamespace(scope='full',skip_build=False,phone_only=False,
                    test_fix_reason='Synthetic readiness fixture had a scheduling race',
                    retry_failed_from=original)
                runner.fingerprint=fp
                runner.plan=self.plan
                runner.catalog=self.catalog
                runner.required=self.all
                runner.required_phone=self.phone
                runner.devices={}
                runner.checks={};runner.results=[];runner.build_basis=None
                def build():
                    runner.build_basis=valid_build_basis(fp)
                    runner.checks.update({k:True for k in retry.HOST})
                def select():
                    self.assertEqual({role},runner.full_targets)
                    runner.devices[role]=DEVICES[role]
                    setattr(runner,role,DEVICES[role]['serial'])
                def execute(serial,selectors,name,**options):
                    self.assertEqual([case],selectors)
                    self.assertEqual(DEVICES[role]['serial'],serial)
                    row=record(directory,name,role,selectors)
                    runner.results.append(row)
                    return row
                runner.build=build
                runner.select_devices=select
                runner.install=Mock()
                runner.configure_emulator_graphics=Mock()
                runner.assert_build_pair=Mock()
                runner.native=Mock(side_effect=execute)
                runner.restore=lambda:retry.write(directory/'cleanup.json',dict(settings_restored=True))
                runner.run()
                self.assertEqual(old_log,retry.sha256(original/'result.json'))
                runner.native.assert_called_once()
                runner.install.assert_called_once_with(DEVICES[role]['serial'])
                if role=='phone':
                    runner.configure_emulator_graphics.assert_not_called()
                gate=self.root/'build/verification/full-passed.json'
                self.check(retry.read(gate))
                self.assertEqual(retry.read(gate),retry.read(directory/'result.json'))
                self.assertEqual('failed',retry.read(original/'result.json')['status'])

    def test_failed_repair_is_retained_and_never_writes_a_pass(self):
        a=self.stage(set(self.jobs),{EMU})
        b=self.stage({EMU},{EMU},a)
        after=self.load(b)
        self.assertEqual({EMU},after.pending)
        with self.assertRaises(ValueError):after.summary()
        self.assertFalse((self.root/'build/verification/full-passed.json').exists())

    def test_reject_apk_identity_drift_stale_proof_and_missing_profiles(self):
        a=self.stage(set(self.jobs),{PHONE})
        b=self.stage({PHONE},set(),a)
        complete=self.load(b).summary()
        self.check(complete)
        for change in ('clear-window','prior-failure','mix-device','unbound-stress'):
            bad=copy.deepcopy(complete)
            if change=='clear-window':bad['completion_attempt'].pop('real-window-landscape-settings')
            if change=='prior-failure':bad['history'][0]['failed']=[]
            if change=='mix-device':bad['devices']['phone']['serial']='different'
            if change=='unbound-stress':bad['checks']['render_stress']={'entries':[]}
            with self.assertRaises(ValueError):self.check(bad)
        self.stamp['releases']['belka']='different'
        with self.assertRaises(ValueError):self.check(complete)

    def test_unknown_privileges_and_wrong_entry_cannot_select_a_retry(self):
        original=self.stage(set(self.jobs),{EMU})
        prior=Path(original['file']).parent
        for args in ({'scope':'related'},{'scope':'check-publication'},
                     {'skip_build':True},{'phone_only':True},{'test_fix_reason':' '}):
            config={'scope':'full','skip_build':False,'phone_only':False,
                    'retry_failed_from':prior,'test_fix_reason':'fixed fixture'}
            config.update(args)
            with self.assertRaises(ValueError):
                retry.retry_after_test_fix(SimpleNamespace(args=SimpleNamespace(**config)),self.root)
