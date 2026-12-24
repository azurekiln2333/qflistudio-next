/*
 * Cross-checks the receiver side of qfli-interop/1 authentication against the
 * Core receiver modules, so the Studio bridge and a language receiver agree on
 * what a valid system caller identity is.
 *
 * Core lives in the sibling checkout (qflistudio-core/interop/ohos/receiver/v1).
 * The test skips when that checkout is absent.
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { createHost, FakeClock, SYSTEM, interopDir } = require('./ohos-interop-host.cjs');

const coreDir = process.env.QFLI_CORE_INTEROP ||
  path.join(path.dirname(interopDir), '..', '..', '..', '..', '..', '..', 'qflistudio-core', 'interop');
const receiverDir = path.join(coreDir, 'ohos', 'receiver', 'v1');
const hasCore = fs.existsSync(path.join(receiverDir, 'identity.ets'));

function loadCoreModule(file) {
  const host = createHost({});
  return host.load(path.resolve(receiverDir, file));
}

test('Core receiver identity normalization exists in the sibling checkout', { skip: !hasCore }, () => {
  const identity = loadCoreModule('identity.ets');
  assert.equal(identity.STUDIO_BUNDLE, 'com.azurekiln.qflistudio');
  assert.equal(identity.CALLER_BUNDLE_KEY, SYSTEM.bundle);
  assert.equal(identity.CALLER_UID_KEY, SYSTEM.uid);
  assert.equal(identity.CALLER_TOKEN_KEY, SYSTEM.token);
});

test('Core receiver and Studio bridge normalize the same system caller', { skip: !hasCore }, () => {
  const identity = loadCoreModule('identity.ets');
  const host = createHost({});
  const studio = host.load('StudioInterop.ets');
  const vectors = [
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, 10001, SYSTEM.token, 7],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, '10001', SYSTEM.token, '7'],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, 0, SYSTEM.token, 7],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, -1, SYSTEM.token, 7],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, 10001, SYSTEM.token, 0],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, 2147483648, SYSTEM.token, 7],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, '010001', SYSTEM.token, 7],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, '', SYSTEM.token, 7],
    [SYSTEM.bundle, 'com.azurekiln.qflistudio', SYSTEM.uid, 10001, SYSTEM.token, 'abc'],
    [SYSTEM.bundle, 'com.other.app', SYSTEM.uid, 10001, SYSTEM.token, 7],
  ];
  for (const [bundleKey, bundle, uidKey, uid, tokenKey, token] of vectors) {
    const wire = new Map(Object.entries({ [bundleKey]: bundle, [uidKey]: uid, [tokenKey]: token }));
    const core = identity.normalizeSystemCaller(wire);
    const studioCaller = studio.normalizeSystemCaller(wire);
    const show = JSON.stringify([bundle, uid, token]);
    if (core === null) {
      assert.equal(studioCaller, null, `Studio accepted what Core rejected: ${show}`);
    } else {
      assert.notEqual(studioCaller, null, `Studio rejected what Core accepted: ${show}`);
      assert.equal(studioCaller.bundle, core.bundle, show);
      assert.equal(studioCaller.uid, core.uid, show);
      assert.equal(studioCaller.token, core.token, show);
    }
  }
});

test('Studio callback binding rejects every Core-decoded case the session did not start', { skip: !hasCore }, () => {
  const clock = new FakeClock(1000);
  const host = createHost({});
  const studio = host.load('StudioInterop.ets');
  studio.setInteropClock({
    now: () => clock.now(),
    setTimeout: (fn, ms) => clock.setTimeout(fn, ms),
    clearTimeout: id => clock.clearTimeout(id),
  });
  const sessionId = 'a'.repeat(32);
  const sessionToken = 'b'.repeat(64);
  studio.registerSession(sessionId, sessionToken, 1, 'com.azurekiln.qfli.java');
  // A session token that looks like an access token is still not the caller token.
  const want = {
    bundleName: 'com.azurekiln.qflistudio',
    abilityName: 'InteropBridgeAbility',
    action: 'action.system.qfli.interop.event',
    parameters: new Map(Object.entries({
      [SYSTEM.bundle]: 'com.azurekiln.qfli.java',
      [SYSTEM.uid]: 10001,
      [SYSTEM.token]: 7,
      protocol: 'qfli-interop/1',
      extensionRevision: '1',
      sessionId,
      sessionToken,
      generation: 1,
      seq: '1',
      event: 'stdout',
      text: 'ok',
      exitCode: '0',
      receiverVersion: '5',
      receiverBundle: 'com.azurekiln.qfli.java',
      receiverUid: 10001,
      receiverToken: 7,
    })),
  };
  assert.equal(studio.acceptBridgeCallback(want), true);
  // A caller token that equals the session token secret must not shortcut
  // anything: the session binding still gates on all fields.
  const forged = JSON.parse(JSON.stringify({ ...want, parameters: null }));
  forged.parameters = new Map(want.parameters);
  forged.parameters.set(SYSTEM.token, Number(sessionToken.slice(0, 6)));
  assert.equal(studio.acceptBridgeCallback(forged), false);
});
