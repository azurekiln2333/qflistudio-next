import 'package:flutter/material.dart';

import 'avatar.dart';
import 'cards.dart';
import 'data.dart';
import 'glass.dart';
import 'motion.dart';
import 'sym_icon.dart';
import 'symbols.dart';
import 'tokens.dart';

Future<T?> showQfliSheet<T>(BuildContext context, WidgetBuilder builder) =>
    showModalBottomSheet<T>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      backgroundColor: Colors.transparent,
      elevation: 0,
      shape: QfliTokens.of(context).shape,
      barrierColor: const Color(0x52000000),
      sheetAnimationStyle: QfliMotion.reduced(context)
          ? AnimationStyle.noAnimation
          : const AnimationStyle(
              duration: QfliMotion.enter,
              reverseDuration: QfliMotion.exit,
            ),
      builder: (context) => _SheetFrame(child: Builder(builder: builder)),
    );

class _SheetFrame extends StatelessWidget {
  const _SheetFrame({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final bottom = MediaQuery.paddingOf(context).bottom;
    return QfliGlass(
      tint: t.sheetTint,
      flat: t.bg,
      corners: t.topCorners,
      child: Material(
        type: MaterialType.transparency,
        child: SingleChildScrollView(
        padding: EdgeInsets.fromLTRB(
          16,
          12,
          16,
          16 + bottom + MediaQuery.viewInsetsOf(context).bottom,
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Center(
              child: SizedBox(
                width: 34,
                height: 4,
                child: DecoratedBox(
                  decoration: BoxDecoration(
                    color: t.mute.withAlpha(140),
                    borderRadius: t.corners,
                  ),
                ),
              ),
            ),
            const SizedBox(height: 16),
            child,
          ],
        ),
      ),
      ),
    );
  }
}

/// 项目详情。
class ProjectSheet extends StatelessWidget {
  const ProjectSheet({
    required this.project,
    required this.store,
    this.onOpenWorkspaces,
    super.key,
  });

  final Project project;
  final PreviewStore store;

