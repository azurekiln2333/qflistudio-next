/*
 * Shared platform doubles for the OHOS interop host tests.
 *
 * The tests execute the real ArkTS sources (StudioInterop, InteropBridge and
 * the modules they import) after the pinned TypeScript compiler transpiles
 * them to CommonJS. Nothing here touches a device or the network.
 */
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

// Set TYPESCRIPT_PATH to typescript.js if TypeScript is not installed locally.
function loadTypeScript() {
  const homes = [process.env.DEVECO_STUDIO_HOME, process.env.DEVECO_HOME,
    process.env.DEVECO_SDK_HOME && path.dirname(process.env.DEVECO_SDK_HOME),
    'D:/ProgramFiles/Huawei/DevEco Studio', 'C:/Program Files/Huawei/DevEco Studio'].filter(Boolean);
  const candidates = [process.env.TYPESCRIPT_PATH, process.env.QFLI_TYPESCRIPT, 'typescript',
    ...homes.map(home =>
      path.join(home, 'tools/hvigor/hvigor-ohos-plugin/node_modules/typescript/lib/typescript.js'))].filter(Boolean);
  for (const candidate of candidates) {
    try { return require(candidate); } catch (error) {
      if (error.code !== 'MODULE_NOT_FOUND') throw error;
    }
  }
  throw new Error('TypeScript not found. Set TYPESCRIPT_PATH to typescript.js or set DEVECO_STUDIO_HOME.');
}

const ts = loadTypeScript();
const root = path.join(__dirname, '..');
const mainEtc = path.join(root, 'ohos/entry/src/main/ets');
const interopDir = path.join(mainEtc, 'interop');

function resolveModule(fromFile, name) {
  if (!name.startsWith('.')) return name;
  const base = path.join(path.dirname(fromFile), name);
  for (const candidate of [`${base}.ets`, `${base}.ts`, path.join(base, 'index.ets'), path.join(base, 'index.ts')]) {
    if (fs.existsSync(candidate)) return candidate;
  }
  return `${base}.ets`;
}

function createPlatform() {
  const state = { accessSync: () => true, uriPrefix: 'file://' };
  const stubs = new Map();
  stubs.set('@kit.AbilityKit', {
    common: {},
    Want: function Want() {},
    wantConstant: { Flags: { FLAG_AUTH_READ_URI_PERMISSION: 1 } },
  });
  stubs.set('@kit.BasicServicesKit', { BusinessError: function BusinessError() {} });
  stubs.set('@kit.CoreFileKit', {
    fileIo: { accessSync: value => state.accessSync(value) },
    fileUri: { getUriFromPath: value => `${state.uriPrefix}${value}` },
  });
  stubs.set('@ohos/flutter_ohos', {
    FlutterAbility: function FlutterAbility() {},
    FlutterEngine: function FlutterEngine() {},
    FlutterManager: { getInstance: () => ({ getUIAbility: () => undefined }) },
    MethodChannel: function MethodChannel() {},
    MethodCall: function MethodCall() {},
    MethodResult: function MethodResult() {},
    EventChannel: function EventChannel() {},
    EventSink: function EventSink() {},
  });
  return { state, stubs, channels: new Map(), eventChannels: new Map() };
}

/*
 * One isolated module graph. `dependencies[name]` replaces an import for the
 * whole graph; `append(file, tail)` adds test-only lines to a module body so
 * non-exported state stays reachable without changing what the module exports.
 */
