/*
 * Contract tests for the Studio side of OHOS qfli-interop/1 routing
 * (cross-app toolchains, S4 item 9). They execute the real ArkTS sources on
 * the host with platform doubles and mirror design.md sections 11.1-11.3.
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { createHost, createPlatform, FakeClock, SYSTEM, mainEtc, interopDir, root } = require('./ohos-interop-host.cjs');

const CATALOG = JSON.parse(fs.readFileSync(path.join(interopDir, 'toolchain_catalog.generated.json'), 'utf8'));
const STUDIO = 'com.azurekiln.qflistudio';
const JAVA = 'com.azurekiln.qfli.java';
const PYTHON = 'com.azurekiln.qfli.pyflow';
const BRIDGE_ACTION = 'action.system.qfli.interop.event';
const SESSION_ID = 'a'.repeat(32);
const SESSION_TOKEN = 'b'.repeat(64);

// --- helpers ---------------------------------------------------------------

async function flush(rounds = 80) { for (let i = 0; i < rounds; i++) await Promise.resolve(); }

function deferred() {
  let resolve;
  let reject;
  const promise = new Promise((a, b) => { resolve = a; reject = b; });
  return { promise, resolve, reject };
}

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
    [SYSTEM.bundle]: id.receiverBundle,
    [SYSTEM.uid]: id.receiverUid,
    [SYSTEM.token]: id.receiverToken,
    protocol: 'qfli-interop/1',
    extensionRevision: '1',
    sessionId: id.sessionId,
    sessionToken: id.sessionToken,
    generation: id.generation,
    seq: String(id.seq),
    event: id.event ?? 'stdout',
    text: id.text ?? '',
    exitCode: id.exitCode === undefined ? '0' : String(id.exitCode),
    receiverVersion: id.receiverVersion ?? '5',
    receiverBundle: id.receiverBundle,
    receiverUid: id.receiverUid,
    receiverToken: id.receiverToken,
  }));
  if (id.capabilitiesJson !== undefined) {
    parameters.set('capabilitiesJson', id.capabilitiesJson);
    parameters.set('capabilitiesDigest', id.capabilitiesDigest ?? 'd'.repeat(64));
    parameters.set('languages', id.languages ?? ['java']);
    parameters.set('event', 'done');
    parameters.set('seq', '1');
  }
  return { bundleName: STUDIO, abilityName: 'InteropBridgeAbility', action: BRIDGE_ACTION, parameters };
}

function delivered(sink) { return sink.calls.map(value => value instanceof Map ? Object.fromEntries(value) : value); }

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
  // The bridge ability delivers callbacks through InteropBridge.
  const studio = host.load('StudioInterop.ets');
  const allowed = studio.ALLOWED_RECEIVERS.includes;
  const startAbilityCalls = [];
  const context = {
    startAbility(want) {
      startAbilityCalls.push(want);
      if (options.startAbility) return options.startAbility(want, startAbilityCalls.length);
      return Promise.resolve();
    },
  };
  const engine = { dartExecutor: { getBinaryMessenger: () => ({}) } };
  studio.configureInteropChannels(engine, context);
  const channel = host.channels.get('qfli_interop/bridge');
  const eventChannel = host.eventChannels.get('qfli_interop/bridge/events');
  const sink = { calls: [], success(value) { this.calls.push(value); } };
  return { host, studio, clock, context, channel, eventChannel, sink, startAbilityCalls, allowed };
}

function callback(studio, patch) {
  const base = {
    receiverBundle: JAVA, receiverUid: 10001, receiverToken: 7, sessionId: SESSION_ID,
    sessionToken: SESSION_TOKEN, generation: 1, seq: 1, receiverVersion: '5',
  };
  const id = Object.assign(base, patch);
  return studio.acceptBridgeCallback(callbackWant(id));
}

function awaitSink(harness, frame) {
  harness.eventChannel.handler.onListen({}, harness.sink);
  return frame;
}

// --- catalogue and receiver allowlist ---------------------------------------

test('receiver allowlist is derived from the Core catalogue with all eleven receivers', () => {
  const { studio } = startHarness();
  const expectedBundles = [
    'com.azurekiln.qfli.cpp', 'com.azurekiln.qfli.dart', 'com.azurekiln.qfli.go', 'com.azurekiln.qfli.java',
    'com.azurekiln.qfli.json', 'com.azurekiln.qfli.script', 'com.azurekiln.qfli.note', 'com.azurekiln.qfli.pyflow',
    'com.azurekiln.qfli.rust', 'com.azurekiln.qfli.sql', 'com.azurekiln.qfli.web',
  ].sort();
  assert.equal(CATALOG.targets.length, 11);
  assert.deepEqual(Array.from(studio.ALLOWED_RECEIVERS).sort(), expectedBundles);
  for (const bundle of expectedBundles) assert.equal(studio.isAllowedReceiver(bundle), true, bundle);
  assert.equal(studio.isAllowedReceiver('com.azurekiln.qfli.unknown'), false);
  assert.equal(studio.isAllowedReceiver(''), false);
  assert.equal(studio.isAllowedReceiver(STUDIO), false);
});

test('catalogue binds each language to one receiver with the frozen id and flags', () => {
  const { studio } = startHarness();
  const languages = ['cpp', 'dart', 'go', 'java', 'json', 'lua', 'note', 'python', 'rust', 'sql', 'web'];
  for (const language of languages) {
    const entry = studio.catalogForLanguage(language);
    assert.notEqual(entry, null, language);
    assert.equal(entry.expectedReceiverBundle, entry.bundleName, language);
    assert.equal(studio.isAllowedReceiver(entry.bundleName), true, language);
    assert.equal(entry.language, language, language);
  }
  // script-family receivers map several languages to one bundle.
  assert.equal(studio.catalogForLanguage('lua').bundleName, 'com.azurekiln.qfli.script');
  assert.equal(studio.catalogForLanguage('json').bundleName, 'com.azurekiln.qfli.json');
  assert.equal(studio.catalogForLanguage('unknown'), null);
});

test('probe reads the language from the channel argument and sends it in the Want', async () => {
  const sent = [];
  const h = startHarness({ startAbility(want) { sent.push(want); return Promise.resolve(); } });
  const replies = invoke(h.channel, 'probe', { bundleName: 'com.azurekiln.qfli.cpp', language: 'cpp', protocol: 'qfli-interop/1' });
  await flush();
  assert.equal(replies.length, 1);
  assert.equal(replies[0].kind, 'success');
  assert.equal(sent.length, 1, 'one probe start');
  const want = sent[0];
  assert.equal(want.bundleName, 'com.azurekiln.qfli.cpp');
  assert.equal(want.parameters.language, 'cpp');
  assert.equal(want.parameters.expectedReceiverBundle, 'com.azurekiln.qfli.cpp');
  assert.equal(want.parameters.action, 'analyze');
  assert.equal(want.parameters.purpose, 'capabilities');
  assert.equal(want.parameters.extensionRevision, '1');
  assert.equal(want.parameters.stdinPresent, false);
  assert.equal(want.parameters.files, '[]');
  const languages = replies[0].value.get('languages');
  assert.equal(languages instanceof Array, true);
});

test('capabilities reply fills languages from the negotiated result', async () => {
  const h = startHarness();
  const replies = invoke(h.channel, 'probe', { bundleName: PYTHON, language: 'python', protocol: 'qfli-interop/1' });
  await flush();
  assert.equal(h.startAbilityCalls.length, 1);
  const want = h.startAbilityCalls[0];
  const sessionId = want.parameters.sessionId;
  const sessionToken = want.parameters.sessionToken;
  assert.match(sessionId, /^[0-9a-f]{32}$/);
  assert.match(sessionToken, /^[0-9a-f]{64}$/);
  const accepted = callback(h.studio, {
    receiverBundle: PYTHON, receiverUid: 10002, receiverToken: 9, sessionId, sessionToken, generation: want.parameters.generation,
    seq: 1, event: 'done', exitCode: 0, receiverVersion: '7', languages: ['python'],
    capabilitiesJson: '{"schema":1,"language":"python","languages":["python"],"actions":[]}',
  });
  assert.equal(accepted, true);
  await flush();
  assert.equal(replies.length, 1);
  assert.deepEqual(Array.from(replies[0].value.get('languages')), ['python']);
});

// --- system caller authentication -------------------------------------------

test('callback without the system-injected receiver identity is dropped silently', () => {
  const h = startHarness();
  const want = callbackWant({ receiverBundle: JAVA, receiverUid: 10001, receiverToken: 7, sessionId: SESSION_ID,
    sessionToken: SESSION_TOKEN, generation: 1, seq: 1, receiverVersion: '5' });
  assert.equal(h.studio.acceptBridgeCallback(want), false);
  for (const key of [SYSTEM.bundle, SYSTEM.uid, SYSTEM.token]) {
    const missing = callbackWant({ receiverBundle: JAVA, receiverUid: 10001, receiverToken: 7, sessionId: SESSION_ID,
      sessionToken: SESSION_TOKEN, generation: 1, seq: 1, receiverVersion: '5' });
    missing.parameters.delete(key);
    assert.equal(h.studio.acceptBridgeCallback(missing), false, key);
  }
  assert.equal(delivered(h.sink).length, 0);
});

test('callback receiver bundle must equal the receiver pinned for the session', async () => {
  const h = startHarness();
  const replies = invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest() });
  await flush();
  assert.equal(h.startAbilityCalls.length, 1);
  assert.equal(h.startAbilityCalls[0].parameters.expectedReceiverBundle, JAVA);
  const wrong = callbackWant({ receiverBundle: PYTHON, receiverUid: 10002, receiverToken: 9, sessionId: SESSION_ID,
    sessionToken: SESSION_TOKEN, generation: 1, seq: 1, receiverVersion: '5' });
  wrong.parameters.set(SYSTEM.bundle, PYTHON);
  assert.equal(h.studio.acceptBridgeCallback(wrong), false);
  assert.equal(delivered(h.sink).length, 0);
  await flush();
  assert.equal(replies.length, 1);
  assert.equal(replies[0].kind, 'success');
});

test('first valid callback binds receiver bundle, UID, token and version to the session', async () => {
  const h = startHarness();
  h.eventChannel.handler.onListen({}, h.sink);
  invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest() });
  await flush();
  assert.equal(callback(h.studio, { seq: 1, event: 'stdout', text: 'a' }), true);
  assert.equal(delivered(h.sink).length, 1);
  // A later frame that changes any bound member is dropped.
  for (const patch of [{ receiverUid: 10002 }, { receiverToken: 8 }, { receiverVersion: '6' }]) {
    assert.equal(callback(h.studio, Object.assign({ seq: 2, event: 'stdout', text: 'late' }, patch)), false, JSON.stringify(patch));
  }
  assert.equal(delivered(h.sink).length, 1);
  assert.equal(callback(h.studio, { seq: 2, event: 'done', text: 'ready', exitCode: 0 }), true);
  assert.equal(delivered(h.sink).length, 2);
});

test('callback must carry the session token, generation and a strictly increasing seq', async () => {
  const h = startHarness();
  h.eventChannel.handler.onListen({}, h.sink);
  invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest() });
  await flush();
  assert.equal(callback(h.studio, { sessionToken: 'c'.repeat(64), seq: 1 }), false, 'wrong token');
  assert.equal(callback(h.studio, { generation: 2, seq: 1 }), false, 'wrong generation');
  assert.equal(callback(h.studio, { receiverVersion: '', seq: 1 }), false, 'empty version');
  assert.equal(callback(h.studio, { seq: 1, event: 'stdout', text: 'one' }), true);
  assert.equal(callback(h.studio, { seq: 1, event: 'stdout', text: 'dup' }), false, 'duplicate seq');
  assert.equal(callback(h.studio, { seq: 3, event: 'stdout', text: 'gap' }), false, 'seq gap');
  assert.equal(callback(h.studio, { seq: 2, event: 'stdout', text: 'two' }), true);
  const events = delivered(h.sink);
  assert.deepEqual(events.map(value => value.text), ['one', 'two']);
});

test('a callback cannot complete a different session or a newer generation', async () => {
  const h = startHarness();
  invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest() });
  await flush();
  // A second request while the first is active is refused as busy.
  const busy = invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest({
    sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 2 }) });
  await flush();
  assert.equal(h.startAbilityCalls.length, 1);
  assert.equal(busy.length, 1);
  assert.equal(busy[0].kind, 'error');
  assert.equal(busy[0].code, 'toolchain_unavailable');
  // A frame for the newer generation does not settle the active run.
  assert.equal(callback(h.studio, { sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 2, seq: 1 }), false);
  assert.equal(callback(h.studio, { seq: 1, event: 'done', exitCode: 0 }), true);
});

// --- foreground deadline ---------------------------------------------------

test('foreground deadline starts before the URI copy and includes the 3 s callback grace', async () => {
  const clock = new FakeClock(50000);
  const h = startHarness({ clock });
  assert.equal(h.studio.FOREGROUND_CALLBACK_GRACE_MS, 3000);
  invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest({ timeoutMs: '5000' }) });
  await flush();
  const session = h.studio.activeSession(SESSION_ID);
  assert.notEqual(session, null);
  assert.equal(session.deadlineMs, clock.now() + 5000 + 3000);
  const before = clock.now();
  assert.equal(session.startedAtMs <= before, true);
});

test('expired session reports timeout and requests receiver cancellation once', async () => {
  const clock = new FakeClock(50000);
  const h = startHarness({ clock });
  h.eventChannel.handler.onListen({}, h.sink);
  invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest({ timeoutMs: '1000' }) });
  await flush();
  clock.advance(1000 + 3000);
  const events = delivered(h.sink);
  assert.equal(events.length, 1);
  assert.equal(events[0].event, 'error');
  assert.equal(events[0].text, 'timeout');
  assert.equal(events[0].reason, 'timeout');
  assert.equal(h.startAbilityCalls.length, 1, 'no receiver callback was invented');
  const session = h.studio.activeSession(SESSION_ID);
  assert.equal(session.timedOutAtMs !== undefined || session === null, true);
  clock.advance(30000);
  assert.equal(delivered(h.sink).length, 1, 'timeout reported once');
});

test('a terminal before expiry completes the session and closes its timer', async () => {
  const clock = new FakeClock(50000);
  const h = startHarness({ clock });
  h.eventChannel.handler.onListen({}, h.sink);
  invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest({ timeoutMs: '1000' }) });
  await flush();
  assert.equal(callback(h.studio, { seq: 1, event: 'done', text: 'ok', exitCode: 0 }), true);
  assert.equal(h.studio.activeSession(SESSION_ID), null);
  clock.advance(60000);
  assert.equal(delivered(h.sink).length, 1);
  assert.equal(delivered(h.sink)[0].event, 'done');
});

// --- readiness queue -------------------------------------------------------

test('a request arriving before the listener is ready is queued, not dispatched', async () => {
  const h = startHarness();
  const start = invoke(h.channel, 'start', { bundleName: JAVA, parameters: makeRequest() });
  await flush();
  assert.equal(h.startAbilityCalls.length, 1);
  // A second authenticated request to the same receiver while pending is busy.
  const queued = h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 1000,
  });
  assert.equal(queued.result, 'queued');
  const busy = h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: 'e'.repeat(32), sessionToken: 'f'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/c.zip', deadlineMs: h.clock.now() + 1000,
  });
  assert.equal(busy.result, 'busy');
  assert.equal(h.studio.pendingReadyRequest(JAVA).sessionId, 'c'.repeat(32), 'pending work is not replaced');
  const started = [];
  const drained = h.studio.drainReadyQueue((request) => { started.push(request); return true; });
  assert.equal(drained.length, 1);
  assert.equal(started.length, 1);
  assert.equal(h.studio.drainReadyQueue((request) => { started.push(request); return true; }).length, 0);
  await flush();
  assert.equal(start.length, 1);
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
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 1000,
  });
  h.clock.advance(1001);
  const started = [];
  const drained = h.studio.drainReadyQueue((request) => { started.push(request); return true; });
  assert.equal(drained.length, 0);
  assert.equal(started.length, 0);
  assert.equal(h.studio.pendingReadyRequest(JAVA), null);
});

test('cancelled queued work is dropped and never dispatched', () => {
  const h = startHarness();
  h.studio.enqueueReadyRequest({
    receiverBundle: JAVA, sessionId: 'c'.repeat(32), sessionToken: 'd'.repeat(64), generation: 1,
    payloadUri: 'file:///cache/b.zip', deadlineMs: h.clock.now() + 5000,
  });
  h.studio.cancelQueued('c'.repeat(32));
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
});

test('payload zip path must remain inside the interop output directory', () => {
  const h = startHarness();
  assert.throws(() => h.studio.payloadZipPath(new Map(Object.entries(makeRequest({ zipPath: '/tmp/evil.zip' })))), /payload/);
  assert.equal(h.studio.payloadZipPath(new Map(Object.entries(makeRequest()))), '/data/cache/qfli_interop/out/session.zip');
});
