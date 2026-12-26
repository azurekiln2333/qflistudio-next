import 'dart:math' as math;

import 'package:flutter/material.dart';

import 'cards.dart';
import 'data.dart';
import 'glass.dart';
import 'sheets.dart';
import 'sym_icon.dart';
import 'symbols.dart';
import 'tokens.dart';

class HomeView extends StatefulWidget {
  const HomeView({
    required this.store,
    required this.scrolled,
    required this.covered,
    required this.onSheet,
    super.key,
  });

  final PreviewStore store;

  /// 往下滑过一点以后，顶栏变玻璃，主按钮收起。
  final ValueNotifier<bool> scrolled;

  /// 弹层打开时，底下的玻璃先关掉。
  final bool covered;
  final Future<void> Function(WidgetBuilder builder) onSheet;

  @override
  State<HomeView> createState() => _HomeViewState();
}

class _HomeViewState extends State<HomeView> {
  final _search = TextEditingController();
  final _focus = FocusNode();
  HomeFilter _filter = HomeFilter.all;

  @override
  void dispose() {
    _search.dispose();
    _focus.dispose();
    super.dispose();
  }

  void _details(Project p) => widget.onSheet(
    (_) => ProjectSheet(project: p, store: widget.store),
  );

  bool _onScroll(ScrollNotification n) {
    if (n.metrics.axis == Axis.vertical) {
      widget.scrolled.value = n.metrics.pixels > 12;
    }
    return false;
  }

  @override
  Widget build(BuildContext context) {
    final padding = MediaQuery.paddingOf(context);
    final barHeight = padding.top + 6 + 52 + 8;
    return Stack(
      children: [
        NotificationListener<ScrollNotification>(
          onNotification: _onScroll,
          child: ListenableBuilder(
            listenable: Listenable.merge([widget.store, _search]),
            builder: (context, _) => RefreshIndicator(
              edgeOffset: barHeight,
              onRefresh: () => Future.delayed(const Duration(milliseconds: 900)),
              child: ListView(
                keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
                physics: const AlwaysScrollableScrollPhysics(),
                padding: EdgeInsets.fromLTRB(16, barHeight, 16, padding.bottom + 88),
                children: _content(context),
              ),
            ),
          ),
        ),
        Positioned(
          top: 0,
          left: 0,
          right: 0,
          child: ValueListenableBuilder(
            valueListenable: widget.scrolled,
            builder: (context, up, child) => _TopBar(
              scrolled: up,
              enabled: !widget.covered,
              child: child!,
            ),
            child: Padding(
              padding: EdgeInsets.fromLTRB(16, padding.top + 6, 6, 8),
              child: _searchRow(context),
            ),
          ),
        ),
      ],
    );
  }

  Widget _searchRow(BuildContext context) {
    final t = QfliTokens.of(context);
    return Row(
      children: [
        Expanded(
          child: SearchBar(
            controller: _search,
            focusNode: _focus,
            hintText: '找项目',
            elevation: const WidgetStatePropertyAll(0),
            backgroundColor: WidgetStatePropertyAll(t.container),
            shape: WidgetStatePropertyAll(t.shape),
            constraints: const BoxConstraints(minHeight: 52, maxHeight: 52),
            padding: const WidgetStatePropertyAll(
              EdgeInsets.only(left: 16, right: 4),
            ),
            textStyle: WidgetStatePropertyAll(qfliText(16, 450, color: t.ink)),
            hintStyle: WidgetStatePropertyAll(qfliText(16, 400, color: t.mute)),
            leading: SymIcon(Sym.search, color: t.ink),
            trailing: [
              ListenableBuilder(
                listenable: _search,
                builder: (context, _) => _search.text.isEmpty
                    ? const SizedBox.shrink()
                    : IconButton(
                        tooltip: '清除',
                        onPressed: _search.clear,
                        icon: SymIcon(Sym.close, size: 20, color: t.mute),
                      ),
              ),
            ],
          ),
        ),
        const SizedBox(width: 4),
        IconButton(
          tooltip: '添加项目',
          onPressed: () => widget.onSheet((_) => const AddSheet()),
          icon: SymIcon(Sym.add, color: t.ink),
        ),
      ],
    );
  }

