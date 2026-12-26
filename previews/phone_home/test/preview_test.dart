import 'dart:io';
import 'dart:ui' as ui;

import 'package:flutter/material.dart';
import 'package:flutter/rendering.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:qfli_phone_home_preview/data.dart';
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
}) async {
  const ratio = 2.0;
  tester.view
    ..devicePixelRatio = ratio
    ..physicalSize = size * ratio
    ..padding = const FakeViewPadding(top: 59 * ratio, bottom: 34 * ratio)
    ..viewPadding = const FakeViewPadding(top: 59 * ratio, bottom: 34 * ratio);
  tester.platformDispatcher.textScaleFactorTestValue = scale;
  addTearDown(tester.view.reset);
  addTearDown(tester.platformDispatcher.clearAllTestValues);
  final settings = PreviewSettings()
    ..mode = mode
    ..glass = glass;
  final store = PreviewStore();
  addTearDown(settings.dispose);
  addTearDown(store.dispose);
  await tester.pumpWidget(
    RepaintBoundary(
      key: _boundary,
      child: PreviewApp(settings: settings, store: store),
    ),
  );
  await tester.pump(const Duration(milliseconds: 400));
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

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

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
    await tester.enterText(find.byType(TextField).first, '没有的名字');
    await _settle(tester);
    expect(find.text('没有叫这个的项目'), findsOneWidget);
  });

  testWidgets('merge can be undone, then really merges', (tester) async {
    await _pump(tester);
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
