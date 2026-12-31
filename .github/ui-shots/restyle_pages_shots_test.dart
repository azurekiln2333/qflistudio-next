// Older pages before and after the restyle, captured with a full, lived-in set of sample data, light and
// dark, so the real UI can be checked against the approved design side by
// side. CI only: QFLI_SCREENSHOTS=1.
//
// The widgets are the real ones, mounted through QfliApp. Only the data is a
// fixture: project folders on disk with real Git repositories (branches,
// unpushed and missing commits), and deterministic harness hosts.
//
//   sample-desktop-{light,dark}-{900x560,1100x700,1200x860,1360x860,1920x1080}
//   sample-phone-{light,dark}[-running|-scrolled]   390x844
//   sample-settings-{light,dark}   1360x860, editor switches on and off
//   sample-{tutorial,examples,tools}-{desktop,phone}-{light,dark}
//
// QFLI_APP_CONTENT may name the main app's assets/content directory, so the
// tutorial captures show the real lessons instead of the short fixture.

import 'dart:convert';
import 'dart:io';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/painting.dart' show debugDisableShadows;
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider_platform_interface/path_provider_platform_interface.dart';
import 'package:qfli_studio_core/app.dart';
import 'package:qfli_studio_core/content/content_repository.dart';
import 'package:qfli_studio_core/github/github_auth_controller.dart';
import 'package:qfli_studio_core/github/github_credential_store.dart';
import 'package:qfli_studio_core/harness/harness_host.dart';
import 'package:qfli_studio_core/harness/hub/harness_hosts.dart';
import 'package:qfli_studio_core/layout/app_form_factor.dart';
import 'package:qfli_studio_core/models/project.dart';
import 'package:qfli_studio_core/pages/home_page.dart';
import 'package:qfli_studio_core/pages/local_content_pages.dart';
import 'package:qfli_studio_core/pages/tools_grid.dart';
import 'package:qfli_studio_core/services/app_paths.dart';
import 'package:qfli_studio_core/services/studio_profile.dart';
import 'package:qfli_studio_core/shell/desktop_home_view.dart';
import 'package:qfli_studio_core/shell/workbench_chrome.dart';
import 'package:qfli_studio_core/shell/workbench_sidebar.dart';
import 'package:qfli_studio_core/store/auth_store.dart';
import 'package:qfli_studio_core/store/project_store.dart';
import 'package:qfli_studio_core/store/settings_store.dart';
import 'package:qfli_studio_core/widgets/tools_browser.dart';
import 'package:qfli_studio_core/community/community_widgets.dart';
import 'package:qfli_studio_core/community/models.dart';
import 'package:qfli_studio_core/editor/editor_page.dart';
import 'package:qfli_studio_core/harness/hub/harness_hub.dart';
import 'package:qfli_studio_core/harness/ui/hub_host_switcher.dart';
import 'package:qfli_studio_core/harness/ui/hub_status.dart';
import 'package:qfli_studio_core/i18n/studio_localizations.dart';
import 'package:qfli_studio_core/pages/about_page.dart';
import 'package:qfli_studio_core/pages/file_history_page.dart';
import 'package:qfli_studio_core/services/file_backup.dart';
import 'package:qfli_studio_core/shell/project_workbench_view.dart';
import 'package:qfli_studio_core/terminal/widgets/shortcut_bar.dart';
import 'package:qfli_studio_core/theme/app_theme.dart';
import 'package:qfli_studio_core/vibe_coding/vibe_agent_facade.dart';
import 'package:qfli_studio_core/workspace/workspace_store.dart';

import '../support/content_catalog_fixture.dart';
import '../support/fake_agent.dart';
import '../support/fake_harness_host.dart';
import '../support/memory_composer_defaults.dart';

final bool _enabled = Platform.environment['QFLI_SCREENSHOTS'] == '1';
const _rootKey = ValueKey('home-sample-root');

/// One sample project. [git] is null for a plain folder.
typedef _Sample = ({
  String name,
  Duration ago,
  bool favorite,
  _Git? git,
  int kilobytes,
});

/// How the sample repository relates to its `origin/main`.
enum _Git { synced, unpushed, behind, noRemote, missing }

