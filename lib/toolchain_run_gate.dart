/// Missing-extension prompt for the main app's Run entry (PRD 1.2).
///
/// On Android a project language runs in an installed toolchain extension
/// package. When that package is not installed, Run shows an install prompt
/// with the GitHub Releases link and starts no process. This file owns only the
/// pure decision and the small dialog; discovery, signing and launch stay in the
/// host.
library;

import 'package:flutter/material.dart';
import 'package:qfli_studio_core/interop/toolchain_catalog.dart';

/// GitHub Releases index for the main app and its toolchain extensions.
const String kToolchainReleasesUrl =
    'https://github.com/azurekiln2333/qflistudio-next/releases';

/// User-facing name for each primary language in the frozen catalog.
String toolchainLanguageLabel(String language) {
  switch (language.toLowerCase()) {
    case 'cpp':
      return 'C / C++';
    case 'dart':
      return 'Dart';
    case 'go':
      return 'Go';
    case 'java':
      return 'Java';
    case 'json':
      return 'JSON';
    case 'lua':
      return 'Lua';
    case 'note':
      return 'Markdown';
    case 'python':
      return 'Python';
    case 'rust':
      return 'Rust';
    case 'sql':
      return 'SQL';
    case 'web':
    case 'html':
    case 'css':
      return 'Web';
    default:
      return language;
  }
}

/// Maps an entry file extension to the catalog primary language, or null when
/// no extension owns it. `.c`/`.h`/`.cc`/`.cxx`/`.hpp`/`.hh` belong to cpp.
String? toolchainLanguageForExtension(String extension) {
  switch (extension.toLowerCase()) {
    case '.c':
    case '.h':
    case '.cc':
    case '.cpp':
    case '.cxx':
    case '.hpp':
    case '.hh':
      return 'cpp';
    case '.dart':
      return 'dart';
    case '.go':
      return 'go';
    case '.java':
      return 'java';
    case '.json':
      return 'json';
    case '.lua':
      return 'lua';
    case '.md':
    case '.markdown':
      return 'note';
    case '.py':
      return 'python';
    case '.rs':
      return 'rust';
    case '.sql':
      return 'sql';
    case '.html':
    case '.htm':
    case '.css':
      return 'web';
    default:
      return null;
  }
}

/// The extension row that owns [language], matched by the catalog's primary
/// language or any additional declared language. Identity only.
ToolchainProduct? toolchainProductForLanguage(String language) {
  final key = language.trim().toLowerCase();
  if (key.isEmpty) return null;
  for (final product in ToolchainProducts.all) {
    if (product.primaryLanguage == key) return product;
  }
  final alias = key == 'c' || key == 'c++' || key == 'hpp'
      ? 'cpp'
      : key == 'markdown'
      ? 'note'
      : key == 'html' || key == 'css'
      ? 'web'
      : null;
  if (alias == null) return null;
  for (final product in ToolchainProducts.all) {
    if (product.primaryLanguage == alias) return product;
  }
  return null;
}

/// What the Run entry should do before any process starts.
sealed class ToolchainRunAvailability {
  const ToolchainRunAvailability();
}

/// The extension for the project language is installed; the host may run it.
final class ToolchainRunReady extends ToolchainRunAvailability {
  const ToolchainRunReady(this.product);
  final ToolchainProduct product;
}

/// The extension is not installed. Show [message] with [releasesUrl] and start
/// no process.
final class ToolchainRunInstallRequired extends ToolchainRunAvailability {
  const ToolchainRunInstallRequired({
    required this.product,
    required this.message,
    this.releasesUrl = kToolchainReleasesUrl,
  });
  final ToolchainProduct product;
  final String message;
  final String releasesUrl;
}

/// The project language has no catalog extension at all; Run is not offered.
final class ToolchainRunUnsupported extends ToolchainRunAvailability {
  const ToolchainRunUnsupported(this.language);
  final String language;
}

/// Resolves Run availability for [language] from installed extension package
/// IDs as reported by the host's package discovery.
ToolchainRunAvailability toolchainRunAvailability({
  required String language,
  required Set<String> installedExtensionIds,
}) {
  final product = toolchainProductForLanguage(language);
  if (product == null) return ToolchainRunUnsupported(language);
  if (installedExtensionIds.contains(product.androidExtensionId)) {
    return ToolchainRunReady(product);
  }
  return ToolchainRunInstallRequired(
    product: product,
    message: toolchainInstallMessage(product),
  );
}

/// Install prompt text: names the language, the exact package ID and the
/// Releases link.
String toolchainInstallMessage(ToolchainProduct product) =>
    '未安装 ${toolchainLanguageLabel(product.primaryLanguage)} 工具链扩展包'
    '（${product.androidExtensionId}）。'
    '请到 GitHub Releases 下载安装：$kToolchainReleasesUrl';

/// Opens a Releases URL. The host injects the platform opener; the default
/// reports failure so the dialog can show the address instead of pretending.
typedef ToolchainReleasesOpener = Future<bool> Function(String url);

/// Main-app run entry guard for PRD 1.2.
///
/// The project language's toolchain extension is not installed, so Run shows
/// the install prompt with the Releases link and starts no process. Returns true
/// when the link was opened.
Future<bool> showToolchainRunInstallPrompt({
  required BuildContext context,
  required String language,
  ToolchainReleasesOpener? openReleases,
}) {
  final product = toolchainProductForLanguage(language);
  if (product == null) return Future<bool>.value(false);
  return showToolchainPromptDialog(
    context: context,
    product: product,
    openReleases: openReleases,
  );
}

/// Shows the install prompt with a Releases link. Resolves to true when the
/// link was opened, false when the user closed the dialog or opening failed.
Future<bool> showToolchainPromptDialog({
  required BuildContext context,
  required ToolchainProduct product,
  String releasesUrl = kToolchainReleasesUrl,
  ToolchainReleasesOpener? openReleases,
}) async {
  final opened = await showDialog<bool>(
    context: context,
    builder: (dialogContext) {
      return AlertDialog(
        title: const Text('需要安装工具链扩展包'),
        content: Text(
          '未安装 ${toolchainLanguageLabel(product.primaryLanguage)} 工具链扩展包'
          '（${product.androidExtensionId}）。\n'
          '请到 GitHub Releases 下载安装，安装后即可在本机运行。',
        ),
        actions: <Widget>[
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('关闭'),
          ),
          FilledButton(
            onPressed: () async {
              final opener = openReleases;
              final ok = opener == null ? false : await opener(releasesUrl);
              if (!dialogContext.mounted) return;
              Navigator.of(dialogContext).pop(ok);
            },
            child: const Text('打开 Releases'),
          ),
        ],
      );
    },
  );
  return opened ?? false;
}