  List<Widget> _content(BuildContext context) {
    final store = widget.store;
    final word = _search.text.trim();
    final all = _filter == HomeFilter.all && word.isEmpty;
    final found = store.projects
        .where((p) => _filter.test(p) && p.name.contains(word))
        .toList();
    Widget row(Project p) => ProjectRow(
      key: ValueKey(p.name),
      project: p,
      store: store,
      onDetails: () => _details(p),
    );
    return [
      _chips(),
      if (all) ...[
        if (store.waiting.isNotEmpty) ...[
          _Section('等你', store.waiting.length),
          for (final p in store.waiting)
            WaitingCard(key: ValueKey('card-${p.name}'), project: p, store: store),
        ],
        if (store.running.isNotEmpty) ...[
          _Section('在跑', store.running.length),
          RowGroup(children: store.running.map(row).toList()),
        ],
        _Section('其他', store.quiet.length),
        RowGroup(children: store.quiet.map(row).toList()),
      ] else if (found.isEmpty)
        _Nothing(word: word)
      else ...[
        _Section(word.isEmpty ? _filter.label : '找到', found.length),
        RowGroup(children: found.map(row).toList()),
      ],
    ];
  }

  Widget _chips() {
    final projects = widget.store.projects;
    final line = MediaQuery.textScalerOf(context).scale(14) * 1.45;
    return SizedBox(
      height: math.max(48, line + 20),
      child: OverflowBox(
        maxWidth: MediaQuery.sizeOf(context).width,
        child: ListView.separated(
          scrollDirection: Axis.horizontal,
          padding: const EdgeInsets.symmetric(horizontal: 16),
          itemCount: HomeFilter.values.length,
          separatorBuilder: (_, _) => const SizedBox(width: 8),
          itemBuilder: (context, i) {
            final filter = HomeFilter.values[i];
            final count = projects.where(filter.test).length;
            final counted = i > 1 && count > 0;
            return Center(
              child: FilterChip(
                label: Text(counted ? '${filter.label} $count' : filter.label),
                selected: filter == _filter,
                onSelected: (_) => setState(() => _filter = filter),
              ),
            );
          },
        ),
      ),
    );
  }
}

class _TopBar extends StatelessWidget {
  const _TopBar({
    required this.scrolled,
    required this.enabled,
    required this.child,
  });

  final bool scrolled;
  final bool enabled;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    // 只淡入底色，不改模糊参数。
    return TweenAnimationBuilder<double>(
      tween: Tween(end: scrolled ? 1 : 0),
      duration: const Duration(milliseconds: 160),
      builder: (context, v, child) => QfliGlass(
        grouped: true,
        enabled: enabled && v > 0,
        edge: false,
        tint: Color.lerp(t.barTint.withAlpha(0), t.barTint, v)!,
        flat: Color.lerp(t.bg, t.sunk, v)!,
        child: DecoratedBox(
          decoration: BoxDecoration(
            border: Border(
              bottom: BorderSide(
                color: t.line.withValues(alpha: t.line.a * v),
                width: .75,
              ),
            ),
          ),
          child: child,
        ),
      ),
      child: child,
    );
  }
}

class _Section extends StatelessWidget {
  const _Section(this.title, this.count);

  final String title;
  final int count;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 18, 4, 10),
      child: Text.rich(
        TextSpan(
          text: title,
          children: [
            TextSpan(
              text: '  $count',
              style: qfliText(16, 550, color: t.mute, tabular: true),
            ),
          ],
        ),
        style: qfliText(22, 600, height: 1.27, color: t.ink),
      ),
    );
  }
}

class _Nothing extends StatelessWidget {
  const _Nothing({required this.word});

  final String word;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 72, horizontal: 16),
      child: Column(
        children: [
          Text(
            word.isEmpty ? '这里现在是空的' : '没有叫这个的项目',
            textAlign: TextAlign.center,
            style: qfliText(18, 600, color: t.ink),
          ),
          if (word.isNotEmpty) ...[
            const SizedBox(height: 16),
            FilledButton.tonal(
              onPressed: () => toast(context, '预览版不会真的新建'),
              child: Text('新建「$word」'),
            ),
          ],
        ],
      ),
    );
  }
}