const _samples = <_Sample>[
  (
    name: '旅行清单',
    ago: Duration(seconds: 20),
    favorite: true,
    git: _Git.synced,
    kilobytes: 19000,
  ),
  (
    name: '小博客',
    ago: Duration(seconds: 40),
    favorite: false,
    git: _Git.synced,
    kilobytes: 12000,
  ),
  (
    name: '背单词',
    ago: Duration(seconds: 50),
    favorite: false,
    git: _Git.synced,
    kilobytes: 3000,
  ),
  (
    name: '菜谱盒子',
    ago: Duration(days: 1),
    favorite: true,
    git: _Git.unpushed,
    kilobytes: 7400,
  ),
  (
    name: '颜色卡片',
    ago: Duration(days: 1, minutes: 5),
    favorite: false,
    git: _Git.synced,
    kilobytes: 2600,
  ),
  (
    name: '算法练习',
    ago: Duration(days: 1, minutes: 10),
    favorite: false,
    git: _Git.noRemote,
    kilobytes: 40,
  ),
  (
    name: '习惯打卡',
    ago: Duration(days: 1, minutes: 15),
    favorite: false,
    git: _Git.behind,
    kilobytes: 4000,
  ),
  (
    name: '图片压缩',
    ago: Duration(days: 2),
    favorite: false,
    git: _Git.missing,
    kilobytes: 0,
  ),
  (
    name: '电子书架',
    ago: Duration(days: 3),
    favorite: false,
    git: _Git.synced,
    kilobytes: 9600,
  ),
  (
    name: '课程表',
    ago: Duration(days: 3, minutes: 5),
    favorite: false,
    git: _Git.missing,
    kilobytes: 0,
  ),
  (
    name: '备忘录',
    ago: Duration(days: 4),
    favorite: false,
    git: null,
    kilobytes: 30,
  ),
  (
    name: '记账小本',
    ago: Duration(days: 5),
    favorite: true,
    git: _Git.synced,
    kilobytes: 6100,
  ),
  (
    name: '天气墙',
    ago: Duration(days: 5, minutes: 5),
    favorite: true,
    git: _Git.synced,
    kilobytes: 3800,
  ),
  (
    name: '番茄钟',
    ago: Duration(days: 5, minutes: 10),
    favorite: false,
    git: _Git.synced,
    kilobytes: 2200,
  ),
];

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();
  Directory? root;
  PathProviderPlatform? previousPaths;
  StudioProfile? previousProfile;

  setUpAll(() async {
    if (!_enabled) return;
    root = await Directory.systemTemp.createTemp('qfli-home-samples-');
    previousPaths = PathProviderPlatform.instance;
    previousProfile = StudioProfile.current;
    PathProviderPlatform.instance = _Paths(root!.path);
    final content = FixtureContentRepository(await _content());
    StudioProfile.current = StudioProfile(
      id: StudioProductCatalog.qfliStudioKey,
      appTitle: 'QFLIStudioN',
      templates: const [],
      supportedFileExtensions: const ['.dart'],
      entryFileNames: const ['main.dart'],
      productKey: StudioProductCatalog.qfliStudioKey,
      contentRepositoryFactory: () => content,
      // The main app adds one card of its own above the shared tools.
      toolsTabBuilder: (_, onOpenTerminal) => ToolsGrid(
        onOpenTerminal: onOpenTerminal,
        sections: [
          ToolSection(
            title: 'Agents',
            icon: Icons.smart_toy_outlined,
            tools: [
              ToolDefinition(
                icon: Icons.smart_toy_outlined,
                title: 'Agents 会话',
                description: '本机、Herdr 和已绑定电脑的 AI 会话都在编辑器的 Agents 面板里',
                onTap: () {},
              ),
            ],
          ),
        ],
      ),
    );
    await AppPaths.storageDirectory();
    await _loadRealFonts();
  });
  tearDownAll(() async {
    if (!_enabled) return;
    HarnessHosts.overrideForTesting(null);
    StudioProfile.current = previousProfile;
    PathProviderPlatform.instance = previousPaths!;
    if (root != null && root!.existsSync()) {
      await root!.delete(recursive: true);
    }
  });

  void useView(WidgetTester tester) {
    addTearDown(tester.view.reset);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.localeTestValue = const Locale('zh', 'CN');
    addTearDown(tester.platformDispatcher.clearLocaleTestValue);
  }

  for (final theme in ['light', 'dark']) {
    testWidgets('desktop pages, $theme', (tester) async {
      useView(tester);
      tester.view.physicalSize = const Size(1360, 860);
      final fixture = (await tester.runAsync(
        () => _Fixture.create(root!, theme),
      ))!;
      try {
        await _openDesktopHome(tester, fixture, 'desktop-$theme');
        await _tapFirst(
          tester,
          find.byKey(const ValueKey('desktop-project-row-sample-1')),
        );
        await _wait(
          tester,
          () => find.byType(ProjectWorkbenchView).evaluate().isNotEmpty,
          'project-$theme',
        );
        await _settle(tester);
        for (final talk in _talks.values) {
          _say(talk);
        }
        await _settle(tester);
        await _capture(tester, 'restyle-desktop-chat-$theme.png');
        await _tapFirst(tester, find.byKey(ProjectWorkbenchView.codeTabKey));
        await _settle(tester);
        final terminal = find.byKey(const ValueKey('workbench-panel-terminal'));
        if (terminal.evaluate().isNotEmpty) {
          await _tapFirst(tester, terminal);
          await _settle(tester);
        }
        await _capture(tester, 'restyle-desktop-editor-$theme.png');
      } finally {
        await fixture.close(tester);
      }
    }, skip: !_enabled);

    for (final (form, size) in const [
      (AppFormFactor.desktop, Size(1360, 860)),
      (AppFormFactor.phone, Size(390, 844)),
    ]) {
      testWidgets('about, ${form.name}, $theme', (tester) async {
        useView(tester);
        tester.view.physicalSize = size;
        final fixture = (await tester.runAsync(
          () => _Fixture.create(root!, theme),
        ))!;
        try {
          if (form == AppFormFactor.desktop) {
            await _openDesktopHome(tester, fixture, 'about-$theme');
            await _tapFirst(tester, _activity(WorkbenchActivity.profile));
          } else {
            await tester.pumpWidget(fixture.app(form));
            await _wait(
              tester,
              () =>
                  find.byType(HomePage).evaluate().length == 1 &&
                  find.textContaining('没推送').evaluate().isNotEmpty,
              'about-phone-$theme',
            );
            await _settle(tester);
            await _tapFirst(
              tester,
              find.descendant(
                of: find.byType(NavigationBar),
                matching: find.text('我的'),
              ),
            );
          }
          final entry = find.text('关于 QFLIStudioN');
          await _settle(tester);
          for (var i = 0; i < 12 && entry.evaluate().isEmpty; i++) {
            await tester.dragFrom(
              Offset(size.width / 2, size.height * .7),
              const Offset(0, -250),
            );
            await _settle(tester);
          }
          await _wait(tester, () => entry.evaluate().isNotEmpty, 'profile');
          await _settle(tester);
          await _tapFirst(tester, entry);
          await _wait(
            tester,
            () => find.byType(AboutPage).evaluate().isNotEmpty,
            'about',
          );
          await _settle(tester);
          await _capture(tester, 'restyle-about-${form.name}-$theme.png');
        } finally {
          await fixture.close(tester);
        }
      }, skip: !_enabled);
    }

    for (final talking in [false, true]) {
    testWidgets(talking ? 'phone chat, $theme' : 'phone editor, $theme', (
      tester,
    ) async {
      useView(tester);
      // The built-in chat needs no paired computers around it.
      if (talking) HarnessHosts.overrideForTesting((_) => const []);
      tester.view.physicalSize = const Size(390, 844);
      debugDisableShadows = false;
      final folder = (await tester.runAsync(() async {
        final folder = await root!.createTemp('phone-');
        for (final (path, text) in const [
          ('lib/main.dart', _code),
          ('lib/pages/list_page.dart', '// 行李清单\n'),
          ('README.md', '# 旅行清单\n'),
        ]) {
          final file = File(p.join(folder.path, path));
          await file.parent.create(recursive: true);
          await file.writeAsString(text);
        }
        return folder;
      }))!;
      final project = Project.create(name: '旅行清单', path: folder.path);
      final store = ProjectStore();
      final settings = SettingsStore();
      final auth = AuthStore();
      final sessions = MemoryAgentSessionStore();
      late FakeAgentFacade facade;
      final runtime = FakeAgentRuntime(
        sessions: sessions,
        modelOptions: const [
          AgentModelOption(id: 'model-a', label: '模型一'),
        ],
      );
      final live = <(String, AgentLiveStatus)>[
        ('整理旧代码', AgentLiveStatus.idle),
        ('换一张启动图', AgentLiveStatus.finishedUnread),
        ('导出成表格', AgentLiveStatus.failed),
        ('加一个天气提醒', AgentLiveStatus.awaitingApproval),
        ('行李可以按天分组', AgentLiveStatus.running),
      ];
      for (final (title, status) in live) {
        final meta = await sessions.create(project.id, title: title);
        runtime.liveStatuses[meta.id] = status;
        facade = FakeAgentFacade(sessionId: meta.id);
        runtime.facades[meta.id] = facade;
      }
      facade.seed(_messages);
      try {
        await tester.runAsync(
          () => auth.signIn(
            'token',
            const CommunityUser(
              id: 'u1',
              username: 'demo',
              nickname: 'Demo',
              bio: '',
              avatarColor: '#0F7E60',
              points: 0,
              checkinStreak: 0,
              provider: 'local',
            ),
          ),
        );
        await tester.pumpWidget(
          _page(
            theme,
            EditorPage(
              project: project,
              auth: auth,
              store: store,
              settings: settings,
              initialOpenPath: p.join(folder.path, 'lib', 'main.dart'),
              agentRuntime: runtime,
              composerDefaults: MemoryComposerDefaults(),
              agentEnabled: true,
            ),
          ),
        );
        await _calm(tester);
        if (!talking) await _shot(tester, 'restyle-phone-editor-$theme.png');
        if (talking) {
          await tester.tap(find.byTooltip('打开 Agent 面板').first);
          await _calm(tester);
        }
        await tester.tap(find.byTooltip('打开文件树').first);
        await _calm(tester);
        if (!talking) await _shot(tester, 'restyle-phone-files-$theme.png');
        final toggle = find.byKey(
          const ValueKey('editor-sidebar-section-switch'),
        );
        if (toggle.evaluate().isNotEmpty) {
          await tester.tap(toggle.first);
          await _calm(tester);
        }
        if (!talking) {
          await _shot(tester, 'restyle-phone-sessions-$theme.png');
          return;
        }
        await tester.tap(find.text('行李可以按天分组').first);
        await _calm(tester);
        final input = find.byKey(const ValueKey('composer-input'));
        if (input.evaluate().isEmpty) {
          await _shot(tester, 'restyle-phone-chat-debug-$theme.png');
        }
        await tester.enterText(
          input,
          '再加一个「全部收拾好」的按钮',
        );
        await _calm(tester);
        await _shot(tester, 'restyle-phone-chat-$theme.png');
        facade.seedError(message: '连不上模型服务，检查一下网络。');
        await _calm(tester);
        await _shot(tester, 'restyle-phone-chat-error-$theme.png');
      } finally {
        debugDisableShadows = true;
        await tester.pumpWidget(const SizedBox.shrink());
        await _calm(tester);
        while (tester.takeException() != null) {}
        store.dispose();
        settings.dispose();
        auth.dispose();
      }
    }, skip: !_enabled);
    }

    testWidgets('phone history, $theme', (tester) async {
      useView(tester);
      tester.view.physicalSize = const Size(390, 844);
      final file = (await tester.runAsync(() async {
        final folder = await root!.createTemp('history-');
        FileBackup.baseOverride = folder.path;
        final file = File(p.join(folder.path, 'work', 'main.dart'));
        await file.parent.create(recursive: true);
        for (var i = 0; i < 3; i++) {
          await file.writeAsString(_code * (i + 4));
          await FileBackup.backupBeforeOverwrite(file, projectName: '旅行清单');
          await Future<void>.delayed(const Duration(milliseconds: 20));
        }
        return file;
      }))!;
      addTearDown(() => FileBackup.baseOverride = null);
      await tester.pumpWidget(
        _page(
          theme,
          FileHistoryPage(
            originalPath: file.path,
            projectName: '旅行清单',
            projectPath: file.parent.path,
            onOpenVersion: (_, _) {},
            onRestored: () async {},
          ),
        ),
      );
      await _calm(tester);
      await _shot(tester, 'restyle-phone-history-$theme.png');
      await tester.pumpWidget(const SizedBox.shrink());
      await tester.pump();
    }, skip: !_enabled);

    testWidgets('phone small parts, $theme', (tester) async {
      useView(tester);
      tester.view.physicalSize = const Size(390, 844);
      final hosts = [
        FakeHarnessHost(
          id: 'local',
          label: '家里的电脑',
          kind: HarnessHostKind.local,
        ),
        FakeHarnessHost(
          id: 'vps',
          label: '我的 VPS',
          kind: HarnessHostKind.remote,
          initialState: HarnessHostState.connecting,
        ),
        FakeHarnessHost(
          id: 'office',
          label: '公司的电脑',
          kind: HarnessHostKind.remote,
          initialState: HarnessHostState.offline,
        ),
      ];
      final hub = HarnessHub(hosts: hosts, desktop: true);
      Post post(String id, String type, String title, String status) => Post(
        id: id,
        type: type,
        title: title,
        excerpt: '按天数和目的地排好，出门前照着勾一遍。',
        content: '',
        tags: const ['旅行', '清单'],
        zoneId: 'z',
        zoneName: '作品',
        author: const PostAuthor(
          id: 'a',
          nickname: '小林',
          username: 'lin',
          avatarColor: '#0F7E60',
        ),
        likeCount: 12,
        commentCount: 3,
        liked: true,
        createdAt: '2026-12-30T10:00:00Z',
        status: status,
      );
      await tester.pumpWidget(
        _page(
          theme,
          Scaffold(
            body: SafeArea(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  const SizedBox(height: 24),
                  HubHostSwitcher(hub: hub, onAddComputer: () {}),
                  const SizedBox(height: 16),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 12),
                    child: Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      children: [
                        for (final status in HarnessSessionStatus.values)
                          HarnessStatusChip(status: status),
                      ],
                    ),
                  ),
                  const SizedBox(height: 16),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 12),
                    child: PostCard(
                      post: post('1', 'tutorial', '我做了一个旅行清单', 'published'),
                      onOpen: () {},
                    ),
                  ),
                  const SizedBox(height: 8),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 12),
                    child: PostCard(
                      post: post('2', 'discussion', '大家怎么收拾行李', 'pending'),
                      onOpen: () {},
                    ),
                  ),
                  const Spacer(),
                  ShortcutBar(
                    ctrlActive: true,
                    altActive: false,
                    expanded: true,
                    busy: false,
                    attached: true,
                    onCtrlChanged: (_) {},
                    onAltChanged: (_) {},
                    onExpandedChanged: (_) {},
                    onText: (_) {},
                    onKey: (_) {},
                    onCtrlLetter: (_) {},
                  ),
                ],
              ),
            ),
          ),
        ),
      );
      await _calm(tester);
      await _shot(tester, 'restyle-phone-parts-$theme.png');
      await tester.pumpWidget(const SizedBox.shrink());
      await tester.pump();
      hub.dispose();
    }, skip: !_enabled);
  }
}

