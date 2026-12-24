// Fresh environment snapshots for Herdr discovery and shell-free launches.
// Windows combines Machine then User PATH and expands live registry values.
// A snapshot is never reused for a later launch.

import { spawn } from 'node:child_process';
import { constants } from 'node:fs';
import { access, readdir, stat } from 'node:fs/promises';
import { homedir } from 'node:os';
import path from 'node:path';

export type HerdrEnvironmentView = {
  get(name: string): string | undefined;
  path(): string | undefined;
  pathext(): string | undefined;
  merged(): Record<string, string>;
  pathSource(): HerdrPathSource;
};

export type HerdrPathSource = 'registry' | 'inherited';
export type EnvironmentReader = (name: string) => string | undefined;
export type WindowsRegistryRead =
  | { status: 'value'; value: string }
  | { status: 'missing' }
  | { status: 'unavailable' };
export type WindowsRegistryKeyRead =
  | { status: 'available'; stdout: string }
  | { status: 'unavailable' };
export type WindowsRegistryQuery = ((key: string, value: string) => Promise<string | undefined>) & {
  /** Snapshots share a bounded key read across fields without caching later reads. */
  readKey?: (key: string) => Promise<WindowsRegistryKeyRead>;
  /** A readable key without PATH differs from a failed key read. */
  readPath?: (key: string) => Promise<WindowsRegistryRead>;
};

export const REGISTRY_KEYS = {
  machine: 'HKLM\\SYSTEM\\CurrentControlSet\\Control\\Session Manager\\Environment',
  user: 'HKCU\\Environment',
  volatile: 'HKCU\\Volatile Environment',
} as const;

const ENVIRONMENT_FIELDS = [
  'PATH', 'PATHEXT', 'ProgramFiles', 'ProgramFiles(x86)', 'LOCALAPPDATA',
  'APPDATA', 'USERPROFILE', 'SystemRoot', 'CLOUDTERMINAL_HERDR_PATH',
] as const;
const MAX_ENVIRONMENT_VALUE_LENGTH = 65_536;
const MAX_EXPANSION_DEPTH = 8;
const MAX_REGISTRY_QUERIES = 96;
const REGISTRY_TIMEOUT_MS = 2_000;
const SNAPSHOT_TIMEOUT_MS = 5_000;
const MAX_REGISTRY_OUTPUT_BYTES = 256 * 1024;

const FIXED_LOCATIONS: Record<string, ReadonlyArray<readonly [string, string]>> = {
  programfiles: [
    ['HKLM\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion', 'ProgramFilesDir'],
    [REGISTRY_KEYS.machine, 'ProgramFiles'],
  ],
  'programfiles(x86)': [
    ['HKLM\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion', 'ProgramFilesDir (x86)'],
    [REGISTRY_KEYS.machine, 'ProgramFiles(x86)'],
  ],
};

type RegistryRunOptions = {
  spawnProcess?: typeof spawn;
  inherited?: Record<string, string>;
  timeoutMs?: number;
  maxOutputBytes?: number;
};

/** Query strings through an absolute reg.exe path, an argv array and no shell. */
export function createWindowsRegistryQuery(options: RegistryRunOptions & {
  run?: (argv: string[]) => Promise<{ code: number; stdout: string }>;
} = {}): WindowsRegistryQuery {
  const run = options.run ?? ((argv) => defaultRun(argv, options));
  const read = async (argv: string[]): Promise<WindowsRegistryKeyRead> => {
    try {
      const result = await run(argv);
      if (result.code !== 0 || Buffer.byteLength(result.stdout, 'utf8') > (options.maxOutputBytes ?? MAX_REGISTRY_OUTPUT_BYTES)) return { status: 'unavailable' };
      return { status: 'available', stdout: result.stdout };
    } catch {
      return { status: 'unavailable' };
    }
  };
  const query: WindowsRegistryQuery = async (key, name) => {
    const result = registryField(await read(['query', key, '/v', name]), name);
    return result.status === 'value' ? result.value : undefined;
  };
  // reg.exe uses the same failure exit for missing values and unreadable keys.
  // Read each scope once as a whole key to distinguish these outcomes
  // without localized error parsing or an extra per-value process.
  query.readKey = (key) => read(['query', key]);
  query.readPath = async (key) => registryField(await read(['query', key]), 'PATH');
  return query;
}

