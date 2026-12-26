import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'cards.dart';
import 'data.dart';
import 'glass.dart';
import 'motion.dart';
import 'sheets.dart';
import 'sym_icon.dart';
import 'symbols.dart';
import 'tokens.dart';

class HomeView extends StatefulWidget {
  const HomeView({
    required this.store,
    required this.scrolled,
    required this.searchOpen,
    required this.selecting,
    required this.covered,
    required this.onSheet,
    super.key,
  });

  final PreviewStore store;

  /// 往下滑过一点以后，顶栏变玻璃，主按钮收起。
  final ValueNotifier<bool> scrolled;

  /// 搜索打开时主按钮整个收起。
  final ValueNotifier<bool> searchOpen;

  /// 多选时主按钮整个收起，让位给操作条。
  final ValueNotifier<bool> selecting;

  /// 弹层打开时，底下的玻璃先关掉。
  final bool covered;
  final Future<void> Function(WidgetBuilder builder) onSheet;

  @override
  State<HomeView> createState() => _HomeViewState();
}

enum _HomeTab { projects, workspaces }

class _HomeViewState extends State<HomeView> {
  final _search = TextEditingController();
  final _focus = FocusNode();
  HomeFilter _filter = HomeFilter.all;
  _HomeTab _tab = _HomeTab.projects;
  bool _searchOpen = false;

  /// 第一次加载：先出 5 行灰色占位，300 毫秒后出编好的清单。
  /// 预览演示 screens.md 状态表的「第一次加载」。
  bool _loading = true;
  Timer? _loadingTimer;

  /// 「按语言」「按 GitHub 账号」选中的值。null 是没选。
  String? _language;
  String? _account;

  /// 多选。null 是不在多选，否则是选中的项目名。
  Set<String>? _selected;

  bool get _selecting => _selected != null;

  @override
  void initState() {
    super.initState();
    _loadingTimer = Timer(const Duration(milliseconds: 300), () {
      if (mounted) setState(() => _loading = false);
    });
  }

  @override
  void dispose() {
    _loadingTimer?.cancel();
    _search.dispose();
    _focus.dispose();
    super.dispose();
  }

  void _details(Project p) => widget.onSheet(
    (_) => ProjectSheet(
      project: p,
      store: widget.store,
      onOpenWorkspaces: _showWorkspaces,
    ),
  );

  /// 详情里点「在哪些工作区」过去：弹层已自己关掉，这里退多选并切页。
  void _showWorkspaces() {
    if (_searchOpen) _closeSearch();
    setState(() {
      _selected = null;
      _tab = _HomeTab.workspaces;
    });
    widget.selecting.value = false;
  }

  void _workspaceDetails(Workspace w) => widget.onSheet(
    (_) => WorkspaceSheet(workspace: w, store: widget.store),
  );

  bool _onScroll(ScrollNotification n) {
    if (n.metrics.axis == Axis.vertical) {
      widget.scrolled.value = n.metrics.pixels > 12;
    }
    return false;
  }

  void _openSearch() {
    setState(() => _searchOpen = true);
    widget.searchOpen.value = true;
    // 键盘和画面同时动，不等动画。
    _focus.requestFocus();
  }

  void _closeSearch() {
    _search.clear();
    _focus.unfocus();
    setState(() => _searchOpen = false);
    widget.searchOpen.value = false;
  }

  /// 长按一行进多选，这一行先选上。菜单「选择」进来是空的。
  void _startSelect([String? name]) {
    if (name != null) HapticFeedback.mediumImpact();
    setState(() {
      _tab = _HomeTab.projects;
      _selected = {if (name != null) name};
    });
    widget.selecting.value = true;
  }

  void _toggleSelect(String name) {
    final s = _selected!;
    setState(() {
      if (s.contains(name)) {
        s.remove(name);
      } else {
        s.add(name);
      }
    });
  }

  void _exitSelect() {
    setState(() => _selected = null);
    widget.selecting.value = false;
  }

