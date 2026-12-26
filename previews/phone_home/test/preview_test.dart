import 'dart:io';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:qfli_phone_home_preview/avatar.dart';
import 'package:qfli_phone_home_preview/data.dart';
import 'package:qfli_phone_home_preview/glass.dart';
import 'package:qfli_phone_home_preview/main.dart';
import 'package:qfli_phone_home_preview/settings.dart';
import 'package:qfli_phone_home_preview/tokens.dart';

/// 设了 QFLI_SHOTS_DIR 才写截图。
final String _shots = Platform.environment['QFLI_SHOTS_DIR'] ?? '';
final _boundary = GlobalKey();

Future<void> _font(String family, List<String> files) async {
  final loader = FontLoader(family);
  var found = false;
  for (final path in files) {
    final file = File(path);
    if (!file.existsSync()) continue;
    found = true;
    loader.addFont(
      file.readAsBytes().then((b) => ByteData.sublistView(b)),
    );
  }
  if (found) await loader.load();
}

Future<void> _pump(
  WidgetTester tester, {
  ThemeMode mode = ThemeMode.light,
  bool glass = true,
  double scale = 1,
  Size size = const Size(393, 852),
  bool reduceMotion = false,
  bool settle = true,
  bool loadFails = false,
}) async {
  const ratio = 2.0;
  tester.view
    ..devicePixelRatio = ratio
    ..physicalSize = size * ratio
    ..padding = const FakeViewPadding(top: 59 * ratio, bottom: 34 * ratio)
    ..viewPadding = const FakeViewPadding(top: 59 * ratio, bottom: 34 * ratio);
  tester.platformDispatcher.textScaleFactorTestValue = scale;
  tester.platformDispatcher.accessibilityFeaturesTestValue =
      FakeAccessibilityFeatures(disableAnimations: reduceMotion);
  addTearDown(tester.view.reset);
  addTearDown(tester.platformDispatcher.clearAllTestValues);
  final settings = PreviewSettings()
    ..mode = mode
    ..glass = glass;
  final store = PreviewStore();
  if (loadFails) store.loadFailed = true;
  addTearDown(settings.dispose);
  addTearDown(store.dispose);
  await tester.pumpWidget(
    RepaintBoundary(
      key: _boundary,
      child: PreviewApp(settings: settings, store: store),
    ),
  );
  // 默认等 400 毫秒让首页出来。看加载占位的测试传 settle: false。
  if (settle) await tester.pump(const Duration(milliseconds: 400));
}

Future<void> _settle(WidgetTester tester) async {
  // 环一直在闪，不能用 pumpAndSettle。
  for (var i = 0; i < 6; i++) {
    await tester.pump(const Duration(milliseconds: 100));
  }
}

Future<void> _shot(WidgetTester tester, String name) async {
  if (_shots.isEmpty) return;
  await tester.runAsync(() async {
    final box =
        _boundary.currentContext!.findRenderObject()! as RenderRepaintBoundary;
    final image = await box.toImage(pixelRatio: 2);
    final bytes = await image.toByteData(format: ui.ImageByteFormat.png);
    Directory(_shots).createSync(recursive: true);
    File('$_shots/$name.png').writeAsBytesSync(bytes!.buffer.asUint8List());
  });
}

/// 整页那条竖着滚的列表。筛选条是另一条横着的。
Finder get _page => find.byType(ListView).first;