const _code = '''
import 'package:flutter/material.dart';

/// 行李清单，按天分组。
class PackingList extends StatelessWidget {
  const PackingList({super.key, required this.days});

  final List<List<String>> days;

  @override
  Widget build(BuildContext context) {
    return ListView(
      children: [
        for (final (i, items) in days.indexed) ...[
          Text('第 \${i + 1} 天'),
          for (final item in items)
            CheckboxListTile(
              title: Text(item),
              value: false,
              onChanged: (_) {},
            ),
        ],
      ],
    );
  }
}
''';

const _messages = <AgentMessageView>[
  AgentMessageView(id: 'm0', role: 'user', text: '行李清单能不能按天分组？'),
  AgentMessageView(
    id: 'm1',
    role: 'reasoning',
    text: '先看现在的列表怎么存，再决定分组放在哪一层。',
    durationMs: 3200,
  ),
  AgentMessageView(
    id: 'm2',
    role: 'tool',
    text: '42 行',
    toolName: 'read_file',
    changedPaths: ['lib/pages/list_page.dart'],
  ),
  AgentMessageView(
    id: 'm3',
    role: 'assistant',
    text: '可以。我把清单按天分成几组，每组有自己的标题，勾选状态不变。',
    aiGenerated: true,
  ),
  AgentMessageView(id: 'm4', role: 'user', text: '好，就这样改。'),
];

