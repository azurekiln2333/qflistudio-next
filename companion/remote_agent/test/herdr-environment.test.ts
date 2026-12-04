// All registry/process discovery is injected. These tests never run reg.exe or Herdr.
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { EventEmitter } from 'node:events';
import path from 'node:path';
import { PassThrough } from 'node:stream';
import { describe, it } from 'node:test';

import {
  REGISTRY_KEYS,
  commonInstallDirectories,
  createEnvironmentView,
  createWindowsEnvironmentSnapshot,
  createWindowsRegistryQuery,
  executableSuffixes,
  expandPercent,
  isExecutableFile,
  parseRegQuery,
  resolveExecutableInView,
  splitPath,
  type WindowsRegistryQuery,
} from '../src/agent/herdr-environment.ts';

function registry(values: Record<string, Record<string, string>>): WindowsRegistryQuery {
  return async (key, name) => {
    const fields = Object.entries(values).find(([candidate]) => candidate.toLowerCase() === key.toLowerCase())?.[1];
    return Object.entries(fields ?? {}).find(([candidate]) => candidate.toLowerCase() === name.toLowerCase())?.[1];
  };
}

function view(values: Record<string, string>) {
  return createEnvironmentView((name) => Object.entries(values).find(([key]) => key.toLowerCase() === name.toLowerCase())?.[1]);
}

function fakeProcess(onStart?: (stdout: PassThrough, child: EventEmitter) => void) {
  const calls: unknown[][] = [];
  let kills = 0;
  const child = Object.assign(new EventEmitter(), {
    stdout: new PassThrough(),
    kill: () => { kills += 1; return true; },
    unref: (): void => {},
  });
  const spawnProcess = ((...args: unknown[]) => {
    calls.push(args);
    queueMicrotask(() => onStart?.(child.stdout, child));
    return child;
  }) as unknown as typeof spawn;
  return { calls, child, spawnProcess, kills: () => kills };
}