function registryField(result: WindowsRegistryKeyRead, name: string): WindowsRegistryRead {
  if (result.status === 'unavailable') return result;
  const value = parseRegQuery(result.stdout, name);
  return value === undefined ? { status: 'missing' } : { status: 'value', value };
}

function defaultRun(argv: string[], options: RegistryRunOptions): Promise<{ code: number; stdout: string }> {
  return new Promise((resolve) => {
    const root = inheritedLookup(options.inherited ?? processEnvironment(), 'SystemRoot') ?? 'C:\\Windows';
    const windows = path.win32.isAbsolute(root) ? root : 'C:\\Windows';
    let child: ReturnType<typeof spawn>;
    try {
      child = (options.spawnProcess ?? spawn)(path.win32.join(windows, 'System32', 'reg.exe'), argv, {
        shell: false,
        windowsHide: true,
        stdio: ['ignore', 'pipe', 'ignore'],
      });
    } catch {
      resolve({ code: -1, stdout: '' });
      return;
    }
    const chunks: Buffer[] = [];
    let bytes = 0;
    let settled = false;
    const finish = (code: number): void => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      resolve({ code, stdout: code === 0 ? Buffer.concat(chunks).toString('utf8') : '' });
    };
    const stop = (): void => {
      finish(-1);
      try { child.kill(); } catch { /* The child may have already exited. */ }
      child.stdout?.destroy();
      child.unref();
    };
    const timer = setTimeout(stop, options.timeoutMs ?? REGISTRY_TIMEOUT_MS);
    child.stdout?.on('data', (chunk: Buffer) => {
      if (settled) return;
      bytes += chunk.length;
      if (bytes > (options.maxOutputBytes ?? MAX_REGISTRY_OUTPUT_BYTES)) {
        stop();
        return;
      }
      chunks.push(Buffer.from(chunk));
    });
    child.on('error', () => finish(-1));
    child.on('close', (code) => finish(code ?? -1));
  });
}

/** Value names can contain spaces; match the registry type token instead. */
export function parseRegQuery(stdout: string, value: string): string | undefined {
  const wanted = value.toLowerCase();
  for (const line of stdout.split(/\r?\n/)) {
    const match = /^\s{2,}(\S(?:.*?\S)?)\s+(REG_[A-Z_]+)(?:\s+(.*))?$/.exec(line);
    if (!match || match[1]!.toLowerCase() !== wanted) continue;
    if (!['REG_SZ', 'REG_EXPAND_SZ'].includes(match[2]!)) continue;
    return match[3] ?? '';
  }
  return undefined;
}

/** Memoization is scoped to this immutable snapshot, never to later discovery. */
export function createEnvironmentView(
  reader: EnvironmentReader,
  options: {
    pathSource?: HerdrPathSource;
    inherited?: Record<string, string>;
    names?: readonly string[];
    caseSensitive?: boolean;
  } = {},
): HerdrEnvironmentView {
  const inherited = { ...options.inherited };
  const normalize = options.caseSensitive ? (name: string) => name : (name: string) => name.toLowerCase();
  const cache = new Map<string, { name: string; value: string | undefined }>();
  const read = (name: string): string | undefined => {
    const key = normalize(name);
    if (!cache.has(key)) {
      let value: string | undefined;
      try { value = reader(name); } catch { /* Fall back to this snapshot's inherited field. */ }
      value ??= options.caseSensitive ? inherited[name] : inheritedLookup(inherited, name);
      cache.set(key, { name, value });
    }
    return cache.get(key)?.value;
  };
  return {
    get: read,
    path: () => read('PATH'),
    pathext: () => read('PATHEXT'),
    merged: () => {
      const values = new Map<string, { name: string; value: string }>();
      for (const [name, value] of Object.entries(inherited)) values.set(normalize(name), { name, value });
      for (const name of [...ENVIRONMENT_FIELDS, ...(options.names ?? [])]) read(name);
      for (const [key, field] of cache) {
        if (field.value !== undefined) values.set(key, { name: field.name, value: field.value });
      }
      return Object.fromEntries([...values.values()].map(({ name, value }) => [name, value]));
    },
    pathSource: () => options.pathSource ?? 'inherited',
  };
}