/// Opened conversations, so a scene can feed them lines.
final _talks = <String, FakeSessionHandle>{};

FakeSessionHandle _openTalk(String id) => _talks[id] = FakeSessionHandle(
  info: fakeSession(
    hostId: 'local',
    id: id,
    title: id == 'r1' ? '行李可以按天分组' : '加一个天气提醒',
    status: id == 'r1'
        ? HarnessSessionStatus.working
        : HarnessSessionStatus.blocked,
  ),
  terminal: FakeTerminalChannel(),
);

void _say(FakeSessionHandle talk) {
  for (final (i, (role, text)) in const [
    (TranscriptRole.user, '行李清单能不能按天分组？'),
    (TranscriptRole.assistant, '可以。我把清单按天分成几组，每组有自己的标题，勾选状态不变。'),
    (TranscriptRole.tool, '读取 lib/pages/list_page.dart'),
    (TranscriptRole.user, '好，就这样改。'),
    (TranscriptRole.assistant, '改好了，正在跑一遍检查。'),
  ].indexed) {
    talk.addEvent(TranscriptEvent(id: 'e$i', role: role, text: text));
  }
}

/// One page under the app's own theme.
Widget _page(String theme, Widget child) => RepaintBoundary(
  key: _rootKey,
  child: MaterialApp(
    debugShowCheckedModeBanner: false,
    locale: const Locale('zh', 'CN'),
    supportedLocales: StudioLocalizations.supportedLocales,
    localizationsDelegates: const [
      StudioLocalizations.delegate,
      GlobalMaterialLocalizations.delegate,
      GlobalWidgetsLocalizations.delegate,
      GlobalCupertinoLocalizations.delegate,
    ],
    theme: theme == 'light' ? AppTheme.light : AppTheme.dark,
    home: child,
  ),
);