function createHost(options = {}) {
  const platform = createPlatform();
  if (options.platform) options.platform(platform);
  // Channel doubles: one registry per host so a test can drive handlers.
  const flutter = platform.stubs.get('@ohos/flutter_ohos');
  const channels = platform.channels;
  const eventChannels = platform.eventChannels;
  class MethodChannel {
    constructor(messenger, name) {
      this.messenger = messenger;
      this.name = name;
      this.calls = [];
      channels.set(name, this);
    }
    setMethodCallHandler(handler) { this.handler = handler; }
  }
  class EventChannel {
    constructor(messenger, name) {
      this.messenger = messenger;
      this.name = name;
      eventChannels.set(name, this);
    }
    setStreamHandler(handler) { this.handler = handler; }
  }
  flutter.MethodChannel = MethodChannel;
  flutter.EventChannel = EventChannel;
  const hooks = Object.assign({}, options.dependencies ?? {});
  const sources = new Map();
  const appends = new Map();
  const cache = new Map();
  const log = { errors: [] };
  const logger = {
    error(message) { log.errors.push(`${message}`); if (options.echo) console.error(message); },
    log(message) { log.errors.push(`${message}`); },
    warn(message) { log.errors.push(`${message}`); },
  };

  function sourceOf(resolved) {
    if (!sources.has(resolved)) sources.set(resolved, fs.readFileSync(resolved, 'utf8'));
    return sources.get(resolved) + (appends.get(resolved) ?? '');
  }

  function load(file) {
    // A Core receiver module is passed as an absolute path; the lookup below
    // resolves relative names against the Studio interop directory only.
    const resolved = path.isAbsolute(file) ? file : path.resolve(interopDir, file);
    if (cache.has(resolved)) return cache.get(resolved).exports;
    const module = { exports: {} };
    // Register before evaluating so import cycles see the same object.
    cache.set(resolved, module);
    const output = ts.transpileModule(sourceOf(resolved), {
      fileName: path.basename(resolved).replace(/\.ets$/, '.ts'),
      compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2020 },
    }).outputText;
    const sandbox = {
      exports: module.exports, module,
      require: name => {
        if (platform.stubs.has(name)) return platform.stubs.get(name);
        if (Object.prototype.hasOwnProperty.call(hooks, name)) return hooks[name];
        const target = resolveModule(resolved, name);
        if (!path.isAbsolute(target)) return require(target);
        if (target.startsWith(path.dirname(interopDir))) return load(path.relative(interopDir, target));
        return load(target);
      },
      console: logger,
      Map, Set, Promise, Array, Object, JSON, Number, Math, Date, RegExp, Error, Uint8Array, String,
      __dirname: path.dirname(resolved),
      __filename: resolved,
    };
    vm.runInNewContext(output, sandbox, { filename: resolved });
    return module.exports;
  }

  function append(file, tail) {
    const resolved = path.resolve(interopDir, file);
    appends.set(resolved, `${appends.get(resolved) ?? ''}${tail}\n`);
    cache.delete(resolved);
  }

  return { load, append, hooks, platform, channels, eventChannels, log, errors: log.errors };
}

// Logical monotonic clock with timers the test drives by hand.
class FakeClock {
  constructor(start = 1000000) { this.nowMs = start; this.timers = []; this.nextId = 1; }
  now() { return this.nowMs; }
  setTimeout(fn, ms) {
    const id = this.nextId++;
    this.timers.push({ id, at: this.nowMs + Math.max(0, Number(ms) || 0), fn });
    return id;
  }
  clearTimeout(id) { this.timers = this.timers.filter(timer => timer.id !== id); }
  advance(ms) {
    const target = this.nowMs + ms;
    for (;;) {
      const due = this.timers.filter(timer => timer.at <= target).sort((a, b) => a.at - b.at || a.id - b.id)[0];
      if (due === undefined) break;
      this.timers = this.timers.filter(timer => timer !== due);
      this.nowMs = due.at;
      due.fn();
    }
    this.nowMs = target;
  }
  get pending() { return this.timers.length; }
}

const SYSTEM = {
  bundle: 'ohos.aafwk.param.callerBundleName',
  uid: 'ohos.aafwk.param.callerUid',
  token: 'ohos.aafwk.param.callerToken',
};

module.exports = { createHost, createPlatform, FakeClock, SYSTEM, root, mainEtc, interopDir };
