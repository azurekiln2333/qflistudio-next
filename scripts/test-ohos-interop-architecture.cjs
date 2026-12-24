/*
 * Architecture guard for the Studio side of the OHOS interop bridge.
 *
 * The static checks can run without a TypeScript transpiler. They fail when a
 * regression reintroduces the hardcoded allowlist, the hardcoded probe
 * language, or the any-whitelist callback acceptance from the pre-toolchain
 * bridge.
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const repo = path.join(__dirname, '..');
const studioPath = path.join(repo, 'ohos/entry/src/main/ets/interop/StudioInterop.ets');
const bridgePath = path.join(repo, 'ohos/entry/src/main/ets/interop/InteropBridge.ets');
const abilityPath = path.join(repo, 'ohos/entry/src/main/ets/interop/InteropBridgeAbility.ets');
const studio = fs.readFileSync(studioPath, 'utf8');

test('receiver allowlist is derived from the Core catalogue, not a hardcoded triple', () => {
  assert.ok(!/ALLOWED_RECEIVERS[^=]*=\s*\[\s*\n\s*'com\.azurekiln\.qfli\.java'/.test(studio),
    'the three-entry hardcoded allowlist must be gone');
  assert.match(studio, /ALLOWED_RECEIVERS:\s*string\[\]\s*=\s*TOOLCHAIN_TARGETS\.map/);
  assert.match(studio, /generatedFrom:\s*'qflistudio-core\/interop\/catalog\/toolchain-products\.generated\.json'/);
  // Eleven receivers, each with the frozen expected receiver bundle.
  const entries = studio.match(/bundleName:\s*'com\.azurekiln\.qfli\.[a-z]+'/g) || [];
  assert.equal(entries.length, 11);
  const expected = studio.match(/expectedReceiverBundle:\s*'com\.azurekiln\.qfli\.[a-z]+'/g) || [];
  assert.equal(expected.length, 11);
});

test('probe language comes from the request, not a hardcoded java', () => {
  assert.ok(!/parameters\['language'\]\s*=\s*'java'/.test(studio));
  assert.match(studio, /parameters\['language'\]\s*=\s*language/);
  // capabilities probe carries revision-1 fields.
  assert.match(studio, /parameters\['purpose'\]\s*=\s*'capabilities'/);
  assert.match(studio, /parameters\['extensionRevision'\]\s*=\s*EXTENSION_REVISION/);
  assert.match(studio, /parameters\['stdinPresent'\]\s*=\s*false/);
  assert.match(studio, /parameters\['expectedReceiverBundle'\]\s*=\s*expectedReceiverBundle/);
});

test('callback authentication validates the system-injected receiver identity first', () => {
  // The bridge ability must not trust want.bundleName or callerBundle fields.
  const ability = fs.readFileSync(abilityPath, 'utf8');
  assert.match(ability, /forwardBridgeCallback\(want,\s*engine,\s*this\.context\)/);
  assert.ok(!/acceptBridgeEvent\(/.test(ability), 'the legacy any-whitelist acceptance must not be called');
  assert.ok(!/callerBundleName/.test(ability), 'the ability must not pre-filter on a single field');

  const bridge = fs.readFileSync(bridgePath, 'utf8');
  assert.match(bridge, /acceptBridgeCallback\(want as Object\)/);
  // acceptBridgeCallback starts with the system identity and rejects silently.
  const body = studio.slice(studio.indexOf('export function acceptBridgeCallback'));
  assert.ok(body.indexOf('normalizeSystemCaller(parameters)') > 0);
  assert.ok(body.indexOf('isAllowedReceiver(caller.bundle)') > 0);
  assert.ok(body.indexOf('receiverBundle !== caller.bundle') > 0);
  assert.ok(body.indexOf('record.sessionToken !== sessionToken') > 0);
  assert.ok(body.indexOf('record.generation !== generation') > 0);
  assert.ok(body.indexOf('seq <= record.nextSeq') > 0);
});

test('readiness queue accepts authenticated requests only and never replaces pending work', () => {
  const body = studio.slice(studio.indexOf('export function enqueueReadyRequest'));
  assert.ok(body.indexOf("request.authenticated === false") > 0);
  assert.ok(body.indexOf("result: 'busy'") > 0);
  const drain = studio.slice(studio.indexOf('export function drainReadyQueue'));
  assert.ok(drain.indexOf('record.generation !== request.generation') > 0);
  assert.ok(drain.indexOf('interopClock.now() > request.deadlineMs') > 0);
  assert.ok(drain.indexOf('record.cancelRequested') > 0);
  // The queue is removed before dispatch: at most one dispatch per entry.
  assert.ok(drain.indexOf('readyQueue.delete(key)') > 0);
});

test('foreground deadline is timeout plus 3 s grace and starts before the URI copy', () => {
  assert.match(studio, /FOREGROUND_CALLBACK_GRACE_MS\s*=\s*3000/);
  const start = studio.slice(studio.indexOf('async function start('));
  const uriCopy = start.indexOf('fileUri.getUriFromPath');
  const deadline = start.indexOf('beginSession(');
  assert.ok(deadline > 0 && uriCopy > 0);
  assert.ok(deadline < uriCopy, 'session deadline must be armed before the URI copy');
  assert.match(studio, /deadlineMs = interopClock\.now\(\) \+ timeoutMs \+ FOREGROUND_CALLBACK_GRACE_MS/);
});

test('timeout reports timeout and requests cancellation without a receiver terminal', () => {
  const expire = studio.slice(studio.indexOf('function expireSession'));
  assert.ok(expire.indexOf("out.set('text', 'timeout')") > 0);
  assert.ok(expire.indexOf("out.set('reason', 'timeout')") > 0);
  assert.ok(expire.indexOf("out.set('confirmedStop', 'false')") > 0);
  assert.ok(expire.indexOf('record.cancelRequested = true') > 0);
});

test('terminal mailbox parks at most one terminal per session inside the deadline', () => {
  const deliver = studio.slice(studio.indexOf('function deliverTerminal'));
  assert.ok(deliver.indexOf('parkedTerminals.set(record.sessionId, out)') > 0);
  assert.ok(deliver.indexOf('MAX_ACTIVE_SESSIONS') > 0);
  const flush = studio.slice(studio.indexOf('function flushParkedTerminals'));
  assert.ok(flush.indexOf('interopClock.now() <= record.deadlineMs') > 0);
  assert.ok(flush.indexOf('parkedTerminals.delete(key)') > 0);
});
