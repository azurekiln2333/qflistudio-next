/*
 * The generated catalogue artifact is load-bearing: it must match the Core
 * product catalogue and the Studio bridge must derive its allowlist from it.
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');

const repo = path.join(__dirname, '..');
const output = path.join(repo, 'ohos/entry/src/main/ets/interop/toolchain_catalog.generated.json');
const sync = path.join(__dirname, 'sync-ohos-toolchain-catalog.mjs');
const coreCatalog = process.env.QFLI_CORE_CATALOG ||
  path.join(repo, '..', 'qflistudio-core', 'interop', 'catalog', 'toolchain-products.generated.json');

test('generated OHOS toolchain catalogue names all eleven receivers', () => {
  const catalog = JSON.parse(fs.readFileSync(output, 'utf8'));
  assert.equal(catalog.schema, 1);
  assert.equal(catalog.targets.length, 11);
  const bundles = catalog.targets.map(target => target.bundleName).sort();
  assert.deepEqual(bundles, [
    'com.azurekiln.qfli.cpp', 'com.azurekiln.qfli.dart', 'com.azurekiln.qfli.go', 'com.azurekiln.qfli.java',
    'com.azurekiln.qfli.json', 'com.azurekiln.qfli.note', 'com.azurekiln.qfli.pyflow', 'com.azurekiln.qfli.rust',
    'com.azurekiln.qfli.script', 'com.azurekiln.qfli.sql', 'com.azurekiln.qfli.web',
  ]);
  for (const target of catalog.targets) {
    assert.equal(target.expectedReceiverBundle, target.bundleName, target.id);
    assert.equal(target.bundleName.startsWith('com.azurekiln.qfli.'), true, target.id);
    assert.equal(typeof target.language, 'string', target.id);
    assert.equal(Array.isArray(target.languages), true, target.id);
    assert.equal(target.extension.startsWith('.'), true, target.id);
  }
});

test('generated catalogue fields match the Core product catalogue', { skip: !fs.existsSync(coreCatalog) }, () => {
  const expected = spawnSync(process.execPath, [sync, '--check'], { encoding: 'utf8', env: process.env });
  assert.equal(expected.status, 0, expected.stderr || expected.stdout);
  const core = JSON.parse(fs.readFileSync(coreCatalog, 'utf8'));
  const generated = JSON.parse(fs.readFileSync(output, 'utf8'));
  assert.deepEqual(
    generated.targets.map(target => target.bundleName).sort(),
    core.products.map(product => product.ohosBundleName).sort(),
  );
  for (const product of core.products) {
    const target = generated.targets.find(item => item.bundleName === product.ohosBundleName);
    assert.ok(target, product.ohosBundleName);
    assert.equal(target.language, product.primaryLanguage, product.id);
    assert.equal(target.product, product.id, product.id);
  }
});

test('StudioInterop hardcodes no receiver bundle and derives the allowlist from the catalogue', () => {
  const source = fs.readFileSync(path.join(repo, 'ohos/entry/src/main/ets/interop/StudioInterop.ets'), 'utf8');
  // The catalogue is the only place the eleven bundles live in ArkTS.
  const occurrences = (source.match(/com\.azurekiln\.qfli\./g) || []).length;
  assert.equal(occurrences, 11, `expected only the 11 catalogue entries, found ${occurrences}`);
  assert.match(source, /ALLOWED_RECEIVERS\s*=\s*TOOLCHAIN_TARGETS\.map/);
  // The probe no longer hardcodes the java language.
  assert.ok(!/parameters\['language'\]\s*=\s*'java'/.test(source));