  /// 合成工作区：先问名字，取消就回到多选，确认才建。
  void _mergeSelected() {
    final names = Set<String>.of(_selected!);
    final store = widget.store;
    widget.onSheet(
      (_) => NameSheet(
        onConfirm: (name) {
          store.mergeWorkspace(name, names);
          _showWorkspaces();
        },
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final padding = MediaQuery.paddingOf(context);
    final barHeight = padding.top + 6 + 52 + 8;
    return PopScope(
      canPop: !_searchOpen && !_selecting,
      onPopInvokedWithResult: (didPop, _) {
        // 返回先关最上面的一层：多选在搜索之前。
        if (didPop) return;
        if (_selecting) {
          _exitSelect();
        } else {
          _closeSearch();
        }
      },
      child: Stack(
        children: [
          NotificationListener<ScrollNotification>(
            onNotification: _onScroll,
            child: ListenableBuilder(
              listenable: Listenable.merge([widget.store, _search]),
              builder: (context, _) => RefreshIndicator(
                edgeOffset: barHeight,
                onRefresh: () => Future.delayed(const Duration(milliseconds: 900)),
                child: ListView(
                  key: ValueKey(_tab),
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
                // 顶栏换内容走 swap，减弱时直接换。
                child: AnimatedSwitcher(
                  duration: QfliMotion.whenMotion(context, QfliMotion.swap),
                  child: KeyedSubtree(
                    key: ValueKey(_selecting
                        ? 'select'
                        : _searchOpen
                            ? 'search'
                            : 'title'),
                    child: _titleRow(context),
                  ),
                ),
              ),
            ),
          ),
          // 多选的操作条从底部上来，enter。减弱时直接出现。
          // Positioned 必须是 Stack 的亲孩子，动画用 AnimatedSlide 做。
          Positioned(
            left: 16,
            right: 16,
            bottom: padding.bottom + 12,
            child: IgnorePointer(
              ignoring: !_selecting,
              child: AnimatedSlide(
                offset: _selecting || QfliMotion.reduced(context)
                    ? Offset.zero
                    : const Offset(0, .3),
                duration: QfliMotion.whenMotion(context, QfliMotion.enter),
                curve: QfliMotion.comeIn,
                child: AnimatedOpacity(
                  opacity: _selecting ? 1 : 0,
                  duration: QfliMotion.whenMotion(context, QfliMotion.enter),
                  curve: QfliMotion.comeIn,
                  child: _selecting
                      ? _SelectBar(
                          onMerge:
                              _selected!.length >= 2 ? _mergeSelected : null,
                          onDetails: _selected!.length == 1
                              ? () => _details(widget.store.projects.firstWhere(
                                  (p) => p.name == _selected!.single))
                              : null,
                        )
                      : const SizedBox(height: 64),
                ),
              ),
            ),
          ),
        ],
      ),
    );
  }

  /// 标题顶栏：平时是标题加搜索按钮和菜单，点搜索按钮换成搜索框。
  /// 多选时整条换成「已选 N 个」。
  Widget _titleRow(BuildContext context) {
    final t = QfliTokens.of(context);
    if (_selecting) {
      return Row(
        children: [
          IconButton(
            tooltip: '退出多选',
            onPressed: _exitSelect,
            icon: SymIcon(Sym.close, color: t.ink),
          ),
          Expanded(
            child: Text(
              '已选 ${_selected!.length} 个',
              maxLines: 1,
              style: qfliText(20, 600, height: 1.3, color: t.ink, tabular: true),
            ),
          ),
        ],
      );
    }
    if (_searchOpen) {
      return Row(
        children: [
          IconButton(
            tooltip: '返回',
            onPressed: _closeSearch,
            icon: SymIcon(Sym.arrowBack, color: t.ink),
          ),
          Expanded(
            child: SearchBar(
              controller: _search,
              focusNode: _focus,
              hintText: '找项目',
              elevation: const WidgetStatePropertyAll(0),
              backgroundColor: WidgetStatePropertyAll(t.container),
              shape: WidgetStatePropertyAll(t.shape),
              constraints: const BoxConstraints(minHeight: 48, maxHeight: 48),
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
            tooltip: '关闭搜索',
            onPressed: _closeSearch,
            icon: SymIcon(Sym.close, color: t.ink),
          ),
        ],
      );
    }
    return Row(
      children: [
        Expanded(
          child: Text(
            'QFLIStudioN',
            maxLines: 1,
            style: qfliText(22, 600, height: 28 / 22, color: t.running),
          ),
        ),
        IconButton(
          tooltip: '搜索',
          onPressed: _openSearch,
          icon: SymIcon(Sym.search, color: t.ink),
        ),
        IconButton(
          tooltip: '菜单',
          onPressed: () => widget.onSheet(
            (_) => AddSheet(
              store: widget.store,
              onSelect: _startSelect,
              onReorderFilters: () => widget.onSheet(
                (_) => FilterOrderSheet(store: widget.store),
              ),
            ),
          ),
          icon: SymIcon(Sym.moreHoriz, color: t.ink),
        ),
      ],
    );
  }

  List<Widget> _content(BuildContext context) {
    final store = widget.store;
    final word = _search.text.trim();
    // 第一次加载：5 行灰色占位，不转圈。
    if (_loading) {
      return [const _LoadingPlaceholder(key: Key('loading-placeholder'))];
    }
    // 加载失败：说明状态，给「重试」。
    if (store.loadFailed) {
      return [_LoadFailed(key: const Key('load-failed'), store: store)];
    }
    return [
      _NoticeLine(store: store),
      _switch(),
      if (_tab == _HomeTab.projects) ..._projects(context, store, word),
      if (_tab == _HomeTab.workspaces) ..._workspaces(context, store, word),
    ];
  }

  /// 「项目」「工作区」切换，在筛选条上面一行。默认停在上次看的那个。
  Widget _switch() {
    final t = QfliTokens.of(context);
    return Padding(
      key: const Key('home-tab-switch'),
      padding: const EdgeInsets.only(bottom: 10),
      child: SizedBox(
        width: double.infinity,
        child: SegmentedButton<_HomeTab>(
          showSelectedIcon: false,
          segments: const [
            ButtonSegment(value: _HomeTab.projects, label: Text('项目')),
            ButtonSegment(value: _HomeTab.workspaces, label: Text('工作区')),
          ],
          selected: {_tab},
          // 多选只属于项目页，切走先退多选。
          onSelectionChanged: (v) {
            if (_selecting) _exitSelect();
            setState(() => _tab = v.first);
          },
          style: ButtonStyle(
            shape: WidgetStatePropertyAll(t.shape),
            backgroundColor: WidgetStateProperty.resolveWith(
              (s) => s.contains(WidgetState.selected) ? t.tonal : Colors.transparent,
            ),
            foregroundColor: WidgetStateProperty.resolveWith(
              (s) => s.contains(WidgetState.selected) ? t.onTonal : t.mute,
            ),
          ),
        ),
      ),
    );
  }

  List<Widget> _projects(BuildContext context, PreviewStore store, String word) {
    final all = _filter == HomeFilter.all && word.isEmpty;
    final found = store.projects.where((p) {
      // 语言和账号要带选中的值，其余走枚举自己的匹配。
      if (_filter == HomeFilter.language) {
        return _language != null &&
            p.language == _language &&
            p.name.contains(word);
      }
      if (_filter == HomeFilter.account) {
        return _account != null &&
            p.account == _account &&
            p.name.contains(word);
      }
      return _filter.test(p) && p.name.contains(word);
    }).toList();
    Widget row(Project p) => ProjectRow(
      key: ValueKey(p.name),
      project: p,
      store: store,
      onDetails: () => _details(p),
      selecting: _selecting,
      selected: _selected?.contains(p.name) ?? false,
      onToggle: () => _selecting ? _toggleSelect(p.name) : _startSelect(p.name),
    );
    return [
      _chips(),
      if (all && !_selecting) ...[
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

  List<Widget> _workspaces(BuildContext context, PreviewStore store, String word) {
    // 有事等你的排最前，其余按最近使用。
    final sorted = [
      ...store.workspaces.where((w) => w.waitingCount > 0),
      ...store.workspaces.where((w) => w.waitingCount == 0),
    ];
    final found = sorted
        .where((w) => w.name.contains(word) ||
            w.members.any((project) => project.name.contains(word)))
        .toList();
    Widget row(Workspace w) => WorkspaceRow(
      key: ObjectKey(w),
      workspace: w,
      onDetails: () => _workspaceDetails(w),
    );
    if (found.isEmpty) {
      return [_Nothing(word: word, workspace: true)];
    }
    return [
      FilledButton.tonal(
        onPressed: _startSelect,
        child: const Text('新建工作区'),
      ),
      _Section('工作区', found.length),
      RowGroup(children: found.map(row).toList()),
    ];
  }

  /// 选中值的 chip 文案：没选显示「语言」/「GitHub 账号」，选了显示「Dart 17」。
  String _valueLabel(
    PreviewStore store,
    String name,
    String? value,
    bool Function(Project) test,
  ) {
    if (value == null) return name;
    final count = store.projects.where(test).length;
    return count > 0 ? '$value $count' : value;
  }

  /// 点「语言」开取值层。选值激活筛选，「不限」清回全部。
  void _pickLanguage() {
    widget.onSheet(
      (_) => FilterValueSheet(
        title: '按语言筛',
        values: filterLanguages,
        selected: _language,
        onPick: (value) => setState(() {
          _language = value;
          _filter = value == null ? HomeFilter.all : HomeFilter.language;
        }),
      ),
    );
  }

  void _pickAccount() {
    widget.onSheet(
      (_) => FilterValueSheet(
        title: '按 GitHub 账号筛',
        values: filterAccounts,
        selected: _account,
        onPick: (value) => setState(() {
          _account = value;
          _filter = value == null ? HomeFilter.all : HomeFilter.account;
        }),
      ),
    );
  }

  Widget _chips() {
    final projects = widget.store.projects;
    final line = MediaQuery.textScalerOf(context).scale(14) * 1.45;
    return SizedBox(
      key: const Key('home-filter-chips'),
      height: math.max(48, line + 20),
      child: OverflowBox(
        maxWidth: MediaQuery.sizeOf(context).width,
        child: ListView.separated(
          scrollDirection: Axis.horizontal,
          padding: const EdgeInsets.symmetric(horizontal: 16),
          itemCount: widget.store.filterOrder.length,
          separatorBuilder: (_, _) => const SizedBox(width: 8),
          itemBuilder: (context, i) {
            final filter = widget.store.filterOrder[i];
            // 「语言」「GitHub 账号」点了开取值层，选中后 chip 显示值和数。
            if (filter == HomeFilter.language) {
              return Center(
                child: FilterChip(
                  label: Text(_valueLabel(
                    widget.store,
                    '语言',
                    _language,
                    (p) => p.language == _language,
                  )),
                  selected: _filter == HomeFilter.language,
                  onSelected: (_) => _pickLanguage(),
                ),
              );
            }
            if (filter == HomeFilter.account) {
              return Center(
                child: FilterChip(
                  label: Text(_valueLabel(
                    widget.store,
                    'GitHub 账号',
                    _account,
                    (p) => p.account == _account,
                  )),
                  selected: _filter == HomeFilter.account,
                  onSelected: (_) => _pickAccount(),
                ),
              );
            }
            final count = projects.where(filter.test).length;
            // 「全部」和「收藏」不带数字，其余有数的才带。
            final counted =
                filter != HomeFilter.all &&
                filter != HomeFilter.favorite &&
                count > 0;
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
      duration: QfliMotion.whenMotion(context, QfliMotion.swap),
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

/// 第一次加载的 5 行灰色占位。静止的，不扫光，不转圈。
class _LoadingPlaceholder extends StatelessWidget {
  const _LoadingPlaceholder({super.key});

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Column(
      children: [
        for (var i = 0; i < 5; i++)
          Container(
            height: 72,
            margin: const EdgeInsets.only(bottom: 8),
            decoration: BoxDecoration(color: t.sunk, borderRadius: t.corners),
          ),
      ],
    );
  }
}

/// 加载失败的样子：说清楚没拉下来，给「重试」，不转圈。
class _LoadFailed extends StatelessWidget {
  const _LoadFailed({required this.store, super.key});

  final PreviewStore store;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 72, horizontal: 16),
      child: Column(
        children: [
          Text(
            '清单没拉下来',
            textAlign: TextAlign.center,
            style: qfliText(18, 600, color: t.ink),
          ),
          const SizedBox(height: 16),
          FilledButton.tonal(
            onPressed: store.retryLoad,
            child: const Text('重试'),
          ),
        ],
      ),
    );
  }
}

/// 顶上这行提示条。一次只出一条，优先级：GitHub 过期、没授权仓库、离线、同步关着。
/// 需要网的按钮（推送、下载、合并）跟着离线禁用或放开。
class _NoticeLine extends StatelessWidget {
  const _NoticeLine({required this.store});

  final PreviewStore store;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    // 优先级最高的那一条。离线行可以点一下切回连上，其余是演示。
    final (text, action, onTap, urgent) = switch (store.notice) {
      HomeNotice.githubExpired => (
          'GitHub 登录过期了',
          '重新登录',
          () => toast(context, '预览版不会真的重新登录'),
          true,
        ),
      HomeNotice.githubNoRepos => (
          '还没选能用哪些仓库',
          '去授权',
          () => toast(context, '预览版不会真的去授权'),
          true,
        ),
      _ when store.offline => (
          '离线，显示 14:20 的清单',
          null,
          store.toggleOffline,
          false,
        ),
      HomeNotice.syncOff => (
          '项目同步没开，新改动只留在这台设备',
          '打开',
          () => toast(context, '预览版不会真的打开同步'),
          false,
        ),
      _ => (
          store.wasOffline ? '已连上，清单是最新的' : '',
          null,
          store.toggleOffline,
          false,
        ),
    };
    if (text.isEmpty) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.only(bottom: 10),
      child: Material(
        color: urgent ? t.wait.withAlpha(28) : (store.offline ? t.sunk : t.tonal),
        borderRadius: t.corners,
        child: InkWell(
          onTap: action == null ? onTap : null,
          borderRadius: t.corners,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
            child: Row(
              children: [
                Expanded(
                  child: Text(
                    text,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: qfliText(
                      14,
                      550,
                      height: 1.4,
                      color: urgent
                          ? t.wait
                          : (store.offline ? t.mute : t.onTonal),
                    ),
                  ),
                ),
                if (action != null)
                  TextButton(
                    onPressed: onTap,
                    child: Text(action),
                  ),
              ],
            ),
          ),
        ),
      ),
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

/// 多选时底部上来的操作条。只选一个时有「详情」，两个起能「合成工作区」。
class _SelectBar extends StatelessWidget {
  const _SelectBar({
    required this.onMerge,
    required this.onDetails,
  });

  final VoidCallback? onMerge;
  final VoidCallback? onDetails;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return QfliGlass(
      tint: t.sheetTint,
      flat: t.container,
      corners: t.corners,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 8),
        child: Row(
          children: [
            if (onDetails != null)
              Expanded(
                child: FilledButton.tonal(
                  onPressed: onDetails,
                  child: const Text('详情'),
                ),
              ),
            if (onDetails != null) const SizedBox(width: 8),
            Expanded(
              child: FilledButton(
                onPressed: onMerge,
                child: const Text('合成工作区'),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Nothing extends StatelessWidget {
  const _Nothing({required this.word, this.workspace = false});

  final String word;
  final bool workspace;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 72, horizontal: 16),
      child: Column(
        children: [
          Text(
            workspace
                ? (word.isEmpty ? '把几个一起改的项目放成一个工作区' : '没有叫这个的工作区')
                : (word.isEmpty ? '这里现在是空的' : '没有叫这个的项目'),
            textAlign: TextAlign.center,
            style: qfliText(18, 600, color: t.ink),
          ),
          if (word.isNotEmpty && !workspace) ...[
            const SizedBox(height: 16),
            FilledButton.tonal(
              onPressed: () => toast(context, '预览版不会真的新建'),
              child: Text('新建「$word」'),
            ),
          ],
          if (word.isEmpty && workspace) ...[
            const SizedBox(height: 16),
            FilledButton.tonal(
              onPressed: () => toast(context, '预览版不会真的选'),
              child: const Text('选项目'),
            ),
          ],
        ],
      ),
    );
  }
}
