/*
 * Contract tests for the Studio side of OHOS qfli-interop/1 routing
 * (cross-app toolchains, S4 item 9). They execute the real ArkTS sources on
 * the host with platform doubles and mirror design.md sections 11.1-11.3.
 *
 * Coverage map:
 *   - receiver allowlist derived from the Core catalogue (11 targets)
 *   - probe language from the channel argument, languages backfilled
 *   - callback authentication: system-injected bundle/UID/token, session token,
 *     generation, receiverVersion binding, strictly increasing seq
 *   - readiness queue: authenticated only, one pending per receiver, busy,
 *     queue wait consumes the original deadline, dispatch exactly once
 *   - foreground deadline: starts before URI copy, timeout + 3 s grace,
 *     timeout reports and requests cancellation
 *   - terminal mailbox: one terminal per session until Dart listens
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { createHost, FakeClock, SYSTEM, mainEtc, interopDir } = require('./ohos-interop-host.cjs');

const CATALOG = JSON.parse(fs.readFileSync(path.join(interopDir, 'toolchain_catalog.generated.json'), 'utf8'));
const STUDIO = 'com.azurekiln.qflistudio';
const JAVA = 'com.azurekiln.qfli.java';
const PYTHON = 'com.azurekiln.qfli.pyflow';
const BRIDGE_ACTION = 'action.system.qfli.interop.event';
const SESSION_ID = 'a'.repeat(32);
const SESSION_TOKEN = 'b'.repeat(64);
const RECEIVER_UID = 10001;
const RECEIVER_TOKEN = 7;
const RECEIVER_VERSION = '5';

// --- helpers ---------------------------------------------------------------

async function flush(rounds = 80) { for (let i = 0; i < rounds; i++) await Promise.resolve(); }

function invoke(channel, method, argument = {}) {
  const replies = [];
  channel.handler.onMethodCall({ method, argument: key => argument[key] }, {
    success: value => replies.push({ kind: 'success', value }),
    error: (code, message, details) => replies.push({ kind: 'error', code, message, details }),
    notImplemented: () => replies.push({ kind: 'notImplemented' }),
  });
  return replies;
}

function callbackWant(id) {
  const parameters = new Map(Object.entries({
    [SYSTEM.bundle]: id.receiverBundle ?? JAVA,
    [SYSTEM.uid]: id.receiverUid ?? RECEIVER_UID,
    [SYSTEM.token]: id.receiverToken ?? RECEIVER_TOKEN,
    protocol: 'qfli-interop/1',
    extensionRevision: '1',
    sessionId: id.sessionId ?? SESSION_ID,
    sessionToken: id.sessionToken ?? SESSION_TOKEN,
    generation: id.generation ?? 1,
    seq: String(id.seq ?? 1),
    event: id.event ?? 'stdout',
    text: id.text ?? '',
    exitCode: id.exitCode === undefined ? '0' : String(id.exitCode),
    receiverVersion: id.receiverVersion ?? RECEIVER_VERSION,
    receiverBundle: id.receiverBundle ?? JAVA,
    receiverUid: id.receiverUid ?? RECEIVER_UID,
    receiverToken: id.receiverToken ?? RECEIVER_TOKEN,
  }));
  if (id.languages !== undefined) parameters.set('languages', id.languages);
  return {
    bundleName: id.bundleName ?? STUDIO,
    abilityName: id.abilityName ?? 'InteropBridgeAbility',
    action: id.action ?? BRIDGE_ACTION,
    parameters,
  };
}

function delivered(sink) {
  return sink.calls.map(value => (value instanceof Map ? Object.fromEntries(value) : value));
}

function makeRequest(overrides = {}) {
  return Object.assign({
    sessionId: SESSION_ID,
    sessionToken: SESSION_TOKEN,
    generation: 1,
    bundleName: JAVA,
    expectedReceiverBundle: JAVA,
    language: 'java',
    entry: 'Main.java',
    action: 'run',
    stdin: '',
    timeoutMs: '5000',
    bridgeAction: BRIDGE_ACTION,
    zipPath: '/data/cache/qfli_interop/out/session.zip',
    files: JSON.stringify([{ path: 'Main.java', content: 'class Main{}' }]),
    filesDigest: 'e'.repeat(64),
  }, overrides);
}

function startHarness(options = {}) {
  const clock = options.clock ?? new FakeClock(100000);
  const host = createHost({
    platform(platform) {
      if (options.accessFailed) platform.state.accessSync = () => false;
    },
  });
  const studio = host.load('StudioInterop.ets');
  const startAbilityCalls = [];
  const context = {
    startAbility(want) {
      startAbilityCalls.push(want);
      if (options.startAbility) return options.startAbility(want, startAbilityCalls.length);
      return Promise.resolve();
    },
  };
  const engine = { dartExecutor: { getBinaryMessenger: () => ({}) } };
  studio.setInteropClock({
    now: () => clock.now(),
    setTimeout: (fn, ms) => clock.setTimeout(fn, ms),
    clearTimeout: id => clock.clearTimeout(id),
  });
  studio.configureInteropChannels(engine, context);
  const channel = host.channels.get('qfli_interop/bridge');
  const eventChannel = host.eventChannels.get('qfli_interop/bridge/events');
  const sink = { calls: [], success(value) { this.calls.push(value); } };
  return { host, studio, clock, context, channel, eventChannel, sink, startAbilityCalls };
}

// Starts one run and waits for the start reply. The event listener is attached
// only when `listen` is true, so a test can exercise the terminal mailbox.
async function startRun(h, overrides = {}, listen = true) {
  const replies = invoke(h.channel, 'start', { bundleName: overrides.bundleName ?? JAVA, parameters: makeRequest(overrides) });
  await flush();
  assert.equal(replies.length, 1, 'start must complete exactly once');
  assert.equal(replies[0].kind, 'success', `${replies[0].code} ${replies[0].message}`);
  if (listen) h.eventChannel.handler.onListen({}, h.sink);
  return replies[0];
}

function callback(studio, patch = {}) {
  return studio.acceptBridgeCallback(callbackWant(patch));
}

// --- catalogue and receiver allowlist ---------------------------------------

test('receiver allowlist is derived from the Core catalogue with all eleven receivers', () => {
  const h = startHarness();
  const bundles = (CATALOG.targets ?? CATALOG.products ?? []).map(item => item.bundleName ?? item.ohosBundleName).sort();
  const expected = [
    'com.azurekiln.qfli.cpp', 'com.azurekiln.qfli.dart', 'com.azurekiln.qfli.go', 'com.azurekiln.qfli.java',
    'com.azurekiln.qfli.json', 'com.azurekiln.qfli.script', 'com.azurekiln.qfli.note', 'com.azurekiln.qfli.pyflow',
    'com.azurekiln.qfli.rust', 'com.azurekiln.qfli.sql', 'com.azurekiln.qfli.web',
  ].sort();
  assert.deepEqual(bundles.map(String), expected);
  assert.deepEqual(Array.from(h.studio.ALLOWED_RECEIVERS).sort(), expected);
  for (const bundle of expected) assert.equal(h.studio.isAllowedReceiver(bundle), true, bundle);
  assert.equal(h.studio.isAllowedReceiver('com.azurekiln.qfli.unknown'), false);
  assert.equal(h.studio.isAllowedReceiver(''), false);
  assert.equal(h.studio.isAllowedReceiver(STUDIO), false);
});

test('each language resolves to one receiver with the pinned expected receiver bundle', () => {
  const h = startHarness();
  const table = {
    cpp: 'com.azurekiln.qfli.cpp', dart: 'com.azurekiln.qfli.dart', go: 'com.azurekiln.qfli.go',
    java: 'com.azurekiln.qfli.java', json: 'com.azurekiln.qfli.json', lua: 'com.azurekiln.qfli.script',
    note: 'com.azurekiln.qfli.note', markdown: 'com.azurekiln.qfli.note', python: 'com.azurekiln.qfli.pyflow',
    rust: 'com.azurekiln.qfli.rust', sql: 'com.azurekiln.qfli.sql', web: 'com.azurekiln.qfli.web',
  };
  for (const [language, bundle] of Object.entries(table)) {
    const target = h.studio.catalogForLanguage(language);
    assert.notEqual(target, null, language);
    assert.equal(target.bundleName, bundle, language);
    assert.equal(target.expectedReceiverBundle, bundle, language);
  }
  assert.equal(h.studio.catalogForLanguage('unknown'), null);
});

test('probe reads the requested language from the channel argument', async () => {
  const h = startHarness();
  const replies = invoke(h.channel, 'probe', { bundleName: 'com.azurekiln.qfli.cpp', language: 'cpp', protocol: 'qfli-interop/1' });
  await flush();
  assert.equal(replies.length, 1);
  assert.equal(replies[0].kind, 'success');
  assert.equal(h.startAbilityCalls.length, 1, 'one probe start');
  const want = h.startAbilityCalls[0];
  assert.equal(want.bundleName, 'com.azurekiln.qfli.cpp');
  assert.equal(want.parameters.language, 'cpp');
  assert.equal(want.parameters.expectedReceiverBundle, 'com.azurekiln.qfli.cpp');
  assert.equal(want.parameters.action, 'analyze');
  assert.equal(String(want.parameters.purpose), 'capabilities');
  assert.equal(String(want.parameters.extensionRevision), '1');
  assert.equal(want.parameters.stdinPresent, false);
  assert.equal(String(want.parameters.files), '[]');
  assert.equal(Array.isArray(replies[0].value.get('languages')), true);
});

test('probe of an unknown receiver never starts an ability', async () => {
  const h = startHarness();
  const replies = invoke(h.channel, 'probe', { bundleName: 'com.evil.app', language: 'java' });
  await flush();
  assert.equal(replies[0].kind, 'success');
  assert.equal(replies[0].value.get('installed'), false);
  assert.equal(h.startAbilityCalls.length, 0);
});

test('capabilities reply fills languages from the negotiated result', async () => {
  const h = startHarness();
  const replies = invoke(h.channel, 'probe', { bundleName: PYTHON, language: 'python', protocol: 'qfli-interop/1' });
  await flush();
  assert.equal(h.startAbilityCalls.length, 1);
  const want = h.startAbilityCalls[0];
  const sessionId = `${want.parameters.sessionId}`;
  const sessionToken = `${want.parameters.sessionToken}`;
  assert.match(sessionId, /^[0-9a-f]{32}$/);
  assert.match(sessionToken, /^[0-9a-f]{64}$/);
  const generation = want.parameters.generation === undefined ? 1 : Number(want.parameters.generation);
  const accepted = callback(h.studio, {
    receiverBundle: PYTHON, receiverUid: 10002, receiverToken: 9, sessionId, sessionToken, generation,
    seq: 1, event: 'done', exitCode: 0, receiverVersion: '7', languages: ['python'],
  });
  assert.equal(accepted, true);
  await flush();
  assert.equal(replies.length, 1);
  assert.deepEqual(Array.from(replies[0].value.get('languages')), ['python']);
});

// --- system caller authentication -------------------------------------------

test('callback without the system-injected receiver identity is dropped silently', async () => {
  const h = startHarness();
  await startRun(h);
  for (const key of [SYSTEM.bundle, SYSTEM.uid, SYSTEM.token]) {
    const want = callbackWant({});
    want.parameters.delete(key);
    assert.equal(h.studio.acceptBridgeCallback(want), false, key);
  }
  // A caller-supplied bundle that is not the system-injected one is ignored.
  assert.equal(h.studio.acceptBridgeCallback(callbackWant({ receiverBundle: 'com.evil.app' })), false);
  assert.equal(delivered(h.sink).length, 0);
});

test('callback must come from the receiver bundle pinned for the session', async () => {
  const h = startHarness();
  await startRun(h);
  const wrong = callbackWant({ receiverBundle: PYTHON, receiverUid: 10002, receiverToken: 9 });
  wrong.parameters.set(SYSTEM.bundle, PYTHON);
  assert.equal(h.studio.acceptBridgeCallback(wrong), false);
  assert.equal(delivered(h.sink).length, 0);
});

test('first valid callback binds receiver bundle, UID, token and version to the session', async () => {
  const h = startHarness();
  await startRun(h);
  assert.equal(callback(h.studio, { seq: 1, event: 'stdout', text: 'a' }), true);
  assert.equal(delivered(h.sink).length, 1);
  for (const patch of [{ receiverUid: 10002 }, { receiverToken: 8 }, { receiverVersion: '6' }]) {
    assert.equal(callback(h.studio, Object.assign({ seq: 2, event: 'stdout', text: 'late' }, patch)), false, JSON.stringify(patch));
  }
  assert.equal(delivered(h.sink).length, 1);
  assert.equal(callback(h.studio, { seq: 2, event: 'done', text: 'ready', exitCode: 0 }), true);
  assert.equal(delivered(h.sink).length, 2);
  assert.equal(delivered(h.sink)[1].event, 'done');
});

test('callback must echo the session token, generation and an increasing seq', async () => {
  const h = startHarness();
  await startRun(h);
  assert.equal(callback(h.studio, { sessionToken: 'c'.repeat(64), seq: 1 }), false, 'wrong token');
  assert.equal(callback(h.studio, { generation: 2, seq: 1 }), false, 'wrong generation');
  assert.equal(callback(h.studio, { receiverVersion: '', seq: 1 }), false, 'empty receiver version');
  assert.equal(callback(h.studio, { seq: 1, event: 'stdout', text: 'one' }), true);
  assert.equal(callback(h.studio, { seq: 1, event: 'stdout', text: 'dup' }), false, 'duplicate seq');
  assert.equal(callback(h.studio, { seq: 3, event: 'stdout', text: 'gap' }), false, 'seq gap');
  assert.equal(callback(h.studio, { seq: 2, event: 'stdout', text: 'two' }), true);
  assert.deepEqual(delivered(h.sink).map(value => value.text), ['one', 'two']);
});

test('a callback cannot settle another session or a newer generation', async () => {
  const h = startHarness();
  await startRun(h);
  // A second request to the same receiver while the first is active is busy.
  const second = invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest({
    sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 2 }) });
  await flush();
  assert.equal(h.startAbilityCalls.length, 1);
  assert.equal(second.length, 1);
  assert.equal(second[0].kind, 'error');
  assert.equal(second[0].code, 'toolchain_unavailable');
  assert.equal(callback(h.studio, { sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 2, seq: 1 }), false);
  assert.equal(callback(h.studio, { seq: 1, event: 'done', exitCode: 0 }), true);
});

// --- foreground deadline ---------------------------------------------------

test('foreground deadline starts before the URI copy and includes the 3 s grace', async () => {
  const clock = new FakeClock(50000);
  const h = startHarness({ clock });
  assert.equal(h.studio.FOREGROUND_CALLBACK_GRACE_MS, 3000);
  const before = clock.now();
  await startRun(h, { timeoutMs: '5000' }, false);
  const session = h.studio.activeSession(SESSION_ID);
  assert.notEqual(session, null);
  assert.equal(session.deadlineMs, before + 5000 + 3000);
  assert.equal(session.startedAtMs, before);
});

test('expired session reports timeout and requests receiver cancellation once', async () => {
  const clock = new FakeClock(50000);
  const h = startHarness({ clock });
  await startRun(h, { timeoutMs: '1000' });
  clock.advance(1000 + 3000 - 1);
  assert.equal(delivered(h.sink).length, 0, 'no timeout before the deadline');
  clock.advance(1);
  const events = delivered(h.sink);
  assert.equal(events.length, 1);
  assert.equal(events[0].event, 'error');
  assert.equal(events[0].text, 'timeout');
  assert.equal(events[0].reason, 'timeout');
  assert.equal(events[0].confirmedStop, 'false');
  assert.equal(h.startAbilityCalls.length, 1, 'no receiver callback is invented');
  assert.equal(h.studio.activeSession(SESSION_ID).cancelRequested, true);
  clock.advance(30000);
  assert.equal(delivered(h.sink).length, 1, 'timeout reported once');
});

test('a terminal before expiry completes the session and disarms its timer', async () => {
  const clock = new FakeClock(50000);
  const h = startHarness({ clock });
  await startRun(h, { timeoutMs: '1000' });
  assert.equal(callback(h.studio, { seq: 1, event: 'done', text: 'ok', exitCode: 0 }), true);
  assert.equal(h.studio.activeSession(SESSION_ID), null);
  clock.advance(60000);
  assert.equal(delivered(h.sink).length, 1);
  assert.equal(delivered(h.sink)[0].event, 'done');
});

// --- readiness queue -------------------------------------------------------

test('an authenticated request is queued until ready, once, and busy on a second one', () => {
  const h = startHarness();
  const queued = h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 1000, authenticated: true,
  });
  assert.equal(queued.result, 'queued');
  const busy = h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: 'e'.repeat(32), sessionToken: 'f'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/c.zip', deadlineMs: h.clock.now() + 1000, authenticated: true,
  });
  assert.equal(busy.result, 'busy');
  assert.equal(h.studio.pendingReadyRequest(JAVA).sessionId, 'c'.repeat(32), 'pending work is not replaced');
  const started = [];
  assert.equal(h.studio.drainReadyQueue((request) => { started.push(request); return true; }).length, 1);
  assert.equal(started.length, 1);
  assert.equal(h.studio.drainReadyQueue((request) => { started.push(request); return true; }).length, 0);
  assert.equal(started.length, 1, 'dispatched exactly once');
});

test('an unauthenticated request is never queued', () => {
  const h = startHarness();
  const refused = h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: SESSION_ID, sessionToken: SESSION_TOKEN, generation: 1,
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 1000, authenticated: false,
  });
  assert.equal(refused.result, 'unauthenticated');
  assert.equal(h.studio.pendingReadyRequest(JAVA), null);
});

test('queue wait consumes the original deadline; expired work never starts', () => {
  const h = startHarness();
  h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 1000, authenticated: true,
  });
  h.clock.advance(1001);
  const started = [];
  assert.equal(h.studio.drainReadyQueue((request) => { started.push(request); return true; }).length, 0);
  assert.equal(started.length, 0);
  assert.equal(h.studio.pendingReadyRequest(JAVA), null);
});

test('cancelled queued work is dropped and never dispatched', () => {
  const h = startHarness();
  h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 5000, authenticated: true,
  });
  h.studio.cancelQueued('c'.repeat(32));
  const started = [];
  assert.equal(h.studio.drainReadyQueue((request) => { started.push(request); return true; }).length, 0);
  assert.equal(started.length, 0);
});

test('a queued request whose generation no longer matches its session never starts', () => {
  const h = startHarness();
  const sessionId = 'c'.repeat(32);
  h.studio.registerSession(sessionId, 'd'.repeat(64), 2, JAVA);
  h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId, sessionToken: 'd'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 5000, authenticated: true,
  });
  const started = [];
  assert.equal(h.studio.drainReadyQueue((request) => { started.push(request); return true; }).length, 0);
  assert.equal(started.length, 0);
});

// --- transport failure ------------------------------------------------------

test('app_missing and transport failure still map to stable codes', async () => {
  const h = startHarness({
    startAbility() {
      return Promise.reject(Object.assign(new Error('missing'), { code: 16000003 }));
    },
  });
  const replies = invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest() });
  await flush();
  assert.equal(replies.length, 1);
  assert.equal(replies[0].kind, 'error');
  assert.equal(replies[0].code, 'app_missing');
  assert.equal(replies[0].message.indexOf('未检测到配套应用') >= 0, true);
});

test('payload zip path must remain inside the interop output directory', () => {
  const h = startHarness();
  assert.throws(() => h.studio.payloadZipPath(new Map(Object.entries(makeRequest({ zipPath: '/tmp/evil.zip' })))), /payload/);
  assert.equal(h.studio.payloadZipPath(new Map(Object.entries(makeRequest()))), '/data/cache/qfli_interop/out/session.zip');
});

// --- terminal mailbox ------------------------------------------------------

test('one terminal per session is parked for a listener that is not ready yet', async () => {
  const h = startHarness();
  await startRun(h, {}, false);
  assert.equal(callback(h.studio, { seq: 1, event: 'done', text: 'ok', exitCode: 0 }), true);
  assert.equal(h.studio.parkedEventsFor(SESSION_ID).length, 1);
  assert.equal(h.studio.parkedEventsFor(SESSION_ID)[0].get('event'), 'done');
  assert.equal(callback(h.studio, { seq: 2, event: 'error', text: 'late' }), false, 'a second terminal is dropped');
  assert.equal(h.studio.parkedEventsFor(SESSION_ID).length, 1);
  // The listener attaches: the parked terminal is delivered exactly once.
  h.eventChannel.handler.onListen({}, h.sink);
  assert.equal(delivered(h.sink).length, 1);
  assert.equal(delivered(h.sink)[0].text, 'ok');
  assert.equal(h.studio.parkedEventsFor(SESSION_ID).length, 0);
  h.eventChannel.handler.onCancel({});
  h.eventChannel.handler.onListen({}, h.sink);
  assert.equal(delivered(h.sink).length, 1, 'never re-delivered');
});

test('a parked terminal expires with the original deadline', async () => {
  const clock = new FakeClock(100000);
  const h = startHarness({ clock });
  await startRun(h, { timeoutMs: '1000' }, false);
  assert.equal(callback(h.studio, { seq: 1, event: 'done', text: 'ok', exitCode: 0 }), true);
  clock.advance(4001);
  h.eventChannel.handler.onListen({}, h.sink);
  assert.equal(delivered(h.sink).length, 0, 'an expired terminal is not delivered');
});

test('events arriving while no listener exists are dropped instead of buffered unboundedly', async () => {
  const h = startHarness();
  await startRun(h, {}, false);
  for (let seq = 1; seq <= 5; seq++) {
    assert.equal(callback(h.studio, { seq, event: 'stdout', text: `line ${seq}` }), true);
  }
  assert.equal(h.studio.parkedEventsFor(SESSION_ID).length, 0);
  h.eventChannel.handler.onListen({}, h.sink);
  assert.equal(delivered(h.sink).length, 0);
});
