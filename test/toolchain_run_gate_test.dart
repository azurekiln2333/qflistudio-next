import 'dart:io';

import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:qfli_studio_core/interop/toolchain_catalog.dart';
import 'package:qflistudio/toolchain_run_gate.dart';

void main() {
  group('toolchainLanguageForExtension', () {
    test('maps each catalog language to its entry extensions', () {
      expect(toolchainLanguageForExtension('.c'), 'cpp');
      expect(toolchainLanguageForExtension('.CPP'), 'cpp');
      expect(toolchainLanguageForExtension('.h'), 'cpp');
      expect(toolchainLanguageForExtension('.dart'), 'dart');
      expect(toolchainLanguageForExtension('.go'), 'go');
      expect(toolchainLanguageForExtension('.java'), 'java');
      expect(toolchainLanguageForExtension('.json'), 'json');
      expect(toolchainLanguageForExtension('.lua'), 'lua');
      expect(toolchainLanguageForExtension('.md'), 'note');
      expect(toolchainLanguageForExtension('.markdown'), 'note');
      expect(toolchainLanguageForExtension('.py'), 'python');
      expect(toolchainLanguageForExtension('.rs'), 'rust');
      expect(toolchainLanguageForExtension('.sql'), 'sql');
      expect(toolchainLanguageForExtension('.html'), 'web');
      expect(toolchainLanguageForExtension('.css'), 'web');
      expect(toolchainLanguageForExtension('.txt'), isNull);
      expect(toolchainLanguageForExtension('.mjs'), isNull);
    });
  });

  group('toolchainProductForLanguage', () {
    test('returns the frozen catalog row for every primary language', () {
      for (final product in ToolchainProducts.all) {
        expect(
          toolchainProductForLanguage(product.primaryLanguage)?.id,
          product.id,
        );
      }
      expect(toolchainProductForLanguage('lua')?.androidExtensionId,
          'com.azurekiln.qfli.script.toolchain');
      expect(toolchainProductForLanguage('python')?.androidExtensionId,
          'com.azurekiln.qfli.pyflow.toolchain');
      expect(toolchainProductForLanguage('c')?.primaryLanguage, 'cpp');
      expect(toolchainProductForLanguage('c++')?.primaryLanguage, 'cpp');
      expect(toolchainProductForLanguage('markdown')?.primaryLanguage, 'note');
      expect(toolchainProductForLanguage('html')?.primaryLanguage, 'web');
      expect(toolchainProductForLanguage(''), isNull);
      expect(toolchainProductForLanguage('brainfuck'), isNull);
    });
  });

  group('toolchainRunAvailability', () {
    test('reports install required with package id and Releases link', () {
      final availability = toolchainRunAvailability(
        language: 'java',
        installedExtensionIds: const <String>{},
      );
      expect(availability, isA<ToolchainRunInstallRequired>());
      final required = availability as ToolchainRunInstallRequired;
      expect(required.product.androidExtensionId,
          'com.azurekiln.qfli.java.toolchain');
      expect(required.releasesUrl, kToolchainReleasesUrl);
      expect(required.message, contains('com.azurekiln.qfli.java.toolchain'));
      expect(required.message, contains(kToolchainReleasesUrl));
      expect(required.message, contains('Java'));
    });

    test('reports ready only for the installed matching extension', () {
      final ready = toolchainRunAvailability(
        language: 'python',
        installedExtensionIds: const <String>{
          'com.azurekiln.qfli.pyflow.toolchain',
        },
      );
      expect(ready, isA<ToolchainRunReady>());
      expect((ready as ToolchainRunReady).product.primaryLanguage, 'python');

      final otherOnly = toolchainRunAvailability(
        language: 'python',
        installedExtensionIds: const <String>{
          'com.azurekiln.qfli.java.toolchain',
        },
      );
      expect(otherOnly, isA<ToolchainRunInstallRequired>());
      expect(
        (otherOnly as ToolchainRunInstallRequired).product.androidExtensionId,
        'com.azurekiln.qfli.pyflow.toolchain',
      );
    });

    test('reports unsupported for a language without an extension', () {
      final availability = toolchainRunAvailability(
        language: 'brainfuck',
        installedExtensionIds: const <String>{},
      );
      expect(availability, isA<ToolchainRunUnsupported>());
      expect(toolchainInstallMessage(
        toolchainProductForLanguage('rust')!,
      ), contains('com.azurekiln.qfli.rust.toolchain'));
    });
  });

  group('showToolchainInstallPrompt', () {
    testWidgets('names the package and opens Releases only on request', (
      tester,
    ) async {
      final opened = <String>[];
      final product = toolchainProductForLanguage('cpp')!;
      await tester.pumpWidget(
        MaterialApp(
          home: Builder(
            builder: (context) => Center(
              child: ElevatedButton(
                onPressed: () {
                  showToolchainRunInstallPrompt(
                    context: context,
                    language: product.primaryLanguage,
                    openReleases: (url) async {
                      opened.add(url);
                      return true;
                    },
                  );
                },
                child: const Text('run'),
              ),
            ),
          ),
        ),
      );
      await tester.tap(find.text('run'));
      await tester.pumpAndSettle();
      expect(find.text('需要安装工具链扩展包'), findsOneWidget);
      expect(find.textContaining('com.azurekiln.qfli.cpp.toolchain'),
          findsOneWidget);
      expect(find.textContaining('C / C++'), findsOneWidget);
      expect(opened, isEmpty);

      await tester.tap(find.text('关闭'));
      await tester.pumpAndSettle();
      expect(find.text('需要安装工具链扩展包'), findsNothing);
      expect(opened, isEmpty);

      await tester.tap(find.text('run'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('打开 Releases'));
      await tester.pumpAndSettle();
      expect(opened, <String>[kToolchainReleasesUrl]);
      expect(find.text('需要安装工具链扩展包'), findsNothing);
    });
  });

  group('sync with Core catalog', () {
    test('Dart language map covers every Core catalog primary language', () {
      final source = File(
        '../qflistudio-core/lib/interop/src/toolchain_products.g.dart',
      );
      if (!source.existsSync()) return;
      final text = source.readAsStringSync();
      final ids = RegExp(
        r"'androidExtensionId':\s*'([^']+)'",
      ).allMatches(text).map((m) => m.group(1)!).toList();
      final languages = RegExp(
        r"'primaryLanguage':\s*'([^']+)'",
      ).allMatches(text).map((m) => m.group(1)!).toList();
      expect(ids, hasLength(11));
      expect(languages, hasLength(11));
      for (final language in languages) {
        final product = toolchainProductForLanguage(language);
        expect(product, isNotNull, reason: 'missing $language');
        expect(ids, contains(product!.androidExtensionId));
      }
      expect(ToolchainProducts.all.map((p) => p.androidExtensionId).toSet(),
          ids.toSet());
    });

    test('Release link is a well-formed HTTPS URL', () {
      final uri = Uri.parse(kToolchainReleasesUrl);
      expect(uri.scheme, 'https');
      expect(uri.host, 'github.com');
      expect(uri.path, endsWith('/releases'));
    });
  });
}