/// Like [_settle], but a layout note from the narrow test view is dropped.
Future<void> _calm(WidgetTester tester) async {
  for (var i = 0; i < 40; i++) {
    await tester.pump(const Duration(milliseconds: 25));
    await tester.runAsync(
      () => Future<void>.delayed(const Duration(milliseconds: 8)),
    );
  }
}

Future<void> _shot(WidgetTester tester, String name) async {
  for (var error = tester.takeException(); error != null;) {
    // ignore: avoid_print
    print('$name: ${'$error'.split('\n').first}');
    error = tester.takeException();
  }
  await _capture(tester, name);
}

/// The main app's lessons when the caller points at them, else the fixture.
Future<ContentCatalog> _content() async {
  final path = Platform.environment['QFLI_APP_CONTENT'];
  if (path == null || path.isEmpty) return fixtureCatalog();
  return ContentCatalog.fromJson(
    tutorialsSource: await File(p.join(path, 'tutorials.json')).readAsString(),
    examplesSource: await File(p.join(path, 'examples.json')).readAsString(),
  );
}

Finder _activity(WorkbenchActivity activity) =>
    find.byKey(WorkbenchSidebar.itemKey(activity));

Future<void> _tapFirst(WidgetTester tester, Finder finder) async {
  await tester.ensureVisible(finder.first);
  await tester.pump();
  await tester.tap(finder.first);
  await tester.pump();
}