describe('Herdr registry reader', () => {
  it('parses case-insensitive names, spaces in names, and string types', () => {
    const output = 'HKEY_LOCAL_MACHINE\\Example\r\n    ProgramFilesDir (x86)    REG_EXPAND_SZ    %SystemDrive%\\Program Files (x86)\r\n    pAtH    REG_SZ    C:\\one;C:\\two\r\n';
    assert.equal(parseRegQuery(output, 'ProgramFilesDir (x86)'), '%SystemDrive%\\Program Files (x86)');
    assert.equal(parseRegQuery(output, 'PATH'), 'C:\\one;C:\\two');
  });

  it('keeps empty strings and rejects non-string or unrelated fields', () => {
    assert.equal(parseRegQuery('    Path    REG_SZ\r\n', 'PATH'), '');
    assert.equal(parseRegQuery('    Path    REG_DWORD    0x1\r\n', 'PATH'), undefined);
    assert.equal(parseRegQuery('    OtherPath    REG_SZ    C:\\other\r\n', 'PATH'), undefined);
  });

  it('passes registry keys and field names as literal argv', async () => {
    const calls: string[][] = [];
    const query = createWindowsRegistryQuery({ run: async (argv) => {
      calls.push(argv);
      return { code: 0, stdout: '    Path    REG_EXPAND_SZ    C:\\Tools & More\r\n' };
    } });
    assert.equal(await query(REGISTRY_KEYS.user, 'Path'), 'C:\\Tools & More');
    assert.deepEqual(calls, [['query', REGISTRY_KEYS.user, '/v', 'Path']]);
  });

  it('falls back on command failure, thrown errors and oversized results', async () => {
    assert.equal(await createWindowsRegistryQuery({ run: async () => ({ code: 1, stdout: '    Path    REG_SZ    bad' }) })('key', 'Path'), undefined);
    assert.equal(await createWindowsRegistryQuery({ run: async () => { throw new Error('access denied'); } })('key', 'Path'), undefined);
    assert.equal(await createWindowsRegistryQuery({ maxOutputBytes: 8, run: async () => ({ code: 0, stdout: '    Path    REG_SZ    too large' }) })('key', 'Path'), undefined);
  });

  it('distinguishes missing, empty and unavailable PATH with one bounded key read each', async () => {
    const calls: string[][] = [];
    const query = createWindowsRegistryQuery({ run: async (argv) => {
      calls.push(argv);
      if (argv[1] === 'unavailable') return { code: 1, stdout: '' };
      if (argv[1] === 'missing') return { code: 0, stdout: '    Other    REG_SZ    retained\r\n' };
      return { code: 0, stdout: '    Path    REG_SZ\r\n' };
    } });
    assert.deepEqual(await query.readPath!('missing'), { status: 'missing' });
    assert.deepEqual(await query.readPath!('empty'), { status: 'value', value: '' });
    assert.deepEqual(await query.readPath!('unavailable'), { status: 'unavailable' });
    assert.deepEqual(calls, [['query', 'missing'], ['query', 'empty'], ['query', 'unavailable']]);
  });

  it('uses an absolute reg.exe and shell:false with case-insensitive SystemRoot', async () => {
    const fake = fakeProcess((stdout, child) => {
      stdout.write('    Path    REG_SZ    C:\\live\r\n');
      child.emit('close', 0);
    });
    const query = createWindowsRegistryQuery({ spawnProcess: fake.spawnProcess, inherited: { systemroot: 'D:\\Windows' } });
    assert.equal(await query(REGISTRY_KEYS.user, 'PATH'), 'C:\\live');
    assert.equal(fake.calls[0]?.[0], 'D:\\Windows\\System32\\reg.exe');
    assert.deepEqual(fake.calls[0]?.[1], ['query', REGISTRY_KEYS.user, '/v', 'PATH']);
    assert.deepEqual(fake.calls[0]?.[2], { shell: false, windowsHide: true, stdio: ['ignore', 'pipe', 'ignore'] });
  });

  it('stops oversized stdout even when the child never emits close', async () => {
    const fake = fakeProcess((stdout) => stdout.write(Buffer.alloc(33)));
    const query = createWindowsRegistryQuery({ spawnProcess: fake.spawnProcess, maxOutputBytes: 32 });
    assert.equal(await query('key', 'Path'), undefined);
    assert.equal(fake.kills(), 1);
    assert.equal(fake.child.stdout.destroyed, true);
  });

  it('preserves UTF-8 path characters split across stdout chunks', async () => {
    const expected = 'C:\\工具\\bin';
    const bytes = Buffer.from('    Path    REG_SZ    ' + expected + '\r\n');
    const split = bytes.indexOf(Buffer.from('工')) + 1;
    const fake = fakeProcess((stdout, child) => {
      stdout.write(bytes.subarray(0, split));
      stdout.write(bytes.subarray(split));
      child.emit('close', 0);
    });
    assert.equal(await createWindowsRegistryQuery({ spawnProcess: fake.spawnProcess })('key', 'Path'), expected);
  });

  it('settles on timeout even when killing the child emits no close', async (t) => {
    t.mock.timers.enable({ apis: ['setTimeout'] });
    const fake = fakeProcess();
    const query = createWindowsRegistryQuery({ spawnProcess: fake.spawnProcess, timeoutMs: 20 });
    const pending = query('key', 'Path');
    t.mock.timers.tick(20);
    assert.equal(await pending, undefined);
    assert.equal(fake.kills(), 1);
    assert.equal(fake.child.stdout.destroyed, true);
  });
});