/** Read current fields in parallel under one overall deadline and query bound. */
export async function createWindowsEnvironmentSnapshot(options: {
  query: WindowsRegistryQuery;
  inherited?: Record<string, string>;
  timeoutMs?: number;
}): Promise<HerdrEnvironmentView> {
  const inherited = { ...(options.inherited ?? processEnvironment()) };
  const deadline = Date.now() + (options.timeoutMs ?? SNAPSHOT_TIMEOUT_MS);
  let queryCount = 0;
  const queries = new Map<string, Promise<WindowsRegistryRead>>();
  const keyReads = new Map<string, Promise<WindowsRegistryKeyRead>>();
  const read = <T>(operation: () => Promise<T>): Promise<T | { status: 'unavailable' }> => {
    if (queryCount >= MAX_REGISTRY_QUERIES || Date.now() >= deadline) return Promise.resolve({ status: 'unavailable' });
    queryCount += 1;
    return new Promise((resolve) => {
      const timer = setTimeout(() => resolve({ status: 'unavailable' }), Math.max(0, deadline - Date.now()));
      Promise.resolve().then(operation).then((result) => {
        clearTimeout(timer);
        resolve(result);
      }, () => {
        clearTimeout(timer);
        resolve({ status: 'unavailable' });
      });
    });
  };
  const query = (key: string, name: string): Promise<WindowsRegistryRead> => {
    const id = key.toLowerCase() + '\0' + name.toLowerCase();
    const cached = queries.get(id);
    if (cached) return cached;
    let pending: Promise<WindowsRegistryRead>;
    const readKey = options.query.readKey;
    if (readKey) {
      const keyId = key.toLowerCase();
      let keyRead = keyReads.get(keyId);
      if (!keyRead) {
        keyRead = read(() => readKey(key));
        keyReads.set(keyId, keyRead);
      }
      pending = keyRead.then((result) => registryField(result, name));
    } else {
      pending = read(async (): Promise<WindowsRegistryRead> => {
        if (name.toLowerCase() === 'path' && options.query.readPath) return options.query.readPath(key);
        const value = await options.query(key, name);
        return value === undefined ? { status: 'missing' } : { status: 'value', value };
      });
    }
    pending = pending.then((result) => result.status === 'value' && result.value.length > MAX_ENVIRONMENT_VALUE_LENGTH ? { status: 'unavailable' } : result);
    queries.set(id, pending);
    return pending;
  };
  const raw = new Map<string, { name: string; value: string | undefined }>();
  const locate = async (name: string): Promise<void> => {
    const locations: ReadonlyArray<readonly [string, string]> = FIXED_LOCATIONS[name.toLowerCase()] ?? [
      [REGISTRY_KEYS.user, name],
      [REGISTRY_KEYS.volatile, name],
      [REGISTRY_KEYS.machine, name],
    ];
    for (const [key, field] of locations) {
      const result = await query(key, field);
      if (result.status === 'value') {
        raw.set(name.toLowerCase(), { name, value: result.value });
        return;
      }
      if (result.status === 'unavailable') break;
    }
    raw.set(name.toLowerCase(), { name, value: inheritedLookup(inherited, name) });
  };
  const fields = Promise.all(ENVIRONMENT_FIELDS.filter((name) => name !== 'PATH').map(locate));
  const [machineRead, userRead] = await Promise.all([
    query(REGISTRY_KEYS.machine, 'PATH'),
    query(REGISTRY_KEYS.user, 'PATH'),
  ]);
  await fields;
  const machinePath = machineRead.status === 'value' ? machineRead.value : undefined;
  const userPath = userRead.status === 'value' ? userRead.value : undefined;
  const inheritedPath = inheritedLookup(inherited, 'PATH');
  // An inherited PATH is already combined. It cannot be separated reliably
  // into Machine/User portions when just one fresh scope is unavailable.
  const useInheritedPath = inheritedPath !== undefined && (machineRead.status === 'unavailable' || userRead.status === 'unavailable');
  const hasRegistryPath = !useInheritedPath && (machinePath !== undefined || userPath !== undefined);
  raw.set('path', { name: 'PATH', value: hasRegistryPath ? [machinePath, userPath].filter((value) => value !== undefined && value !== '').join(';') : inheritedPath });

  // Refresh variables referenced by registry strings too, instead of expanding
  // e.g. a new %LOCALAPPDATA% against Explorer's old environment block.
  for (let depth = 0; depth < MAX_EXPANSION_DEPTH; depth += 1) {
    const names = new Map<string, string>();
    for (const { value } of raw.values()) {
      for (const match of value?.matchAll(/%([^%]+)%/g) ?? []) {
        const name = match[1]!;
        if (!raw.has(name.toLowerCase()) && names.size < MAX_REGISTRY_QUERIES) names.set(name.toLowerCase(), name);
      }
    }
    if (names.size === 0 || queryCount >= MAX_REGISTRY_QUERIES || Date.now() >= deadline) break;
    await Promise.all([...names.values()].map(locate));
  }
  const expand = (value: string, seen: Set<string>, currentPath?: string): string => {
    if (seen.size >= MAX_EXPANSION_DEPTH) return value;
    return replacePercentBounded(value, (whole, name) => {
      const key = name.toLowerCase();
      if (key === 'path') return currentPath ?? inheritedLookup(inherited, 'PATH') ?? whole;
      if (seen.has(key)) return whole;
      const field = raw.get(key)?.value ?? inheritedLookup(inherited, name);
      return field === undefined ? whole : expand(field, new Set([...seen, key]), currentPath);
    });
  };
  const expanded = new Map<string, string | undefined>();
  for (const [key, { value }] of raw) {
    expanded.set(key, value === undefined ? undefined : expand(value, new Set([key])));
  }
  if (hasRegistryPath) {
    const machine = machinePath === undefined ? undefined : expand(machinePath, new Set(['path']));
    const user = userPath === undefined ? undefined : expand(userPath, new Set(['path']), machine);
    expanded.set('path', [machine, user].filter((value) => value !== undefined && value !== '').join(';'));
  }
  return createEnvironmentView((name) => expanded.get(name.toLowerCase()), {
    inherited,
    names: [...raw.values()].map(({ name }) => name),
    pathSource: hasRegistryPath ? 'registry' : 'inherited',
  });
}

