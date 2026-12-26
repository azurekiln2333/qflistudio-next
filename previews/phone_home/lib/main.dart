import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_localizations/flutter_localizations.dart';

import 'data.dart';
import 'glass.dart';
import 'home.dart';
import 'settings.dart';
import 'sheets.dart';
import 'sym_icon.dart';
import 'symbols.dart';
import 'tokens.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge);
  runApp(PreviewApp(settings: PreviewSettings(), store: PreviewStore()));
}

class PreviewApp extends StatelessWidget {
  const PreviewApp({required this.settings, required this.store, super.key});

  final PreviewSettings settings;
  final PreviewStore store;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: settings,
    builder: (context, _) => MaterialApp(
      title: 'QFLI 预览',
      debugShowCheckedModeBanner: false,
      theme: qfliTheme(
        Brightness.light,
        radius: settings.radius,
        glass: settings.glass,
      ),
      darkTheme: qfliTheme(
        Brightness.dark,
        radius: settings.radius,
        glass: settings.glass,
      ),
      themeMode: settings.mode,
      locale: const Locale.fromSubtags(
        languageCode: 'zh',
        scriptCode: 'Hans',
        countryCode: 'CN',
      ),
      supportedLocales: const [
        Locale.fromSubtags(
          languageCode: 'zh',
          scriptCode: 'Hans',
          countryCode: 'CN',
        ),
      ],
      localizationsDelegates: GlobalMaterialLocalizations.delegates,
      home: PreviewShell(settings: settings, store: store),
    ),
  );
}

class PreviewShell extends StatefulWidget {
  const PreviewShell({required this.settings, required this.store, super.key});

  final PreviewSettings settings;
  final PreviewStore store;

  @override
  State<PreviewShell> createState() => _PreviewShellState();
}

class _PreviewShellState extends State<PreviewShell> {
  final _scrolled = ValueNotifier(false);
  final _searchOpen = ValueNotifier(false);
  final _selecting = ValueNotifier(false);
  int _tab = 0;
  bool _covered = false;

  static const _tabs = [
    ('项目', Sym.gridView, Sym.gridViewFill),
    ('工具', Sym.construction, Sym.constructionFill),
    ('教程', Sym.menuBook, Sym.menuBookFill),
    ('我的', Sym.person, Sym.personFill),
  ];

  Future<void> _sheet(WidgetBuilder builder) async {
    setState(() => _covered = true);
    await showQfliSheet<void>(context, builder);
    if (mounted) setState(() => _covered = false);
  }

  @override
  void dispose() {
    _scrolled.dispose();
    _searchOpen.dispose();
    _selecting.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final dark = Theme.of(context).brightness == Brightness.dark;
    final icons = dark ? Brightness.light : Brightness.dark;
    return AnnotatedRegion(
      value: SystemUiOverlayStyle(
        statusBarColor: Colors.transparent,
        statusBarIconBrightness: icons,
        statusBarBrightness: Theme.of(context).brightness,
        systemNavigationBarColor: Colors.transparent,
        systemNavigationBarDividerColor: Colors.transparent,
        systemNavigationBarIconBrightness: icons,
        systemNavigationBarContrastEnforced: false,
      ),
      child: BackdropGroup(
        child: Scaffold(
          extendBody: true,
          resizeToAvoidBottomInset: false,
          body: Stack(
            children: [
              IndexedStack(
                index: _tab,
                children: [
                  HomeView(
                    store: widget.store,
                    scrolled: _scrolled,
                    searchOpen: _searchOpen,
                    selecting: _selecting,
                    covered: _covered,
                    onSheet: _sheet,
                  ),
                  const _Later('工具'),
                  const _Later('教程'),
                  SettingsView(settings: widget.settings, store: widget.store),
                ],
              ),
              if (widget.settings.meter)
                Positioned(
                  top: MediaQuery.paddingOf(context).top,
                  left: 0,
                  right: 0,
                  child: const Center(child: FrameMeter()),
                ),
            ],
          ),
          floatingActionButton: _tab != 0
              ? null
              : ListenableBuilder(
                  listenable: Listenable.merge(
                    [_scrolled, _searchOpen, _selecting, widget.store],
                  ),
                  builder: (context, _) {
                    // 搜索打开或多选时主按钮整个收起。
                    if (_searchOpen.value || _selecting.value) {
                      return const SizedBox.shrink();
                    }
                    // 说件事交给 AI 做，要网，离线禁用。
                    return FloatingActionButton.extended(
                      isExtended: !_scrolled.value,
                      tooltip: '说件事',
                      onPressed: widget.store.offline
                          ? null
                          : () => _sheet((_) => SaySheet(store: widget.store)),
                      icon: const SymIcon(Sym.addComment, size: 24),
                      label: const Text('说件事'),
                    );
                  },
                ),
          bottomNavigationBar: QfliGlass(
            grouped: true,
            enabled: !_covered,
            tint: t.barTint,
            flat: t.container,
            child: NavigationBar(
              selectedIndex: _tab,
              onDestinationSelected: (i) => setState(() => _tab = i),
              destinations: [
                for (final (name, icon, selected) in _tabs)
                  NavigationDestination(
                    icon: SymIcon(icon),
                    selectedIcon: SymIcon(selected),
                    label: name,
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _Later extends StatelessWidget {
  const _Later(this.name);

  final String name;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: Text(
          '$name页还没画，这一版先看项目页。',
          textAlign: TextAlign.center,
          style: qfliText(16, 400, height: 1.5, color: t.mute),
        ),
      ),
    );
  }
}