/// Mounts the desktop home and waits until its Git reads are done.
Future<void> _openDesktopHome(
  WidgetTester tester,
  _Fixture fixture,
  String scene,
) async {
  await tester.pumpWidget(fixture.app(AppFormFactor.desktop));
  await _wait(
    tester,
    () =>
        find.byType(DesktopHomeView).evaluate().length == 1 &&
        find.text('推送 2 个提交').evaluate().isNotEmpty,
    scene,
  );
  await _settle(tester);
}

/// Both sections of the tutorial page, once their lists are up.
Future<void> _captureTutorial(WidgetTester tester, String suffix) async {
  final filters = find.byKey(const ValueKey('content-level-all'));
  await _wait(tester, () => filters.evaluate().isNotEmpty, 'tutorial-$suffix');
  await _settle(tester);
  await _capture(tester, 'sample-tutorial-$suffix.png');
  await _tapFirst(tester, find.byKey(TutorialCenterPage.examplesSectionKey));
  await _wait(
    tester,
    () => filters.hitTestable().evaluate().isNotEmpty,
    'examples-$suffix',
  );
  await _settle(tester);
  await _capture(tester, 'sample-examples-$suffix.png');
}

Future<void> _tapScope(WidgetTester tester, String scope) async {
  final tab = find.byKey(ValueKey('home-scope-tab-$scope'));
  await tester.ensureVisible(tab);
  await tester.pump();
  await tester.tap(tab);
  await tester.pump();
}

/// Bounded pump loop: the breathing ring keeps the tree alive, so settle with
/// real delays rather than pumpAndSettle.
Future<void> _wait(
  WidgetTester tester,
  bool Function() ready,
  String scene,
) async {
  for (var i = 0; i < 400; i++) {
    await tester.pump(const Duration(milliseconds: 25));
    expect(tester.takeException(), isNull, reason: 'Waiting for $scene');
    if (ready()) return;
    await tester.runAsync(
      () => Future<void>.delayed(const Duration(milliseconds: 10)),
    );
  }
  final texts = find
      .byType(Text)
      .evaluate()
      .map((element) => (element.widget as Text).data)
      .whereType<String>()
      .toSet()
      .join(' | ');
  throw StateError('QFLI_SCREENSHOTS: $scene did not become ready: $texts');
}

Future<void> _settle(WidgetTester tester) async {
  for (var i = 0; i < 60; i++) {
    await tester.pump(const Duration(milliseconds: 32));
    await tester.runAsync(
      () => Future<void>.delayed(const Duration(milliseconds: 10)),
    );
  }
}

Future<void> _capture(WidgetTester tester, String name) async {
  expect(tester.takeException(), isNull, reason: 'Before capture: $name');
  final boundary = tester.renderObject<RenderRepaintBoundary>(
    find.byKey(_rootKey),
  );
  await tester.runAsync(() async {
    final image = await boundary.toImage(pixelRatio: 2);
    try {
      final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
      if (bytes == null) throw StateError('Screenshot encoding failed: $name');
      final file = File(p.join('build', 'screenshots', name));
      await file.parent.create(recursive: true);
      await file.writeAsBytes(
        bytes.buffer.asUint8List(bytes.offsetInBytes, bytes.lengthInBytes),
        flush: true,
      );
    } finally {
      image.dispose();
    }
  });
}