function inheritedLookup(inherited: Record<string, string>, name: string): string | undefined {
  const wanted = name.toLowerCase();
  for (const [key, value] of Object.entries(inherited)) if (key.toLowerCase() === wanted) return value;
  return undefined;
}

function processEnvironment(): Record<string, string> {
  return Object.fromEntries(Object.entries(process.env).filter((entry): entry is [string, string] => entry[1] !== undefined));
}

/** Unknown references remain literal; cycles and amplification stay bounded. */
export function expandPercent(value: string, resolve: (name: string) => string | undefined): string {
  let expanded = value;
  for (let pass = 0; pass < MAX_EXPANSION_DEPTH; pass += 1) {
    const next = replacePercentBounded(expanded, (whole, name) => resolve(name) ?? whole);
    if (next === expanded || next.length > MAX_ENVIRONMENT_VALUE_LENGTH) break;
    expanded = next;
  }
  return expanded;
}

function replacePercentBounded(value: string, resolve: (whole: string, name: string) => string): string {
  let result = '';
  let offset = 0;
  for (const match of value.matchAll(/%([^%]+)%/g)) {
    const piece = value.slice(offset, match.index) + resolve(match[0], match[1]!);
    if (result.length + piece.length > MAX_ENVIRONMENT_VALUE_LENGTH) return value;
    result += piece;
    offset = match.index + match[0].length;
  }
  const tail = value.slice(offset);
  return result.length + tail.length <= MAX_ENVIRONMENT_VALUE_LENGTH ? result + tail : value;
}