describe('Herdr fresh Windows environment', () => {
  for (const failedScope of ['machine', 'user'] as const) {
    it('preserves the complete inherited PATH when only ' + failedScope + ' is unreadable', async () => {
      const keyReads: string[][] = [];
      const inheritedPath = 'C:\\machine-old;C:\\user-old';
      const query = createWindowsRegistryQuery({ run: async (argv) => {
        if (argv.length !== 2) return { code: 1, stdout: '' };
        keyReads.push(argv);
        if (argv[1] === REGISTRY_KEYS[failedScope]) return { code: 1, stdout: '' };
        return { code: 0, stdout: '    Path    REG_SZ    D:\\fresh-success\r\n' };
      } });
      const snapshot = await createWindowsEnvironmentSnapshot({ inherited: { Path: inheritedPath, PATHEXT: '.EXE' }, query });
      assert.equal(snapshot.path(), inheritedPath);
      assert.equal(snapshot.merged().PATH, inheritedPath);
      assert.equal(snapshot.pathSource(), 'inherited');
      assert.equal(keyReads.filter((argv) => argv[1] === REGISTRY_KEYS.machine).length, 1);
      assert.equal(keyReads.filter((argv) => argv[1] === REGISTRY_KEYS.user).length, 1);
      assert.equal(new Set(keyReads.map((argv) => argv[1])).size, keyReads.length);
      assert.equal(await resolveExecutableInView('herdr', snapshot, {
        platform: 'win32', isExecutable: async (file) => file === 'C:\\machine-old\\herdr.exe',
      }), 'C:\\machine-old\\herdr.exe');
    });
  }

  for (const missingScope of ['machine', 'user'] as const) {
    it('uses fresh PATH when ' + missingScope + ' is readable but has no PATH value', async () => {
      const query = createWindowsRegistryQuery({ run: async (argv) => {
        if (argv.length !== 2) return { code: 1, stdout: '' };
        return argv[1] === REGISTRY_KEYS[missingScope]
          ? { code: 0, stdout: '    Other    REG_SZ    retained\r\n' }
          : { code: 0, stdout: '    Path    REG_SZ    D:\\fresh\r\n' };
      } });
      const snapshot = await createWindowsEnvironmentSnapshot({ inherited: { PATH: 'C:\\stale' }, query });
      assert.equal(snapshot.path(), 'D:\\fresh');
      assert.equal(snapshot.pathSource(), 'registry');
      assert.equal(snapshot.merged().PATH, 'D:\\fresh');
    });
  }

  for (const userState of ['unavailable', 'missing', 'empty'] as const) {
    it('resolves extensions with a user PATHEXT read that is ' + userState, async () => {
      const calls: string[][] = [];
      const query = createWindowsRegistryQuery({ run: async (argv) => {
        calls.push(argv);
        if (argv[1] === REGISTRY_KEYS.user) {
          if (userState === 'unavailable') return { code: 1, stdout: '' };
          return { code: 0, stdout: userState === 'empty' ? '    PATHEXT    REG_SZ\r\n' : '' };
        }
        return { code: 0, stdout: argv[1] === REGISTRY_KEYS.machine
          ? '    Path    REG_SZ    C:\\tools\r\n    PATHEXT    REG_SZ    .EXE;.CMD\r\n'
          : '' };
      } });
      const snapshot = await createWindowsEnvironmentSnapshot({
        inherited: { PATH: 'C:\\tools', PATHEXT: '.CMD;.EXE' }, query,
      });
      const expected = userState === 'unavailable' ? '.CMD;.EXE' : userState === 'missing' ? '.EXE;.CMD' : '';
      assert.equal(snapshot.pathext(), expected);
      assert.equal(snapshot.merged().PATHEXT, expected);
      assert.equal(await resolveExecutableInView('herdr', snapshot, {
        platform: 'win32', isExecutable: async (file) => ['C:\\tools\\herdr.cmd', 'C:\\tools\\herdr.exe'].includes(file),
      }), userState === 'unavailable' ? 'C:\\tools\\herdr.cmd' : 'C:\\tools\\herdr.exe');
      assert.ok(calls.every((argv) => argv.length === 2 && argv[0] === 'query'));
      assert.equal(new Set(calls.map((argv) => argv[1])).size, calls.length);
      assert.ok(calls.length <= 4, 'each registry key is read at most once per snapshot');
    });
  }

  it('combines Machine then User PATH instead of keeping the stale inherited PATH', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { Path: 'C:\\stale', Keep: 'untouched' },
      query: registry({
        [REGISTRY_KEYS.machine]: { pAtH: 'C:\\machine' },
        [REGISTRY_KEYS.user]: { PATH: 'C:\\user' },
      }),
    });
    assert.equal(snapshot.path(), 'C:\\machine;C:\\user');
    assert.equal(snapshot.get('pAtH'), snapshot.path());
    assert.equal(snapshot.pathSource(), 'registry');
    assert.equal(snapshot.merged().Keep, 'untouched');
  });

  it('expands live user, volatile and referenced custom variables', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { LOCALAPPDATA: 'C:\\old-local', USERPROFILE: 'C:\\old-user', TOOLS_ROOT: 'C:\\old-tools' },
      query: registry({
        [REGISTRY_KEYS.machine]: { Path: '%LOCALAPPDATA%\\bin;%TOOLS_ROOT%\\nested;%UNKNOWN%' },
        [REGISTRY_KEYS.user]: { localappdata: 'D:\\new-local', TOOLS_ROOT: '%UserProfile%\\Tools' },
        [REGISTRY_KEYS.volatile]: { UserProfile: 'D:\\new-user' },
      }),
    });
    assert.equal(snapshot.path(), 'D:\\new-local\\bin;D:\\new-user\\Tools\\nested;%UNKNOWN%');
    assert.equal(snapshot.get('TOOLS_ROOT'), 'D:\\new-user\\Tools');
    assert.equal(snapshot.merged().USERPROFILE, 'D:\\new-user');
  });

  it('prefers user values to volatile and machine values outside PATH', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { APPDATA: 'C:\\inherited' },
      query: registry({
        [REGISTRY_KEYS.machine]: { APPDATA: 'C:\\machine' },
        [REGISTRY_KEYS.volatile]: { AppData: 'C:\\volatile' },
        [REGISTRY_KEYS.user]: { appdata: 'C:\\user' },
      }),
    });
    assert.equal(snapshot.get('APPDATA'), 'C:\\user');
  });

  it('falls back per field when registry reads throw or return missing values', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { Path: 'C:\\inherited', PATHEXT: '.EXE', CUSTOM: 'retained', CLOUDTERMINAL_HERDR_PATH: 'C:\\manual\\herdr.exe' },
      query: async (_key, name) => {
        if (name.toLowerCase() === 'pathext') throw new Error('denied');
        return undefined;
      },
    });
    assert.equal(snapshot.path(), 'C:\\inherited');
    assert.equal(snapshot.pathext(), '.EXE');
    assert.equal(snapshot.get('custom'), 'retained');
    assert.equal(snapshot.get('CLOUDTERMINAL_HERDR_PATH'), 'C:\\manual\\herdr.exe');
    assert.equal(snapshot.pathSource(), 'inherited');
  });

  it('refreshes the explicit environment override from the live registry', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { CLOUDTERMINAL_HERDR_PATH: 'C:\\old\\herdr.exe' },
      query: registry({ [REGISTRY_KEYS.user]: { cloudterminal_herdr_path: 'D:\\new\\herdr.exe' } }),
    });
    assert.equal(snapshot.get('CLOUDTERMINAL_HERDR_PATH'), 'D:\\new\\herdr.exe');
  });

  it('emits one environment key for case aliases and keeps the current values', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { PATH: 'old-1', Path: 'old-2', path: 'old-3', PATHEXT: '.OLD', Pathext: '.STALE' },
      query: registry({ [REGISTRY_KEYS.machine]: { Path: 'C:\\current', Pathext: '.EXE;.COM' } }),
    });
    const merged = snapshot.merged();
    assert.deepEqual(Object.keys(merged).filter((name) => name.toLowerCase() === 'path'), ['PATH']);
    assert.deepEqual(Object.keys(merged).filter((name) => name.toLowerCase() === 'pathext'), ['PATHEXT']);
    assert.equal(merged.PATH, 'C:\\current');
    assert.equal(merged.PATHEXT, '.EXE;.COM');
  });

  it('treats an empty registry PATH as a current empty value', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { PATH: 'C:\\old' },
      query: registry({ [REGISTRY_KEYS.user]: { Path: '' } }),
    });
    assert.equal(snapshot.path(), '');
    assert.equal(snapshot.merged().PATH, '');
    assert.equal(snapshot.pathSource(), 'registry');
  });

  it('does not mark inherited PATH as registry-derived because another field exists', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: { PATH: 'C:\\old' },
      query: registry({ [REGISTRY_KEYS.user]: { APPDATA: 'D:\\current' } }),
    });
    assert.equal(snapshot.pathSource(), 'inherited');
    assert.equal(snapshot.get('APPDATA'), 'D:\\current');
  });

  it('re-reads a reused query function for each snapshot', async () => {
    let current = 'C:\\first';
    const query: WindowsRegistryQuery = async (key, name) => key === REGISTRY_KEYS.user && name === 'PATH' ? current : undefined;
    const first = await createWindowsEnvironmentSnapshot({ inherited: {}, query });
    current = 'C:\\second';
    const second = await createWindowsEnvironmentSnapshot({ inherited: {}, query });
    assert.equal(first.path(), 'C:\\first');
    assert.equal(second.path(), 'C:\\second');
  });

  it('shares whole-key reads within a snapshot and refreshes them for the next snapshot', async () => {
    let current = 'C:\\first';
    const calls: string[][] = [];
    const query = createWindowsRegistryQuery({ run: async (argv) => {
      calls.push(argv);
      return { code: 0, stdout: argv[1] === REGISTRY_KEYS.user
        ? '    Path    REG_EXPAND_SZ    %TOOLS_ROOT%\\bin\r\n    TOOLS_ROOT    REG_SZ    ' + current + '\r\n'
        : '' };
    } });
    const first = await createWindowsEnvironmentSnapshot({ inherited: {}, query });
    assert.equal(calls.length, 4);
    assert.equal(new Set(calls.map((argv) => argv[1])).size, 4);
    current = 'C:\\second';
    const second = await createWindowsEnvironmentSnapshot({ inherited: {}, query });
    assert.equal(first.path(), 'C:\\first\\bin');
    assert.equal(first.get('TOOLS_ROOT'), 'C:\\first');
    assert.equal(second.path(), 'C:\\second\\bin');
    assert.equal(second.get('TOOLS_ROOT'), 'C:\\second');
    assert.equal(calls.length, 8);
    assert.equal(calls.filter((argv) => argv[1] === REGISTRY_KEYS.user).length, 2);
  });

  it('bounds cycles and preserves unknown expansion references', async () => {
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: {},
      query: registry({ [REGISTRY_KEYS.user]: { Path: '%A%;%MISSING%', A: '%B%', B: '%A%' } }),
    });
    assert.match(snapshot.path()!, /%[AB]%;%MISSING%/);
    assert.ok(snapshot.path()!.length < 100);
    assert.equal(expandPercent('%A%', () => '%A%'), '%A%');
    assert.ok(expandPercent('%A%', () => '%A%%A%').length <= 65_536);
    assert.equal(expandPercent('%A%%A%', () => 'x'.repeat(40_000)), '%A%%A%');
  });

  it('uses one overall deadline when every injected registry read stalls', async (t) => {
    t.mock.timers.enable({ apis: ['setTimeout', 'Date'], now: 0 });
    let queries = 0;
    const pending = createWindowsEnvironmentSnapshot({
      inherited: { PATH: 'C:\\fallback', PATHEXT: '.EXE' },
      timeoutMs: 50,
      query: async () => { queries += 1; return new Promise<string | undefined>(() => {}); },
    });
    await Promise.resolve();
    t.mock.timers.tick(50);
    const snapshot = await pending;
    assert.equal(snapshot.path(), 'C:\\fallback');
    assert.equal(snapshot.pathext(), '.EXE');
    assert.ok(queries <= 10, 'expired lookups must not start another registry process');
  });

  it('bounds registry queries when PATH references many distinct variables', async () => {
    let queries = 0;
    const references = Array.from({ length: 200 }, (_, index) => '%VALUE_' + index + '%').join(';');
    const snapshot = await createWindowsEnvironmentSnapshot({
      inherited: {},
      query: async (key, name) => {
        queries += 1;
        if (key === REGISTRY_KEYS.user && name === 'PATH') return references;
        return undefined;
      },
    });
    assert.equal(snapshot.path(), references);
    assert.ok(queries <= 96);
  });

  it('preserves case-sensitive Unix environment fields in inherited views', () => {
    const inherited = { PATH: '/usr/bin', Path: '/separate', CUSTOM: 'kept' };
    const snapshot = createEnvironmentView((name) => inherited[name as keyof typeof inherited], { inherited, caseSensitive: true });
    assert.deepEqual(snapshot.merged(), inherited);
  });
});

