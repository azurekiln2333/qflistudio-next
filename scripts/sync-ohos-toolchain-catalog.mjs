#!/usr/bin/env node
/*
 * Synchronizes ohos/entry/src/main/ets/interop/toolchain_catalog.generated.json
 * from qflistudio-core/interop/catalog/toolchain-products.generated.json.
 *
 * The Core catalogue is the single source for the eleven cross-app toolchain
 * targets. The Studio bridge imports the generated file through a literal
 * import so the bundle carries it without a runtime read. Run with
 * `--check` to verify the checked-in copy matches Core bytes-for-fields.
 */
const fs = require('node:fs');
const path = require('node:path');

const repo = path.join(__dirname, '..');
const coreCatalog = process.env.QFLI_CORE_CATALOG || path.join(repo, '..', 'qflistudio-core', 'interop', 'catalog', 'toolchain-products.generated.json');
const outputPath = path.join(repo, 'ohos/entry/src/main/ets/interop/toolchain_catalog.generated.json');

// Languages and entry extensions each product accepts. Core carries only the
// primary language; a receiver may answer for more than one (Note markdown).
const LANGUAGES = {
  'qflistudio-cpp': { languages: ['cpp'], extension: '.cpp' },
  'qflistudio-dart': { languages: ['dart'], extension: '.dart' },
  'qflistudio-go': { languages: ['go'], extension: '.go' },
  'qflistudio-java': { languages: ['java'], extension: '.java' },
  'qflistudio-json': { languages: ['json'], extension: '.json' },
  'qflistudio-lua': { languages: ['lua'], extension: '.lua' },
  'qflistudio-note': { languages: ['note', 'markdown'], extension: '.md' },
  'qflistudio-python': { languages: ['python'], extension: '.py' },
  'qflistudio-rust': { languages: ['rust'], extension: '.rs' },
  'qflistudio-sql': { languages: ['sql'], extension: '.sql' },
  'qflistudio-web': { languages: ['web'], extension: '.html' },
};

function build(core) {
  if (core.schema !== 1 || !Array.isArray(core.products) || core.products.length !== 11) {
    throw new Error('unexpected Core catalogue shape');
  }
  const seen = new Set();
  const targets = core.products.map(product => {
    const name = product.ohosBundleName;
    const extra = LANGUAGES[product.id];
    if (typeof name !== 'string' || !/^com\.azurekiln\.qfli\.[a-z]+$/.test(name)) {
      throw new Error(`unexpected ohosBundleName: ${name}`);
    }
    if (extra === undefined) throw new Error(`no language mapping for ${product.id}`);
    if (!extra.languages.includes(product.primaryLanguage)) {
      throw new Error(`primary language mismatch for ${product.id}`);
    }
    if (seen.has(name)) throw new Error(`duplicate receiver ${name}`);
    seen.add(name);
    return {
      id: product.primaryLanguage,
      bundleName: name,
      expectedReceiverBundle: name,
      language: product.primaryLanguage,
      languages: extra.languages,
      extension: extra.extension,
      product: product.id,
    };
  });
  return {
    schema: 1,
    generatedFrom: 'qflistudio-core/interop/catalog/toolchain-products.generated.json',
    targets,
  };
}

function main() {
  const core = JSON.parse(fs.readFileSync(coreCatalog, 'utf8'));
  const expected = `${JSON.stringify(build(core), null, 2)}\n`;
  if (process.argv.includes('--check')) {
    const actual = fs.readFileSync(outputPath, 'utf8');
    if (actual !== expected) {
      console.error('toolchain_catalog.generated.json is out of date; run node scripts/sync-ohos-toolchain-catalog.mjs');
      process.exit(1);
    }
    console.log(`toolchain_catalog.generated.json matches Core (${JSON.parse(actual).targets.length} receivers)`);
    return;
  }
  fs.writeFileSync(outputPath, expected);
  console.log(`wrote ${outputPath}`);
}

if (require.main === module) main();
module.exports = { build, LANGUAGES, outputPath, coreCatalog };