class _Fixture {
  _Fixture._(
    this.directory,
    this.store,
    this.settings,
    this.auth,
    this.github,
    this.workspaces,
  );

  final Directory directory;
  final ProjectStore store;
  final SettingsStore settings;
  final AuthStore auth;
  final GitHubAuthController github;
  final WorkspaceStore workspaces;

  static Future<_Fixture> create(Directory root, String theme) async {
    final directory = await root.createTemp('scene-');
    final now = DateTime.now();
    final projects = <Project>[];
    for (final (index, sample) in _samples.indexed) {
      final path = p.join(directory.path, sample.name);
      await _createFolder(path, sample);
      projects.add(
        Project(
          id: 'sample-${index + 1}',
          name: sample.name,
          path: path,
          createdAt: now.subtract(const Duration(days: 60)),
          lastOpenedAt: now.subtract(sample.ago),
          favorite: sample.favorite,
          language: 'Dart',
        ),
      );
    }
    final registry = File(p.join(directory.path, 'projects.json'));
    await registry.writeAsString(
      jsonEncode({
        'projects': [for (final project in projects) project.toJson()],
      }),
    );

    HarnessSessionInfo session(
      String id,
      String project,
      String title,
      HarnessSessionStatus status,
      Duration ago,
    ) => fakeSession(
      hostId: 'local',
      id: id,
      title: title,
      status: status,
      cwd: p.join(directory.path, project),
      updatedAt: now.subtract(ago),
    );
    const blocked = HarnessSessionStatus.blocked;
    const working = HarnessSessionStatus.working;
    HarnessHosts.overrideForTesting(
      (_) => [
        FakeHarnessHost(
          id: 'local',
          label: '家里的电脑',
          kind: HarnessHostKind.local,
          openHandler: (id) async => _openTalk(id),
          initialSessions: [
            session('w1', '记账小本', '首页加上「本月还能花」', blocked, _seconds(30)),
            session('w2', '天气墙', '加一套深色外观', blocked, _seconds(480)),
            session('w3', '番茄钟', '锁屏后计时不准', blocked, _seconds(1200)),
            session('r1', '旅行清单', '行李可以按天分组', working, _seconds(100)),
            session('s1', '旅行清单', '加一个天气提醒', blocked, _seconds(240)),
            session('s2', '旅行清单', '换一张启动图', HarnessSessionStatus.done, _seconds(900)),
            session('s3', '旅行清单', '整理旧代码', HarnessSessionStatus.idle, _seconds(1800)),
            session('s4', '旅行清单', '导出成表格', HarnessSessionStatus.exited, _seconds(2600)),
            session('r2', '小博客', '文章页加目录', working, _seconds(132)),
            session('r3', '背单词', '错词自动进复习', working, _seconds(365)),
          ],
        ),
        FakeHarnessHost(
          id: 'vps',
          label: '我的 VPS',
          kind: HarnessHostKind.remote,
        ),
        FakeHarnessHost(
          id: 'office',
          label: '公司的电脑',
          kind: HarnessHostKind.remote,
          initialState: HarnessHostState.offline,
        ),
      ],
    );

    final store = ProjectStore(storageFile: registry);
    final settings = SettingsStore(
      storageFile: File(p.join(directory.path, 'settings.json')),
    );
    final auth = AuthStore(
      storageFile: File(p.join(directory.path, 'auth.json')),
    );
    await store.load();
    await settings.load();
    await auth.load();
    await settings.setThemeMode(theme);
    return _Fixture._(
      directory,
      store,
      settings,
      auth,
      GitHubAuthController(credentialStore: _EmptyCredentialStore()),
      WorkspaceStore(root: Directory(p.join(directory.path, 'workspaces'))),
    );
  }

  static Duration _seconds(int value) => Duration(seconds: value);