describe('Herdr executable lookup', () => {
  it('prefers the current PATH even while an older common installation still exists', async () => {
    const seen: string[] = [];
    const current = 'D:\\new\\herdr.exe';
    const previous = 'C:\\old\\herdr.exe';
    assert.equal(await resolveExecutableInView('herdr', view({ PATH: 'D:\\new', PATHEXT: '.EXE' }), {
      platform: 'win32', commonDirectories: ['C:\\old'],
      isExecutable: async (file) => { seen.push(file); return file === current || file === previous; },
    }), current);
    assert.deepEqual(seen, [current]);
  });

  it('keeps common installations as a fallback when PATH has no executable', async () => {
    const previous = 'C:\\old\\herdr.exe';
    assert.equal(await resolveExecutableInView('herdr', view({ PATH: 'D:\\missing', PATHEXT: '.EXE' }), {
      platform: 'win32', commonDirectories: ['C:\\old'], isExecutable: async (file) => file === previous,
    }), previous);
  });

  it('honors PATHEXT order, quoted PATH entries, and the first matching directory', async () => {
    const seen: string[] = [];
    const binary = await resolveExecutableInView('herdr', view({ PATH: '"C:\\Tools & More";D:\\second', PATHEXT: '.CMD;.EXE' }), {
      platform: 'win32',
      isExecutable: async (file) => { seen.push(file); return file === 'C:\\Tools & More\\herdr.cmd'; },
    });
    assert.equal(binary, 'C:\\Tools & More\\herdr.cmd');
    assert.deepEqual(seen, ['C:\\Tools & More\\herdr.cmd']);
  });

  it('continues past absent candidates and never returns an unresolved bare name', async () => {
    const seen: string[] = [];
    const options = { platform: 'win32' as const, isExecutable: async (file: string) => { seen.push(file); return file === 'D:\\second\\herdr.exe'; } };
    assert.equal(await resolveExecutableInView('herdr', view({ PATH: 'C:\\first;D:\\second', PATHEXT: '.EXE' }), options), 'D:\\second\\herdr.exe');
    assert.deepEqual(seen, ['C:\\first\\herdr.exe', 'D:\\second\\herdr.exe']);
    assert.equal(await resolveExecutableInView('herdr', view({ PATH: '' }), { platform: 'win32', isExecutable: async () => false }), undefined);
  });

  it('does not append another extension to a name that already has one', async () => {
    const seen: string[] = [];
    assert.equal(await resolveExecutableInView('herdr.exe', view({ PATH: 'C:\\bin', PATHEXT: '.COM;.EXE' }), {
      platform: 'win32', isExecutable: async (file) => { seen.push(file); return true; },
    }), 'C:\\bin\\herdr.exe');
    assert.deepEqual(seen, ['C:\\bin\\herdr.exe']);
  });

  it('uses Unix PATH separators and no Windows suffixes', async () => {
    const seen: string[] = [];
    assert.equal(await resolveExecutableInView('herdr', view({ PATH: '/first:/second', PATHEXT: '.EXE' }), {
      platform: 'linux', isExecutable: async (file) => { seen.push(file); return file === '/second/herdr'; },
    }), '/second/herdr');
    assert.deepEqual(seen, ['/first/herdr', '/second/herdr']);
  });

  it('keeps ordered, unique suffixes and removes empty PATH entries', () => {
    assert.deepEqual(executableSuffixes(' .CMD ;EXE;.cmd;;.COM '), ['.cmd', '.exe', '.com']);
    assert.deepEqual(executableSuffixes(''), ['.exe']);
    assert.deepEqual(splitPath(' ;"C:\\Tools & More";;D:\\bin; ', 'win32'), ['C:\\Tools & More', 'D:\\bin']);
    assert.deepEqual(splitPath(':/first::/second:', 'linux'), ['/first', '/second']);
  });

  it('builds install fallbacks from the injected current environment', () => {
    const directories = commonInstallDirectories('herdr', view({ ProgramFiles: 'D:\\Apps', 'ProgramFiles(x86)': 'D:\\Apps32', LOCALAPPDATA: 'E:\\Local' }), { platform: 'win32' });
    assert.ok(directories.includes('D:\\Apps\\herdr'));
    assert.ok(directories.includes('D:\\Apps32\\herdr'));
    assert.ok(directories.includes('E:\\Local\\Microsoft\\WindowsApps'));
    assert.ok(commonInstallDirectories('herdr', view({}), { platform: 'linux', home: () => '/injected-home' }).includes('/injected-home/.cargo/bin'));
  });

  it('requires an actual file instead of accepting an existing directory', async () => {
    assert.equal(await isExecutableFile(path.dirname(process.execPath)), false);
    assert.equal(await isExecutableFile(process.execPath), true);
    assert.equal(await isExecutableFile(path.join(process.execPath, 'missing-herdr')), false);
  });
});