// 顶栏和多选工具条覆盖列表两端。把要操作的行移到屏幕中间。
Future<void> _reveal(WidgetTester tester, Finder target) async {
  final scroll = find.descendant(of: _page, matching: find.byType(Scrollable)).first;
  tester.state<ScrollableState>(scroll).position.jumpTo(0);
  await tester.pump();
  await tester.scrollUntilVisible(target, 220, scrollable: scroll);
  await Scrollable.ensureVisible(tester.element(target), alignment: .5);
  await _settle(tester);
}

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  test('HarmonyOS defaults to flat color while other platforms default to glass', () {
    expect(QfliGlass.isEnabledByDefaultOn('ohos'), isFalse);
    expect(QfliGlass.isEnabledByDefaultOn('harmonyos'), isFalse);
    expect(QfliGlass.isEnabledByDefaultOn('android'), isTrue);
    expect(QfliGlass.isEnabledByDefaultOn('ios'), isTrue);
    expect(QfliGlass.isEnabledByDefaultOn('windows'), isTrue);
  });

  test('moving a project to the top keeps workspace membership', () {
    final store = PreviewStore();
    addTearDown(store.dispose);
    final project = store.projects.firstWhere((p) => p.name == '颜色卡片');
    store.mergeWorkspace('组合', {'颜色卡片', '菜谱盒子'});
    final expected = {'家用账本', '组合'};
    expect(store.workspaceNamesOf(project).toSet(), expected);
    store.start(project, '检查颜色');
    expect(store.projects.first, same(project));
    expect(store.workspaceNamesOf(project).toSet(), expected);
    store.stopped(project);
    expect(store.workspaceNamesOf(project).toSet(), expected);
  });

  setUpAll(() async {
    await _font('GSF', ['fonts/GoogleSansFlex-subset.ttf']);
    await _font('RM', ['fonts/RobotoMono-subset.ttf']);
    await _font('Noto Sans SC', [
      '/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc',
      '/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc',
    ]);
  });

  for (final mode in [ThemeMode.light, ThemeMode.dark]) {
    testWidgets('home and details, ${mode.name}', (tester) async {
      await _pump(tester, mode: mode);
      expect(find.text('等你试用'), findsOneWidget);
      await _shot(tester, '${mode.name}-1-home');
      await tester.drag(_page, const Offset(0, -700));
      await _settle(tester);
      await _shot(tester, '${mode.name}-2-scrolled');
      await tester.scrollUntilVisible(
        find.byTooltip('菜谱盒子的详情'),
        200,
        scrollable: find
            .descendant(of: _page, matching: find.byType(Scrollable))
            .first,
      );
      // 找到以后会贴着顶，往回拉一点，别让顶栏盖住。
      await tester.drag(_page, const Offset(0, 300));
      await _settle(tester);
      await _shot(tester, '${mode.name}-3-list');
      await tester.tap(find.byTooltip('菜谱盒子的详情'));
      await _settle(tester);
      expect(find.text('哪些设备有'), findsOneWidget);
      await _shot(tester, '${mode.name}-4-details');
    });
  }

  testWidgets('flat fallback', (tester) async {
    await _pump(tester, glass: false);
    await tester.drag(_page, const Offset(0, -700));
    await _settle(tester);
    expect(find.byType(BackdropFilter), findsNothing);
    await _shot(tester, 'flat-scrolled');
  });

  testWidgets('settings and new item sheet', (tester) async {
    await _pump(tester);
    // 默认离线，「说件事」要网，先点离线行连上。
    await tester.tap(find.text('离线，显示 14:20 的清单'));
    await _settle(tester);
    await tester.tap(find.byTooltip('说件事'));
    await _settle(tester);
    await _shot(tester, 'light-5-say');
    await tester.enterText(find.byType(TextField).last, '加一个搜索');
    await tester.pump();
    await tester.tap(find.text('开始做'));
    await _settle(tester);
    await tester.tap(find.text('我的'));
    await _settle(tester);
    expect(find.text('圆角'), findsOneWidget);
    await _shot(tester, 'light-6-settings');
  });

  testWidgets('filter and search', (tester) async {
    await _pump(tester);
    await tester.tap(find.textContaining('没推送'));
    await _settle(tester);
    expect(find.text('菜谱盒子'), findsOneWidget);
    expect(find.text('记账小本'), findsNothing);
    await tester.tap(find.text('全部'));
    // 搜索藏在顶栏的搜索按钮后面，先点开。
    await tester.tap(find.byTooltip('搜索'));
    await _settle(tester);
    await tester.enterText(find.byType(TextField).first, '没有的名字');
    await _settle(tester);
    expect(find.text('没有叫这个的项目'), findsOneWidget);
  });

  testWidgets('switch between projects and workspaces', (tester) async {
    await _pump(tester);
    expect(find.text('等你试用'), findsWidgets);
    await tester.tap(find.text('工作区'));
    await _settle(tester);
    // 等你段让位给三个工作区。
    expect(find.text('家用账本'), findsOneWidget);
    expect(find.text('旅行出行'), findsOneWidget);
    expect(find.text('日常记录'), findsOneWidget);
    expect(find.text('等你试用'), findsNothing);
    await _shot(tester, 'light-7-workspaces');
    // 底部导航也有「项目」，点分段那个。
    await tester.tap(find.descendant(
      of: find.byKey(const Key('home-tab-switch')),
      matching: find.text('项目'),
    ));
    await _settle(tester);
    expect(find.text('等你试用'), findsWidgets);
    expect(find.text('家用账本'), findsNothing);
  });

  testWidgets('create from the workspace tab selects projects', (tester) async {
    await _pump(tester);
    await tester.tap(find.text('工作区'));
    await _settle(tester);
    await tester.tap(find.text('新建工作区'));
    await _settle(tester);
    expect(find.text('已选 0 个'), findsOneWidget);
    await tester.tap(find.text('记账小本'));
    await _settle(tester);
    expect(find.text('已选 1 个'), findsOneWidget);
  });

  testWidgets('workspace rows show status and open details', (tester) async {
    await _pump(tester);
    await tester.tap(find.text('工作区'));
    await _settle(tester);
    // 家用账本一件等你、一件在跑，旅行出行两个成员没下载。
    expect(find.text('1 件等你'), findsOneWidget);
    expect(find.text('1 件在跑'), findsNWidgets(2));
    expect(find.text('2 个没下载'), findsOneWidget);
    await tester.tap(find.byTooltip('家用账本的详情'));
    await _settle(tester);
    expect(find.text('打开工作区'), findsOneWidget);
    for (final name in ['改名', '加减成员', '设主项目', '删除']) {
      expect(find.text(name), findsOneWidget);
    }
    // 成员列表里主项目有标记。
    expect(find.textContaining('记账小本  主项目'), findsOneWidget);
    await _shot(tester, 'light-8-workspace-details');
    await tester.tap(find.text('改名'));
    await _settle(tester);
    expect(find.textContaining('预览版不会真的改名'), findsOneWidget);
  });

  testWidgets('project details show which workspaces it is in', (tester) async {
    await _pump(tester);
    // 颜色卡片在「其他」段，也在「家用账本」里。
    await _reveal(tester, find.byTooltip('颜色卡片的详情'));
    await tester.tap(find.byTooltip('颜色卡片的详情'));
    await _settle(tester);
    expect(find.text('在哪些工作区'), findsOneWidget);
    expect(find.text('家用账本'), findsOneWidget);
    await _shot(tester, 'light-9-project-in-workspaces');
    // 点了过去：弹层关掉，直接切到工作区页。
    await tester.tap(find.text('在哪些工作区'));
    await _settle(tester);
    expect(find.text('家用账本'), findsOneWidget);
    expect(find.text('旅行出行'), findsOneWidget);
    expect(find.text('打开工作区'), findsNothing);
    // 回到项目页，算法练习 不在任何工作区，这一行不出现。
    await tester.tap(find.descendant(
      of: find.byKey(const Key('home-tab-switch')),
      matching: find.text('项目'),
    ));
    await _settle(tester);
    await _reveal(tester, find.byTooltip('算法练习的详情'));
    await tester.tap(find.byTooltip('算法练习的详情'));
    await _settle(tester);
    expect(find.text('在哪些工作区'), findsNothing);
  });

  testWidgets('project details keep all eight old actions', (tester) async {
    await _pump(tester);
    await _reveal(tester, find.byTooltip('菜谱盒子的详情'));
    await tester.tap(find.byTooltip('菜谱盒子的详情'));
    await _settle(tester);
    // 底排四个加更多：仓库网页、分享、导出、移除。
    for (final name in ['仓库网页', '分享', '导出', '移除', '更多']) {
      expect(find.text(name), findsOneWidget);
    }
    // 打开、进项目：大按钮。收藏：星。
    expect(find.text('进项目'), findsOneWidget);
    expect(find.byTooltip('取消收藏'), findsOneWidget);
    // 更多里接住剩下三个：在文件管理器显示、缓存、清缓存。
    await tester.tap(find.text('更多'));
    await _settle(tester);
    for (final name in ['在文件管理器显示', '缓存', '清缓存']) {
      expect(find.text(name), findsOneWidget);
    }
    await _shot(tester, 'light-10-more-actions');
  });

  testWidgets('opening a workspace with missing members asks first', (tester) async {
    await _pump(tester);
    await tester.tap(find.text('工作区'));
    await _settle(tester);
    await tester.tap(find.byTooltip('旅行出行的详情'));
    await _settle(tester);
    await tester.tap(find.text('打开工作区'));
    await _settle(tester);
    // 两个成员没下载，先列出来，给两条路。
    expect(find.text('打开前先下载'), findsOneWidget);
    expect(find.text('图片压缩、课程表还没下载。'), findsOneWidget);
    expect(find.text('下载后打开'), findsOneWidget);
    expect(find.text('先开已有的'), findsOneWidget);
    await _shot(tester, 'light-11-open-missing');
  });

  testWidgets('offline line shows the designed sentence', (tester) async {
    await _pump(tester);
    // 预览固定演示断网状态，文案跟设计原句一致。
    expect(find.text('离线，显示 14:20 的清单'), findsOneWidget);
    await _shot(tester, 'light-12-offline');
    // 本机项目照常显示，等你段还在。
    expect(find.text('等你试用'), findsWidgets);
  });

  testWidgets('offline disables network buttons, tapping the line goes back online', (tester) async {
    await _pump(tester);
    // 菜谱盒子有两个提交没推送，行上带「推送 2」。先滚到。
    await _reveal(tester, find.text('菜谱盒子'));
    // 离线时需要网的按钮禁用。
    FilledButton push() => tester.widget<FilledButton>(
      find.ancestor(of: find.text('推送 2'), matching: find.byType(FilledButton)),
    );
    expect(push().onPressed, isNull);
    await _shot(tester, 'light-15-offline-disabled');
    // 点离线行恢复网络，按钮可点。
    await _reveal(tester, find.text('离线，显示 14:20 的清单'));
    await tester.tap(find.text('离线，显示 14:20 的清单'));
    await _settle(tester);
    expect(find.text('离线，显示 14:20 的清单'), findsNothing);
    await _reveal(tester, find.text('菜谱盒子'));
    expect(push().onPressed, isNotNull);
    // 再点回到离线，又禁用。
    await _reveal(tester, find.text('已连上，清单是最新的'));
    await tester.tap(find.text('已连上，清单是最新的'));
    await _reveal(tester, find.text('菜谱盒子'));
    await _settle(tester);
    expect(push().onPressed, isNull);
  });

  testWidgets('offline disables the AI and clone entries, local ones stay', (tester) async {
    await _pump(tester);
    // AI 主按钮「说件事」要网，离线禁用。
    expect(find.byTooltip('说件事'), findsOneWidget);
    FloatingActionButton fab() => tester.widget<FloatingActionButton>(
      find.ancestor(of: find.byTooltip('说件事'), matching: find.byType(FloatingActionButton)),
    );
    expect(fab().onPressed, isNull);
    // 让它改测试要网，离线禁用。「先停下」是本机操作，不受影响。
    await _reveal(tester, find.text('让它改测试'));
    FilledButton fix() => tester.widget<FilledButton>(
      find.ancestor(of: find.text('让它改测试'), matching: find.byType(FilledButton)),
    );
    expect(fix().onPressed, isNull);
    FilledButton stop() => tester.widget<FilledButton>(
      find.ancestor(of: find.text('先停下'), matching: find.byType(FilledButton)),
    );
    expect(stop().onPressed, isNotNull);
    // 菜单里克隆和刷新要网，其余是本机操作。
    await tester.tap(find.byTooltip('菜单'));
    await _settle(tester);
    await _shot(tester, 'light-18-offline-menu');
    bool enabled(String name) => tester
        .widgetList<InkWell>(
          find.ancestor(of: find.text(name), matching: find.byType(InkWell)),
        )
        .first
        .onTap !=
        null;
    expect(enabled('克隆 Git 仓库'), isFalse);
    expect(enabled('刷新'), isFalse);
    expect(enabled('新建项目'), isTrue);
    expect(enabled('打开这台手机上的文件夹'), isTrue);
    expect(enabled('导入 .qsz 项目包'), isTrue);
    expect(enabled('选择'), isTrue);
    // 收起菜单，连上网络，全部恢复。
    await tester.tapAt(const Offset(20, 20));
    await _settle(tester);
    await _reveal(tester, find.text('离线，显示 14:20 的清单'));
    await tester.tap(find.text('离线，显示 14:20 的清单'));
    await _settle(tester);
    expect(fab().onPressed, isNotNull);
    await _reveal(tester, find.text('让它改测试'));
    expect(fix().onPressed, isNotNull);
  });

  testWidgets('offline disabled buttons read as disabled to screen readers', (tester) async {
    await _pump(tester);
    final semantics = tester.ensureSemantics();
    await _reveal(tester, find.text('让它改测试'));
    // 拿按钮自己的 Semantics 节点，看 isEnabled 旗标。
    bool disabled(String label) {
      final button = find.ancestor(
        of: find.text(label),
        matching: find.byType(FilledButton),
      );
      return !tester.getSemantics(button).hasFlag(ui.SemanticsFlag.isEnabled);
    }
    // 离线：AI 活报成不可用，本机活报成可用。
    expect(disabled('让它改测试'), isTrue);
    expect(disabled('先停下'), isFalse);
    await _shot(tester, 'light-19-offline-semantics');
    // 连上：两个都报成可用。
    await _reveal(tester, find.text('离线，显示 14:20 的清单'));
    await tester.tap(find.text('离线，显示 14:20 的清单'));
    await _settle(tester);
    await _reveal(tester, find.text('让它改测试'));
    expect(disabled('让它改测试'), isFalse);
    expect(disabled('先停下'), isFalse);
    semantics.dispose();
  });

  testWidgets('merge asks for a workspace name, cancel keeps selection', (tester) async {
    await _pump(tester);
    await _reveal(tester, find.text('菜谱盒子'));
    await tester.longPress(find.text('菜谱盒子'));
    await _settle(tester);
    await _reveal(tester, find.text('颜色卡片'));
    await tester.tap(find.text('颜色卡片'));
    await _settle(tester);
    await tester.tap(find.text('合成工作区'));
    await _settle(tester);
    // 先问名字，不是直接建。
    expect(find.text('给这个工作区起个名字'), findsOneWidget);
    await _shot(tester, 'light-16-name-workspace');
    // 取消：不建，回到多选，选择还在。
    await tester.tap(find.text('取消'));
    await _settle(tester);
    expect(find.text('给这个工作区起个名字'), findsNothing);
    expect(find.text('已选 2 个'), findsOneWidget);
    // 再合成，输入名字，确认。
    await tester.tap(find.text('合成工作区'));
    await _settle(tester);
    await tester.enterText(find.byType(TextField).first, '周末两件套');
    await tester.pump();
    await tester.tap(find.text('确认'));
    await _settle(tester);
    // 建好了，退多选，切到工作区页，新名字在。
    expect(find.text('已选 2 个'), findsNothing);
    expect(find.text('周末两件套'), findsOneWidget);
    expect(find.text('家用账本'), findsOneWidget);
    await _shot(tester, 'light-17-named-workspace');
  });

  testWidgets('fab hides while search is open', (tester) async {
    await _pump(tester);
    expect(find.byTooltip('说件事'), findsOneWidget);
    await tester.tap(find.byTooltip('搜索'));
    await _settle(tester);
    expect(find.byTooltip('说件事'), findsNothing);
    await tester.binding.handlePopRoute();
    await _settle(tester);
    expect(find.byTooltip('说件事'), findsOneWidget);
  });

  testWidgets('search opens from the title bar and system back closes it', (tester) async {
    await _pump(tester);
    // 平时没有搜索框，标题在。
    expect(find.byType(TextField), findsNothing);
    expect(find.text('QFLIStudioN'), findsOneWidget);
    await tester.tap(find.byTooltip('搜索'));
    await _settle(tester);
    expect(find.byType(TextField), findsOneWidget);
    expect(find.text('QFLIStudioN'), findsNothing);
    // 系统返回键关掉搜索，不是退出页面。
    await tester.binding.handlePopRoute();
    await _settle(tester);
    expect(find.byType(TextField), findsNothing);
    expect(find.text('QFLIStudioN'), findsOneWidget);
    // 再打开，输入过滤，返回键先清掉搜索再还原列表。
    await tester.tap(find.byTooltip('搜索'));
    await _settle(tester);
    await tester.enterText(find.byType(TextField).first, '记账');
    await _settle(tester);
    expect(find.text('记账小本'), findsOneWidget);
    expect(find.text('菜谱盒子'), findsNothing);
    await tester.binding.handlePopRoute();
    await _settle(tester);
    expect(find.byType(TextField), findsNothing);
    await _reveal(tester, find.text('菜谱盒子'));
    expect(find.text('菜谱盒子'), findsOneWidget);
  });

  testWidgets('long press enters multi-select, system back exits first', (tester) async {
    await _pump(tester);
    // 菜谱盒子在「其他」段靠后，先滚到。
    await _reveal(tester, find.text('菜谱盒子'));
    // 长按项目行：这一行先选上，顶栏换成已选数，操作条从底下上来。
    await tester.longPress(find.text('菜谱盒子'));
    await _settle(tester);
    expect(find.text('已选 1 个'), findsOneWidget);
    expect(find.text('合成工作区'), findsOneWidget);
    // 只选一个时操作条里有「详情」。
    expect(find.text('详情'), findsOneWidget);
    await _shot(tester, 'light-13-multi-select');
    // 返回栈：多选在搜索和页面之前先退。
    await tester.binding.handlePopRoute();
    await _settle(tester);
    expect(find.text('已选 1 个'), findsNothing);
    expect(find.text('QFLIStudioN'), findsOneWidget);
  });

  testWidgets('filter order sheet reorders, keeps order, and resets', (tester) async {
    await _pump(tester);
    // 筛条原本第一项是「全部」。
    final chips = find.descendant(
      of: find.byKey(const Key('home-filter-chips')),
      matching: find.byType(FilterChip),
    );
    expect(
      tester.widget<FilterChip>(chips.first).label,
      isA<Text>().having((t) => t.data, 'label', '全部'),
    );
    // 菜单「调整筛选顺序」打开排序层。
    await tester.tap(find.byTooltip('菜单'));
    await _settle(tester);
    await tester.tap(find.text('调整筛选顺序'));
    await _settle(tester);
    expect(find.text('调整筛选顺序'), findsOneWidget);
    await _shot(tester, 'light-21-filter-order');
    // 键盘可达入口：把「没下载」上移一位，到「没备份」前面。
    await tester.tap(find.byTooltip('没下载上移'));
    await _settle(tester);
    // 关掉再打开，顺序保持。
    await tester.tap(find.text('完成'));
    await _settle(tester);
    await tester.tap(find.byTooltip('菜单'));
    await _settle(tester);
    await tester.tap(find.text('调整筛选顺序'));
    await _settle(tester);
    // 排序层里「没下载」现在在「没备份」上面。
    final rows = find.descendant(
      of: find.byKey(const Key('filter-order-list')),
      matching: find.byType(Text),
    );
    final labels = tester.widgetList<Text>(rows).map((t) => t.data).toList();
    expect(labels.indexOf('没下载'), lessThan(labels.indexOf('没备份')));
    await tester.tap(find.text('完成'));
    await _settle(tester);
    // 筛条跟着新顺序：「没下载」在「没备份」前。chip 带计数，比名字开头。
    final chipLabels = tester
        .widgetList<FilterChip>(chips)
        .map((c) => (c.label as Text).data!)
        .toList();
    int chipAt(String name) =>
        chipLabels.indexWhere((l) => l.startsWith(name));
    expect(chipAt('没下载'), lessThan(chipAt('没备份')));
    // 「没下载」筛选项实际作用：只剩没下载的项目。chip 带计数，用包含匹配。
    final missingChip = find.descendant(of: chips, matching: find.textContaining('没下载'));
    await Scrollable.ensureVisible(tester.element(missingChip), alignment: .5);
    await _settle(tester);
    await tester.tap(missingChip);
    await _settle(tester);
    expect(find.text('菜谱盒子'), findsNothing);
    expect(find.text('图片压缩'), findsOneWidget);
    expect(find.text('旅行清单'), findsNothing);
    // 恢复默认。
    final chipsScroll = find.descendant(
      of: find.byKey(const Key('home-filter-chips')),
      matching: find.byType(Scrollable),
    );
    await tester.drag(chipsScroll, const Offset(600, 0));
    await _settle(tester);
    expect(find.text('全部'), findsOneWidget);
    await _settle(tester);
    await tester.tap(find.text('全部'));
    await _settle(tester);
    await tester.tap(find.byTooltip('菜单'));
    await _settle(tester);
    await tester.tap(find.text('调整筛选顺序'));
    await _settle(tester);
    await tester.tap(find.text('恢复默认'));
    await _settle(tester);
    await tester.tap(find.text('完成'));
    await _settle(tester);
    final reset = tester
        .widgetList<FilterChip>(chips)
        .map((c) => (c.label as Text).data!)
        .toList();
    expect(reset.first, '全部');
    int resetAt(String name) => reset.indexWhere((l) => l.startsWith(name));
    expect(resetAt('没备份'), lessThan(resetAt('没下载')));
  });

  testWidgets('filter by language and by GitHub account', (tester) async {
    await _pump(tester);
    void selectHomeFilter(String prefix) {
      final chip = tester.widgetList<FilterChip>(find.byType(FilterChip)).firstWhere(
        (candidate) =>
            (candidate.label as Text).data?.startsWith(prefix) ?? false,
      );
      chip.onSelected!.call(true);
    }
    // 筛选条里有「语言」和「GitHub 账号」两个本地化标签。先横滚进屏。
    final chipsRow = find.byKey(const Key('home-filter-chips'));
    final chipsScroll = find.descendant(
      of: chipsRow,
      matching: find.byType(Scrollable),
    );
    await tester.dragUntilVisible(
      find.text('语言'),
      chipsScroll,
      const Offset(-120, 0),
    );
    await _settle(tester);
    expect(find.descendant(of: chipsRow, matching: find.text('语言')), findsOneWidget);
    expect(
      find.descendant(of: chipsRow, matching: find.text('GitHub 账号')),
      findsOneWidget,
    );
    // 选语言：Dart。chip 打开取值层。
    tester
        .widget<FilterChip>(find.widgetWithText(FilterChip, '语言'))
        .onSelected!
        .call(true);
    await _settle(tester);
    expect(find.text('按语言筛'), findsOneWidget);
    await _shot(tester, 'light-22-language-values');
    await tester.tap(find.text('Dart'));
    await _settle(tester);
    // chip 换成选中的值并带计数，列表只剩 Dart 项目。
    expect(
      find.descendant(of: chipsRow, matching: find.textContaining('Dart')),
      findsOneWidget,
    );
    expect(find.text('颜色卡片'), findsNothing);
    expect(find.text('记账小本'), findsOneWidget);
    // 换一个值：Python。列表跟着换。
    selectHomeFilter('Dart');
    await _settle(tester);
    await tester.tap(find.text('Python'));
    await _settle(tester);
    expect(find.text('算法练习'), findsNothing);
    expect(find.text('查询练习'), findsOneWidget);
    // 空结果：Kotlin 没有项目，出空态。
    selectHomeFilter('Python');
    await _settle(tester);
    await tester.tap(find.text('Kotlin'));
    await _settle(tester);
    expect(find.text('这里现在是空的'), findsOneWidget);
    // 清除回全部。
    selectHomeFilter('Kotlin');
    await _settle(tester);
    await tester.tap(find.text('不限'));
    await _settle(tester);
    expect(find.text('等你试用'), findsWidgets);
    // 按 GitHub 账号筛：qfli-studio 只留它的项目。先横滚回 chip。
    await tester.dragUntilVisible(
      find.text('GitHub 账号'),
      chipsScroll,
      const Offset(-120, 0),
    );
    tester
        .widget<FilterChip>(find.widgetWithText(FilterChip, 'GitHub 账号'))
        .onSelected!
        .call(true);
    await _settle(tester);
    expect(find.text('按 GitHub 账号筛'), findsOneWidget);
    await tester.tap(find.text('qfli-studio'));
    await _settle(tester);
    expect(find.text('记账小本'), findsNothing);
    expect(find.text('电子书架'), findsOneWidget);
    // 恢复全部。
    selectHomeFilter('qfli-studio');
    await _settle(tester);
    await tester.tap(find.text('不限'));
    await _settle(tester);
    expect(find.text('等你试用'), findsWidgets);
  });

  testWidgets('filter order by drag equals by buttons', (tester) async {
    List<String> sheetLabels() => tester
        .widgetList<Text>(
          find.descendant(
            of: find.byKey(const Key('filter-order-list')),
            matching: find.byType(Text),
          ),
        )
        .map((t) => t.data)
        .whereType<String>()
        .toList();

    // 第一遍：只用按钮，把「没下载」上移一位。
    await _pump(tester);
    await tester.tap(find.byTooltip('菜单'));
    await _settle(tester);
    await tester.tap(find.text('调整筛选顺序'));
    await _settle(tester);
    await tester.tap(find.byTooltip('没下载上移'));
    await _settle(tester);
    final byButtons = sheetLabels();
    expect(byButtons.indexOf('没下载'), lessThan(byButtons.indexOf('没备份')));
    await tester.tap(find.text('恢复默认'));
    await _settle(tester);
    // 第二遍：同一个移动，用拖动完成（向上拖一行）。
    final dragHandle = find.byTooltip('按住拖动没下载');
    final gesture = await tester.startGesture(tester.getCenter(dragHandle));
    await tester.pump(const Duration(milliseconds: 500));
    await gesture.moveBy(const Offset(0, -40));
    await tester.pump(const Duration(milliseconds: 250));
    await gesture.moveBy(const Offset(0, -80));
    await tester.pump(const Duration(milliseconds: 100));
    await gesture.up();
    await _settle(tester);
    final byDrag = sheetLabels();
    // 两条路得出同一个顺序。
    expect(byDrag, byButtons);
    await _shot(tester, 'light-23-filter-order-drag');
  });

  testWidgets('reduced motion: ring stays solid, multi-select bar appears at once', (tester) async {
    await _pump(tester, reduceMotion: true);
    // 在跑的项目环还在， painter 知道自己要画实色不闪。
    await _reveal(tester, find.text('小博客'));
    final paints = tester
        .widgetList<CustomPaint>(find.byType(CustomPaint))
        .where((c) => c.painter is LoopRingPainter)
        .toList();
    expect(paints, isNotEmpty);
    for (final paint in paints) {
      expect((paint.painter! as LoopRingPainter).reduced, isTrue);
    }
    await _shot(tester, 'light-24-reduced-motion');
    // 长按进多选：顶栏和操作条直接换，没有位移动画。
    await _reveal(tester, find.text('菜谱盒子'));
    await tester.longPress(find.text('菜谱盒子'));
    await tester.pump();
    // 一帧之后内容就已经在，不等 enter 动画。
    expect(find.text('已选 1 个'), findsOneWidget);
    expect(find.text('合成工作区'), findsOneWidget);
  });

  testWidgets('first load shows grey placeholders, not a spinner', (tester) async {
    // 不开 400 毫秒等待，开泵第一帧就应该是占位。
    await _pump(tester, settle: false);
    // 5 行灰色占位，没有转圈。
    expect(find.byKey(const Key('loading-placeholder')), findsOneWidget);
    expect(find.byType(CircularProgressIndicator), findsNothing);
    expect(find.byType(LinearProgressIndicator), findsNothing);
    await _shot(tester, 'light-25-loading');
    // 600 毫秒后出真列表。
    await tester.pump(const Duration(milliseconds: 600));
    await _settle(tester);
    expect(find.byKey(const Key('loading-placeholder')), findsNothing);
    expect(find.text('等你试用'), findsWidgets);
  });

  testWidgets('notice states: sync off, GitHub expired, repos not granted', (tester) async {
    await _pump(tester);
    // 先点离线行连上：优先级里没网排在同步关着前面，连着才看得见后两条。
    await tester.tap(find.text('离线，显示 14:20 的清单'));
    await _settle(tester);
    // 设置页演示开关切提示状态。打开「我的」，点演示按钮（初始显示「无」）。
    await tester.tap(find.text('我的'));
    await _settle(tester);
    await tester.tap(find.widgetWithText(FilledButton, '无'));
    await _settle(tester);
    // 同步关着。
    await tester.tap(find.text('项目同步没开'));
    await _settle(tester);
    await tester.tap(find.descendant(
      of: find.byType(NavigationBar),
      matching: find.text('项目'),
    ));
    await _settle(tester);
    expect(find.text('项目同步没开，新改动只留在这台设备'), findsOneWidget);
    expect(find.text('打开'), findsOneWidget);
    await _shot(tester, 'light-26-sync-off');
    // GitHub 过期。
    await tester.tap(find.text('我的'));
    await _settle(tester);
    await tester.tap(find.widgetWithText(FilledButton, '项目同步没开'));
    await _settle(tester);
    await tester.tap(find.text('GitHub 登录过期'));
    await _settle(tester);
    await tester.tap(find.descendant(
      of: find.byType(NavigationBar),
      matching: find.text('项目'),
    ));
    await _settle(tester);
    expect(find.text('GitHub 登录过期了'), findsOneWidget);
    expect(find.text('重新登录'), findsOneWidget);
    // 清单不消失。
    expect(find.text('等你试用'), findsWidgets);
    await _shot(tester, 'light-27-github-expired');
    // 没授权到仓库。
    await tester.tap(find.text('我的'));
    await _settle(tester);
    await tester.tap(find.widgetWithText(FilledButton, 'GitHub 登录过期'));
    await _settle(tester);
    await tester.tap(find.text('还没选仓库'));
    await _settle(tester);
    await tester.tap(find.descendant(
      of: find.byType(NavigationBar),
      matching: find.text('项目'),
    ));
    await _settle(tester);
    expect(find.text('还没选能用哪些仓库'), findsOneWidget);
    expect(find.text('去授权'), findsOneWidget);
    await _shot(tester, 'light-28-no-repos');
  });

  testWidgets('load failure shows retry, retry recovers the list', (tester) async {
    await _pump(tester, loadFails: true);
    // 加载完了是失败块，不是清单。
    expect(find.text('清单没拉下来'), findsOneWidget);
    expect(find.text('重试'), findsOneWidget);
    expect(find.text('等你试用'), findsNothing);
    await _shot(tester, 'light-29-load-failed');
    // 点重试，出清单。
    await tester.tap(find.text('重试'));
    await _settle(tester);
    expect(find.text('清单没拉下来'), findsNothing);
    expect(find.text('等你试用'), findsWidgets);
  });

  testWidgets('menu keeps every old home action with an equivalent entry', (tester) async {
    await _pump(tester);
    await tester.tap(find.byTooltip('菜单'));
    await _settle(tester);
    // 对照 screens.md 第 1 节菜单八项，一项不缺。手机上「添加已有项目」
    // 就是「打开这台手机上的文件夹」（旧的「添加已有项目」只在桌面显示）。
    const items = [
      '新建项目',
      '打开这台手机上的文件夹',
      '克隆 Git 仓库',
      '导入 .qsz 项目包',
      '移除找不到的项目',
      '刷新',
      '选择',
      '调整筛选顺序',
    ];
    for (final name in items) {
      expect(find.text(name), findsOneWidget, reason: '菜单里要有「$name」');
    }
    await _shot(tester, 'light-20-menu-equivalents');
    // 每项都能点出反馈（预览弹提示说明状态，不连真实后端）。
    // 「选择」进多选，这里点另一项验证提示。
    await tester.tap(find.text('新建项目'));
    await _settle(tester);
    expect(find.text('预览版不会真的新建项目'), findsOneWidget);
  });

  testWidgets('menu 选择 enters multi-select with nothing picked', (tester) async {
    await _pump(tester);
    await tester.tap(find.byTooltip('菜单'));
    await _settle(tester);
    await tester.tap(find.text('选择'));
    await _settle(tester);
    expect(find.text('已选 0 个'), findsOneWidget);
    // 点行是勾选，不是进详情。先滚到「其他」段第一行。
    await _reveal(tester, find.text('颜色卡片'));
    await tester.tap(find.text('颜色卡片'));
    await _settle(tester);
    expect(find.text('已选 1 个'), findsOneWidget);
  });

  testWidgets('multi-select two and merge into a workspace', (tester) async {
    await _pump(tester);
    await _reveal(tester, find.text('菜谱盒子'));
    await tester.longPress(find.text('菜谱盒子'));
    await _settle(tester);
    // 颜色卡片在另一头，多选里照样能滚。
    await _reveal(tester, find.text('颜色卡片'));
    await tester.tap(find.text('颜色卡片'));
    await _settle(tester);
    expect(find.text('已选 2 个'), findsOneWidget);
    // 两个以上时「详情」让位，只剩「合成工作区」。
    expect(find.text('详情'), findsNothing);
    await tester.tap(find.text('合成工作区'));
    await _settle(tester);
    // 命名框出现，直接用默认名确认。
    expect(find.text('给这个工作区起个名字'), findsOneWidget);
    await tester.tap(find.text('确认'));
    await _settle(tester);
    // 退多选并切到工作区页。
    expect(find.text('已选 2 个'), findsNothing);
    expect(find.text('新工作区'), findsOneWidget);
    await _shot(tester, 'light-14-merged-workspace');
  });

  testWidgets('project workspace tab is kept when leaving home', (tester) async {
    await _pump(tester);
    await tester.tap(find.text('工作区'));
    await _settle(tester);
    expect(find.text('家用账本'), findsOneWidget);
    // 去「我的」再回来，还停在工作区页。
    await tester.tap(find.text('我的'));
    await _settle(tester);
    // 底部导航和分段里都有「项目」，指点底部导航那个。
    await tester.tap(find.descendant(
      of: find.byType(NavigationBar),
      matching: find.text('项目'),
    ));
    await _settle(tester);
    expect(find.text('家用账本'), findsOneWidget);
    expect(find.text('等你试用'), findsNothing);
  });

  testWidgets('merge can be undone, then really merges', (tester) async {
    await _pump(tester);
    // 默认离线，先点离线行连上，「合并」才可点。
    await tester.tap(find.text('离线，显示 14:20 的清单'));
    await _settle(tester);
    await tester.drag(_page, const Offset(0, -120));
    await _settle(tester);
    await tester.tap(find.text('合并'));
    await tester.pump(const Duration(seconds: 2));
    expect(find.textContaining('秒后合并'), findsOneWidget);
    await tester.tap(find.text('撤销'));
    await tester.pump();
    expect(find.text('合并'), findsOneWidget);
    await tester.tap(find.text('合并'));
    for (var i = 0; i < 7; i++) {
      await tester.pump(const Duration(seconds: 1));
    }
    expect(find.text('首页加上「本月还能花」'), findsNothing);
  });

  testWidgets('no overflow at 200% text on a small phone', (tester) async {
    await _pump(tester, scale: 2, size: const Size(360, 740));
    await _shot(tester, 'text-200-1');
    await tester.drag(_page, const Offset(0, -1900));
    await _settle(tester);
    await _shot(tester, 'text-200-2');
    expect(tester.takeException(), isNull);
  });

  test('text contrast stays at 4.5 or more', () {
    double lum(Color c) => c.computeLuminance();
    double ratio(Color a, Color b) {
      final x = lum(a) + .05, y = lum(b) + .05;
      return x > y ? x / y : y / x;
    }

    for (final t in [QfliTokens.light(), QfliTokens.dark()]) {
      final pairs = [
        for (final bg in [t.bg, t.card, t.sunk]) ...[
          (t.ink, bg),
          (t.mute, bg),
          (t.running, bg),
          (t.error, bg),
        ],
        (t.wait, t.card),
        (t.mute, t.container),
        (t.onBrand, t.brand),
        (t.onTonal, t.tonal),
        (t.onTonal, t.indicator),
      ];
      for (final (fg, bg) in pairs) {
        expect(ratio(fg, bg), greaterThanOrEqualTo(4.5), reason: '$fg on $bg');
      }
    }
  });

  test('no gradients, one radius', () {
    for (final file in Directory('lib').listSync().whereType<File>()) {
      final source = file.readAsStringSync();
      final name = file.path;
      for (final word in ['Gradient', 'StadiumBorder', 'CircleBorder', 'BoxShadow']) {
        expect(source.contains(word), isFalse, reason: '$name uses $word');
      }
      if (!name.endsWith('tokens.dart')) {
        expect(source.contains('Radius.circular'), isFalse, reason: name);
      }
    }
  });
}