  static Future<void> _createFolder(String path, _Sample sample) async {
    if (sample.git == _Git.missing) return;
    await Directory(path).create(recursive: true);
    await File(
      p.join(path, 'main.dart'),
    ).writeAsString("void main() => print('${sample.name}');\n");
    await File(
      p.join(path, 'assets.bin'),
    ).writeAsBytes(List.filled(sample.kilobytes * 1024, 7));
    final git = sample.git;
    if (git == null) return;

    Future<void> run(List<String> arguments) async {
      final result = await Process.run(
        'git',
        arguments,
        workingDirectory: path,
        environment: const {
          'GIT_AUTHOR_NAME': 'Sample',
          'GIT_AUTHOR_EMAIL': 'sample@example.invalid',
          'GIT_COMMITTER_NAME': 'Sample',
          'GIT_COMMITTER_EMAIL': 'sample@example.invalid',
        },
      );
      if (result.exitCode != 0) {
        throw StateError('git ${arguments.join(' ')}: ${result.stderr}');
      }
    }

    Future<void> commits(int count) async {
      for (var i = 0; i < count; i++) {
        await run(['commit', '-q', '--allow-empty', '-m', 'Step ${i + 1}']);
      }
    }

    await run(['init', '-q', '-b', 'main']);
    await run(['add', 'main.dart']);
    await run(['commit', '-q', '-m', 'Start']);
    if (git == _Git.noRemote) return;
    await run([
      'remote',
      'add',
      'origin',
      'https://example.invalid/sample/${sample.name.hashCode.abs()}.git',
    ]);
    // A tracking branch without a network: write the remote ref directly.
    if (git == _Git.behind) await commits(3);
    await run(['update-ref', 'refs/remotes/origin/main', 'HEAD']);
    await run(['branch', '-q', '--set-upstream-to=origin/main', 'main']);
    if (git == _Git.behind) await run(['reset', '-q', '--soft', 'HEAD~3']);
    if (git == _Git.unpushed) await commits(2);
  }

  Widget app(AppFormFactor formFactor) {
    // Paint real shadows: the test default draws an outline in their place.
    // [close] puts the default back, which the binding checks after each test.
    debugDisableShadows = false;
    return RepaintBoundary(
      key: _rootKey,
      child: QfliApp(
        store: store,
        auth: auth,
        settings: settings,
        formFactor: formFactor,
        githubController: github,
        workspaceStore: workspaces,
      ),
    );
  }

  Future<void> close(WidgetTester tester) async {
    debugDisableShadows = true;
    FocusManager.instance.primaryFocus?.unfocus();
    await tester.pump();
    await tester.pumpWidget(const SizedBox.shrink());
    await tester.pump();
    var settled = false;
    workspaces.settle().then((_) => settled = true);
    for (var i = 0; i < 400 && !settled; i++) {
      await tester.pump(const Duration(milliseconds: 25));
      await tester.runAsync(
        () => Future<void>.delayed(const Duration(milliseconds: 10)),
      );
    }
    await tester.runAsync(() async {
      settings.dispose();
      auth.dispose();
      store.dispose();
      github.dispose();
      await Future<void>.delayed(const Duration(milliseconds: 200));
      if (directory.existsSync()) await directory.delete(recursive: true);
    });
  }
}

class _EmptyCredentialStore implements GitHubCredentialStore {
  @override
  bool get isAvailable => true;
  @override
  Future<String?> readAccessToken() async => null;
  @override
  Future<void> writeAccessToken(String token) async {}
  @override
  Future<void> deleteAccessToken() async {}
}

class _Paths extends PathProviderPlatform {
  _Paths(this.root);
  final String root;
  @override
  Future<String?> getApplicationSupportPath() async => root;
  @override
  Future<String?> getApplicationDocumentsPath() async => root;
  @override
  Future<String?> getTemporaryPath() async => root;
}

Future<void> _loadRealFonts() async {
  final mono = FontLoader('packages/qfli_studio_core/RobotoMono');
  for (final face in ['Regular', 'Bold', 'Italic', 'BoldItalic']) {
    mono.addFont(
      rootBundle.load('assets/fonts/roboto_mono/static/RobotoMono-$face.ttf'),
    );
  }
  await mono.load();
  await (FontLoader(
    'MaterialIcons',
  )..addFont(rootBundle.load('fonts/MaterialIcons-Regular.otf'))).load();
  await (FontLoader('packages/qfli_studio_core/GoogleSansFlex')..addFont(
        rootBundle.load('assets/fonts/google_sans_flex/GoogleSansFlex.ttf'),
      ))
      .load();
  // Regular and Bold, like the system fonts the app falls back to.
  final faces = [
    for (final weight in ['Regular', 'Bold'])
      File('/usr/share/fonts/opentype/noto/NotoSansCJK-$weight.ttc'),
  ];
  for (final face in faces) {
    if (!face.existsSync()) {
      throw StateError('Install fonts-noto-cjk before screenshot capture');
    }
  }
  for (final family in [
    'monospace',
    'RobotoMono',
    'Roboto',
    'PingFang SC',
    'HarmonyOS Sans SC',
    'Microsoft YaHei',
    'Noto Sans CJK SC',
  ]) {
    final loader = FontLoader(family);
    for (final face in faces) {
      loader.addFont(
        face.readAsBytes().then((bytes) => ByteData.sublistView(bytes)),
      );
    }
    await loader.load();
  }
}