/** Lookup produces a verified path; no unresolved bare command is returned. */
export async function resolveExecutableInView(
  name: string,
  view: HerdrEnvironmentView,
  options: { platform?: NodeJS.Platform; commonDirectories?: string[]; isExecutable?: (file: string) => Promise<boolean> } = {},
): Promise<string | undefined> {
  const platform = options.platform ?? process.platform;
  const targetPath = platform === 'win32' ? path.win32 : path.posix;
  const isExecutable = options.isExecutable ?? ((file) => isExecutableFile(file, platform));
  const suffixes = platform === 'win32' ? executableSuffixes(view.pathext()) : [''];
  const hasSuffix = suffixes.some((suffix) => suffix && name.toLowerCase().endsWith(suffix));
  const names = hasSuffix ? [name] : suffixes.map((suffix) => name + suffix);
  for (const directory of [...splitPath(view.path(), platform), ...(options.commonDirectories ?? [])]) {
    for (const candidate of names) {
      const file = targetPath.resolve(directory, candidate);
      if (await isExecutable(file)) return file;
    }
  }
  return undefined;
}

/** Preserve PATHEXT order during discovery, including unsupported shell shims. */
export function executableSuffixes(pathext: string | undefined): string[] {
  const suffixes: string[] = [];
  for (const entry of (pathext ?? '.COM;.EXE;.BAT;.CMD').split(';')) {
    const trimmed = entry.trim();
    if (!trimmed) continue;
    const suffix = trimmed.startsWith('.') ? trimmed.toLowerCase() : '.' + trimmed.toLowerCase();
    if (!suffixes.includes(suffix)) suffixes.push(suffix);
  }
  return suffixes.length ? suffixes : ['.exe'];
}

export function splitPath(value: string | undefined, platform: NodeJS.Platform = process.platform): string[] {
  if (!value) return [];
  return value.split(platform === 'win32' ? ';' : ':')
    .map((entry) => entry.trim().replace(/^"(.*)"$/, '$1'))
    .filter((entry) => entry.length > 0);
}

export async function isExecutableFile(file: string, platform: NodeJS.Platform = process.platform): Promise<boolean> {
  try {
    if (!(await stat(file)).isFile()) return false;
    await access(file, platform === 'win32' ? constants.F_OK : constants.X_OK);
    return true;
  } catch {
    return false;
  }
}

export function commonInstallDirectories(
  name: string,
  view: HerdrEnvironmentView,
  options: { platform?: NodeJS.Platform; home?: () => string } = {},
): string[] {
  const platform = options.platform ?? process.platform;
  const join = platform === 'win32' ? path.win32.join : path.posix.join;
  if (platform !== 'win32') {
    const home = (options.home ?? homedir)();
    return ['/usr/local/bin', '/usr/bin', '/opt/homebrew/bin', join(home, '.local', 'bin'), join(home, '.cargo', 'bin')];
  }
  const directories: string[] = [];
  for (const base of [view.get('ProgramFiles'), view.get('ProgramFiles(x86)'), view.get('LOCALAPPDATA')]) {
    if (base) directories.push(base, join(base, name), join(base, 'Programs'));
  }
  const localAppData = view.get('LOCALAPPDATA');
  if (localAppData) directories.push(join(localAppData, 'Microsoft', 'WindowsApps'));
  return directories;
}

export async function listVersionedInstalls(base: string, prefix: string): Promise<string[]> {
  try {
    const entries = await readdir(base, { withFileTypes: true });
    return entries.filter((entry) => entry.isDirectory() && entry.name.toLowerCase().startsWith(prefix.toLowerCase()))
      .map((entry) => path.join(base, entry.name));
  } catch {
    return [];
  }
}