  /// 点「在哪些工作区」过去。首页传进来，关掉弹层切到工作区页。
  final VoidCallback? onOpenWorkspaces;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: store,
    builder: (context, _) {
      final t = QfliTokens.of(context);
      final p = project;
      final rows = [
        (Sym.callSplit, '分支', p.branch.isEmpty ? '没用 Git' : p.branch),
        (Sym.hardDrive, '大小', p.size),
        (Sym.cloudDone, '备份或来源', p.backup),
        (Sym.devices, '哪些设备有', p.devices),
        (Sym.history, '最近', '${p.ago}，${p.note}'),
      ];
      final inWorkspaces = store.workspaceNamesOf(p);
      final primary = switch (p.local) {
        // 推送和下载要网，离线禁用。
        LocalState.push => FilledButton(
          onPressed: store.offline ? null : () => store.push(p),
          child: const _IconLabel(Sym.upload, '推送'),
        ),
        LocalState.missing => FilledButton(
          onPressed: store.offline ? null : () => store.download(p),
          child: const _IconLabel(Sym.download, '下载'),
        ),
        _ => null,
      };
      void open() => Navigator.pop(context);
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              ProjectAvatar(p, size: 50),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(p.name, style: qfliText(22, 600, height: 1.3, color: t.ink)),
                    Text(
                      p.localText,
                      style: qfliText(14, 400, height: 1.4, color: t.mute, tabular: true),
                    ),
                  ],
                ),
              ),
              IconButton(
                tooltip: p.favorite ? '取消收藏' : '收藏',
                onPressed: () => store.toggleFavorite(p),
                icon: SymIcon(
                  p.favorite ? Sym.starFill : Sym.star,
                  size: 22,
                  color: p.favorite ? t.waitFill : t.mute,
                ),
              ),
            ],
          ),
          const SizedBox(height: 16),
          Row(
            children: [
              if (primary != null) ...[
                Expanded(child: primary),
                const SizedBox(width: 8),
              ],
              Expanded(
                child: primary == null
                    ? FilledButton(onPressed: open, child: const Text('进项目'))
                    : FilledButton.tonal(onPressed: open, child: const Text('进项目')),
              ),
            ],
          ),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 4),
            decoration: BoxDecoration(color: t.sheetList, borderRadius: t.corners),
            child: Column(
              children: [
                for (final (i, row) in rows.indexed) ...[
                  if (i > 0) Divider(height: 1, thickness: 1, color: t.line),
                  ConstrainedBox(
                    constraints: const BoxConstraints(minHeight: 56),
                    child: Row(
                      children: [
                        SymIcon(row.$1, size: 22, color: t.mute),
                        const SizedBox(width: 16),
                        Expanded(
                          child: Padding(
                            padding: const EdgeInsets.symmetric(vertical: 7),
                            child: Column(
                              crossAxisAlignment: CrossAxisAlignment.start,
                              children: [
                                Text(
                                  row.$2,
                                  style: qfliText(13, 400, height: 1.35, color: t.mute),
                                ),
                                Text(
                                  row.$3,
                                  style: qfliText(16, 450, height: 1.35, color: t.ink),
                                ),
                              ],
                            ),
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
                if (inWorkspaces.isNotEmpty) ...[
                  Divider(height: 1, thickness: 1, color: t.line),
                  InkWell(
                    onTap: onOpenWorkspaces == null
                        ? null
                        : () {
                            // 先关这层详情，再让首页切到工作区页。
                            Navigator.pop(context);
                            onOpenWorkspaces!();
                          },
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(minHeight: 56),
                      child: Row(
                        children: [
                          SymIcon(Sym.groupWork, size: 22, color: t.mute),
                          const SizedBox(width: 16),
                          Expanded(
                            child: Padding(
                              padding: const EdgeInsets.symmetric(vertical: 7),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  Text(
                                    '在哪些工作区',
                                    style: qfliText(13, 400, height: 1.35, color: t.mute),
                                  ),
                                  Text(
                                    inWorkspaces.join('、'),
                                    style: qfliText(16, 450, height: 1.35, color: t.ink),
                                  ),
                                ],
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ],
              ],
            ),
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              for (final (sym, name) in const [
                (Sym.public, '仓库网页'),
                (Sym.share, '分享'),
                (Sym.inventory2, '导出'),
                (Sym.delete, '移除'),
                (Sym.moreHoriz, '更多'),
              ])
                Expanded(
                  child: InkWell(
                    borderRadius: t.corners,
                    onTap: () {
                      if (name == '更多') {
                        _more(context);
                        return;
                      }
                      Navigator.pop(context);
                      toast(context, '预览版不会真的$name');
                    },
                    child: Padding(
                      padding: const EdgeInsets.symmetric(vertical: 11),
                      child: Column(
                        children: [
                          SymIcon(sym, size: 22, color: t.ink),
                          const SizedBox(height: 4),
                          Text(
                            name,
                            textAlign: TextAlign.center,
                            style: qfliText(13, 550, color: t.ink),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ],
      );
    },
  );

  /// 「更多」里是原项目菜单剩下的三个：在文件管理器显示、缓存、清缓存。
  /// 直接叠一层新弹层，两层都在，返回逐层关。
  void _more(BuildContext context) {
    final t = QfliTokens.of(context);
    showQfliSheet<void>(
      context,
      (_) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text('更多', style: qfliText(22, 600, height: 1.3, color: t.ink)),
          const SizedBox(height: 12),
          Material(
            color: t.sheetList,
            shape: t.shape,
            clipBehavior: Clip.antiAlias,
            child: Column(
              children: [
                for (final (i, (sym, name)) in const [
                  (Sym.folderOpen, '在文件管理器显示'),
                  (Sym.hardDrive, '缓存'),
                  (Sym.delete, '清缓存'),
                ].indexed) ...[
                  if (i > 0) Divider(height: 1, thickness: 1, indent: 54, color: t.line),
                  InkWell(
                    onTap: () {
                      Navigator.pop(context);
                      toast(context, '预览版不会真的$name');
                    },
                    child: ConstrainedBox(
                      constraints: const BoxConstraints(minHeight: 56),
                      child: Padding(
                        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                        child: Row(
                          children: [
                            SymIcon(sym, size: 22, color: t.mute),
                            const SizedBox(width: 16),
                            Expanded(
                              child: Text(name, style: qfliText(16, 500, color: t.ink)),
                            ),
                          ],
                        ),
                      ),
                    ),
                  ),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _IconLabel extends StatelessWidget {
  const _IconLabel(this.sym, this.label);

  final Sym sym;
  final String label;

  @override
  Widget build(BuildContext context) => Row(
    mainAxisSize: MainAxisSize.min,
    children: [
      SymIcon(sym, size: 20),
      const SizedBox(width: 6),
      Flexible(child: Text(label)),
    ],
  );
}

/// 工作区详情。成员摆出来，操作排对齐设计里的三个点。
class WorkspaceSheet extends StatelessWidget {
  const WorkspaceSheet({required this.workspace, required this.store, super.key});

  final Workspace workspace;
  final PreviewStore store;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: store,
    builder: (context, _) {
      final t = QfliTokens.of(context);
      final w = workspace;
      final waiting = w.waitingCount;
      final running = w.runningCount;
      final missing = w.missingCount;
      final status = <String>[];
      if (waiting > 0) status.add('$waiting 件等你');
      if (running > 0) status.add('$running 件在跑');
      if (missing > 0) status.add('$missing 个没下载');
      void act(String name) {
        Navigator.pop(context);
        toast(context, '预览版不会真的$name');
      }
      /// 打开前先检查：有成员没下载就列出来，给两条路。直接叠一层弹层。
      void open() {
        final missing = [
          for (final project in w.members)
            if (project.local == LocalState.missing) project,
        ];
        if (missing.isEmpty) {
          act('打开');
          return;
        }
        showQfliSheet<void>(
          context,
          (_) => Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text('打开前先下载', style: qfliText(22, 600, height: 1.3, color: t.ink)),
              const SizedBox(height: 8),
              Text(
                '${missing.map((p) => p.name).join('、')}还没下载。',
                style: qfliText(16, 400, height: 1.5, color: t.ink),
              ),
              const SizedBox(height: 16),
              FilledButton(
                // 下载要网，离线禁用。
                onPressed: store.offline
                    ? null
                    : () {
                        Navigator.pop(context);
                        toast(context, '预览版不会真的下载');
                      },
                child: const Text('下载后打开'),
              ),
              const SizedBox(height: 8),
              FilledButton.tonal(
                onPressed: () {
                  Navigator.pop(context);
                  toast(context, '预览版不会真的打开');
                },
                child: const Text('先开已有的'),
              ),
            ],
          ),
        );
      }
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              SizedBox.square(
                dimension: 50,
                child: DecoratedBox(
                  decoration: BoxDecoration(
                    color: t.tonal,
                    borderRadius: t.corners,
                  ),
                  child: Center(
                    child: SymIcon(Sym.groupWork, size: 28, color: t.onTonal),
                  ),
                ),
              ),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(w.name, style: qfliText(22, 600, height: 1.3, color: t.ink)),
                    Text(
                      ['${w.members.length} 个项目', ...status].join(' · '),
                      style: qfliText(14, 400, height: 1.4, color: t.mute, tabular: true),
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 16),
          FilledButton(
            onPressed: open,
            child: const Text('打开工作区'),
          ),
          const SizedBox(height: 16),
          Container(
            decoration: BoxDecoration(color: t.sheetList, borderRadius: t.corners),
            clipBehavior: Clip.antiAlias,
            child: Column(
              children: [
                for (final (i, project) in w.members.indexed) ...[
                  if (i > 0) Divider(height: 1, thickness: 1, color: t.line),
                  _MemberRow(project: project, main: i == w.main),
                ],
              ],
            ),
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              for (final (sym, name) in const [
                (Sym.edit, '改名'),
                (Sym.personAdd, '加减成员'),
                (Sym.star, '设主项目'),
                (Sym.delete, '删除'),
              ])
                Expanded(
                  child: InkWell(
                    borderRadius: t.corners,
                    onTap: () => act(name == '删除' ? '删除。只拆开这个组合，项目和文件都不动' : name),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(vertical: 11),
                      child: Column(
                        children: [
                          SymIcon(sym, size: 22, color: t.ink),
                          const SizedBox(height: 4),
                          Text(
                            name,
                            textAlign: TextAlign.center,
                            style: qfliText(13, 550, color: t.ink),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ],
      );
    },
  );
}

class _MemberRow extends StatelessWidget {
  const _MemberRow({required this.project, required this.main});

  final Project project;
  final bool main;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final p = project;
    return ConstrainedBox(
      constraints: const BoxConstraints(minHeight: 56),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
        child: Row(
          children: [
            ProjectAvatar(p, size: 34),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text.rich(
                    TextSpan(
                      text: p.name,
                      children: [
                        if (main)
                          TextSpan(
                            text: '  主项目',
                            style: qfliText(13, 550, color: t.running),
                          ),
                      ],
                    ),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: qfliText(16, 550, height: 1.4, color: t.ink),
                  ),
                  Text(
                    p.localText,
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: qfliText(13, 400, height: 1.35, color: t.mute),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// 说件事。
class SaySheet extends StatefulWidget {
  const SaySheet({required this.store, super.key});

  final PreviewStore store;

  @override
  State<SaySheet> createState() => _SaySheetState();
}

class _SaySheetState extends State<SaySheet> {
  final _text = TextEditingController();
  late final List<Project> _choices = widget.store.quiet.take(6).toList();
  late Project _project = _choices.first;

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('说件事', style: qfliText(22, 600, height: 1.3, color: t.ink)),
        const SizedBox(height: 12),
        TextField(
          controller: _text,
          autofocus: true,
          minLines: 3,
          maxLines: 6,
          style: qfliText(16, 400, height: 1.5, color: t.ink),
          decoration: InputDecoration(
            hintText: '想改什么，直接说',
            hintStyle: qfliText(16, 400, color: t.mute),
            filled: true,
            fillColor: t.sheetList,
            contentPadding: const EdgeInsets.all(16),
            border: OutlineInputBorder(
              borderRadius: t.corners,
              borderSide: BorderSide.none,
            ),
          ),
          onChanged: (_) => setState(() {}),
        ),
        const SizedBox(height: 8),
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Row(
            children: [
              for (final p in _choices)
                Padding(
                  padding: const EdgeInsets.only(right: 8),
                  child: ChoiceChip(
                    label: Text(p.name),
                    selected: p == _project,
                    onSelected: (_) => setState(() => _project = p),
                  ),
                ),
            ],
          ),
        ),
        const SizedBox(height: 12),
        FilledButton(
          onPressed: _text.text.trim().isEmpty
              ? null
              : () {
                  widget.store.start(_project, _text.text.trim());
                  Navigator.pop(context);
                },
          child: const Text('开始做'),
        ),
      ],
    );
  }
}

/// 合成工作区前先问名字。取消不建，确认把名字带回去。
class NameSheet extends StatefulWidget {
  const NameSheet({required this.onConfirm, super.key});

  final ValueChanged<String> onConfirm;

  @override
  State<NameSheet> createState() => _NameSheetState();
}

class _NameSheetState extends State<NameSheet> {
  final _controller = TextEditingController(text: '新工作区');

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  void _confirm() {
    final name = _controller.text.trim();
    Navigator.pop(context);
    widget.onConfirm(name.isEmpty ? '新工作区' : name);
  }

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('给这个工作区起个名字', style: qfliText(22, 600, height: 1.3, color: t.ink)),
        const SizedBox(height: 16),
        TextField(
          controller: _controller,
          autofocus: true,
          style: qfliText(16, 450, color: t.ink),
          cursorColor: t.ink,
          decoration: InputDecoration(
            filled: true,
            fillColor: t.sunk,
            border: OutlineInputBorder(
              borderRadius: t.corners,
              borderSide: BorderSide.none,
            ),
          ),
          onSubmitted: (_) => _confirm(),
        ),
        const SizedBox(height: 16),
        Row(
          children: [
            Expanded(
              child: FilledButton.tonal(
                onPressed: () => Navigator.pop(context),
                child: const Text('取消'),
              ),
            ),
            const SizedBox(width: 8),
            Expanded(
              child: FilledButton(
                onPressed: _confirm,
                child: const Text('确认'),
              ),
            ),
          ],
        ),
      ],
    );
  }
}

/// 按语言或按 GitHub 账号筛：选一个值，或者「不限」清掉。
class FilterValueSheet extends StatelessWidget {
  const FilterValueSheet({
    required this.title,
    required this.values,
    required this.selected,
    required this.onPick,
    super.key,
  });

  /// 「按语言筛」「按 GitHub 账号筛」。
  final String title;
  final List<String> values;
  final String? selected;

  /// null 是「不限」。
  final ValueChanged<String?> onPick;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(title, style: qfliText(22, 600, height: 1.3, color: t.ink)),
        const SizedBox(height: 12),
        Material(
          color: t.sheetList,
          shape: t.shape,
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              for (final (i, value) in values.indexed) ...[
                if (i > 0) Divider(height: 1, thickness: 1, indent: 54, color: t.line),
                InkWell(
                  onTap: () {
                    Navigator.pop(context);
                    onPick(value);
                  },
                  child: ConstrainedBox(
                    constraints: const BoxConstraints(minHeight: 56),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                      child: Row(
                        children: [
                          SizedBox.square(
                            dimension: 22,
                            child: selected == value
                                ? SymIcon(Sym.check, size: 22, color: t.running)
                                : null,
                          ),
                          const SizedBox(width: 16),
                          Expanded(
                            child: Text(
                              value,
                              style: qfliText(
                                16,
                                selected == value ? 600 : 500,
                                color: t.ink,
                              ),
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ],
              Divider(height: 1, thickness: 1, indent: 54, color: t.line),
              InkWell(
                onTap: () {
                  Navigator.pop(context);
                  onPick(null);
                },
                child: ConstrainedBox(
                  constraints: const BoxConstraints(minHeight: 56),
                  child: Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                    child: Row(
                      children: [
                        const SizedBox.square(dimension: 22),
                        const SizedBox(width: 16),
                        Expanded(
                          child: Text('不限', style: qfliText(16, 500, color: t.mute)),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

/// 调整筛选顺序。拖动行或者点上移/下移都行，「恢复默认」一键回原序。
/// 顺序存在 store 内存里，关掉再开保持着。
class FilterOrderSheet extends StatelessWidget {
  const FilterOrderSheet({required this.store, super.key});

  final PreviewStore store;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return ListenableBuilder(
      listenable: store,
      builder: (context, _) {
        final order = store.filterOrder;
        return Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text('调整筛选顺序', style: qfliText(22, 600, height: 1.3, color: t.ink)),
            const SizedBox(height: 4),
            Text(
              '拖动或用箭头调整筛选项的顺序',
              style: qfliText(14, 400, height: 1.4, color: t.mute),
            ),
            const SizedBox(height: 12),
            Material(
              color: t.sheetList,
              shape: t.shape,
              clipBehavior: Clip.antiAlias,
              child: ReorderableListView(
                key: const Key('filter-order-list'),
                shrinkWrap: true,
                physics: const NeverScrollableScrollPhysics(),
                buildDefaultDragHandles: false,
                onReorderItem: store.reorderFilter,
                children: [
                  for (final (i, filter) in order.indexed)
                    Container(
                      key: ValueKey(filter),
                      constraints: const BoxConstraints(minHeight: 56),
                      padding: const EdgeInsets.symmetric(horizontal: 16),
                      decoration: i > 0
                          ? BoxDecoration(
                              border: Border(top: BorderSide(color: t.line)),
                            )
                          : null,
                      child: Row(
                        children: [
                          ReorderableDragStartListener(
                            index: i,
                            child: Tooltip(
                              message: '按住拖动${filter.label}',
                              child: SymIcon(Sym.dragHandle, size: 22, color: t.mute),
                            ),
                          ),
                          const SizedBox(width: 16),
                          Expanded(
                            child: Text(
                              filter.label,
                              style: qfliText(16, 500, height: 1.4, color: t.ink),
                            ),
                          ),
                          IconButton(
                            tooltip: '${filter.label}上移',
                            onPressed: i == 0
                                ? null
                                : () => store.moveFilter(filter, -1),
                            icon: SymIcon(Sym.arrowUpward, size: 20, color: t.ink),
                          ),
                          IconButton(
                            tooltip: '${filter.label}下移',
                            onPressed: i == order.length - 1
                                ? null
                                : () => store.moveFilter(filter, 1),
                            icon: SymIcon(Sym.arrowDownward, size: 20, color: t.ink),
                          ),
                        ],
                      ),
                    ),
                ],
              ),
            ),
            const SizedBox(height: 12),
            Row(
              children: [
                Expanded(
                  child: FilledButton.tonal(
                    onPressed: store.resetFilterOrder,
                    child: const Text('恢复默认'),
                  ),
                ),
                const SizedBox(width: 8),
                Expanded(
                  child: FilledButton(
                    onPressed: () => Navigator.pop(context),
                    child: const Text('完成'),
                  ),
                ),
              ],
            ),
          ],
        );
      },
    );
  }
}

/// 右上角菜单。前五个是现在的功能，后三个对齐设计里的清单操作。
class AddSheet extends StatelessWidget {
  const AddSheet({
    required this.store,
    this.onSelect,
    this.onReorderFilters,
    super.key,
  });

  final PreviewStore store;

  /// 「选择」进多选。首页传进来。
  final VoidCallback? onSelect;

  /// 「调整筛选顺序」打开排序层。首页传进来。
  final VoidCallback? onReorderFilters;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    // 克隆和刷新要网，离线禁用；其余是本机操作，照常。
    const items = [
      (Sym.add, '新建项目', false),
      (Sym.folderOpen, '打开这台手机上的文件夹', false),
      (Sym.callSplit, '克隆 Git 仓库', true),
      (Sym.inventory2, '导入 .qsz 项目包', false),
      (Sym.close, '移除找不到的项目', false),
      (Sym.refresh, '刷新', true),
      (Sym.checklist, '选择', false),
      (Sym.swapVert, '调整筛选顺序', false),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('菜单', style: qfliText(22, 600, height: 1.3, color: t.ink)),
        const SizedBox(height: 12),
        Material(
          color: t.sheetList,
          shape: t.shape,
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              for (final (i, (sym, name, needsNet)) in items.indexed) ...[
                if (i > 0) Divider(height: 1, thickness: 1, indent: 54, color: t.line),
                Builder(
                  builder: (context) {
                    final disabled = needsNet && store.offline;
                    return InkWell(
                      onTap: disabled
                          ? null
                          : () {
                              Navigator.pop(context);
                              if (name == '选择') {
                                onSelect?.call();
                                return;
                              }
                              if (name == '调整筛选顺序') {
                                onReorderFilters?.call();
                                return;
                              }
                              toast(context, '预览版不会真的$name');
                            },
                      child: ConstrainedBox(
                        constraints: const BoxConstraints(minHeight: 56),
                        child: Padding(
                          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                          child: Row(
                            children: [
                              SymIcon(sym, size: 22, color: disabled ? t.mute.withAlpha(110) : t.mute),
                              const SizedBox(width: 16),
                              Expanded(
                                child: Text(
                                  name,
                                  style: qfliText(
                                    16,
                                    500,
                                    color: disabled ? t.mute.withAlpha(110) : t.ink,
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    );
                  },
                ),
              ],
            ],
          ),
        ),
      ],
    );
  }
}
