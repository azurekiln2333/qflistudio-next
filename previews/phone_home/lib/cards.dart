import 'dart:async';

import 'package:flutter/material.dart';

import 'avatar.dart';
import 'data.dart';
import 'shots.dart';
import 'sym_icon.dart';
import 'symbols.dart';
import 'tokens.dart';

void toast(BuildContext context, String text) {
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(
      SnackBar(content: Text(text), duration: const Duration(seconds: 2)),
    );
}

/// 等你处理的一件事。要看的东西直接摆在卡上。
class WaitingCard extends StatefulWidget {
  const WaitingCard({required this.project, required this.store, super.key});

  final Project project;
  final PreviewStore store;

  @override
  State<WaitingCard> createState() => _WaitingCardState();
}

class _WaitingCardState extends State<WaitingCard> {
  static const _undoSeconds = 6;

  Timer? _timer;
  int _left = 0;

  void _merge() {
    setState(() => _left = _undoSeconds);
    _timer = Timer.periodic(const Duration(seconds: 1), (timer) {
      if (_left > 1) {
        setState(() => _left--);
        return;
      }
      timer.cancel();
      widget.store.merged(widget.project);
    });
  }

  void _undo() {
    _timer?.cancel();
    setState(() => _left = 0);
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final p = widget.project;
    final job = p.job!;
    final (tag, color) = switch (job.kind!) {
      WaitKind.tryOut => ('等你试用', t.wait),
      WaitKind.choose => ('选一个', t.wait),
      WaitKind.log => ('构建没过', t.error),
    };
    return Container(
      margin: const EdgeInsets.only(bottom: 8),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(color: t.card, borderRadius: t.corners),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              ProjectAvatar(p, size: 50),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      p.name,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: qfliText(16, 600, height: 1.4, color: t.ink),
                    ),
                    Text(tag, style: qfliText(14, 600, height: 1.4, color: color)),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              Text(p.ago, style: qfliText(13, 400, color: t.mute)),
            ],
          ),
          const SizedBox(height: 12),
          Text(job.title, style: qfliText(20, 600, height: 1.35, color: t.ink)),
          const SizedBox(height: 12),
          switch (job.kind!) {
            WaitKind.tryOut => const BudgetShot(),
            WaitKind.choose => WeatherChoices(
              onChoose: (name) =>
                  widget.store.start(p, '加一套深色外观，用$name', live: '接着做$name'),
            ),
            WaitKind.log => const FailedLog(),
          },
          if (job.kind != WaitKind.choose) ...[
            const SizedBox(height: 12),
            if (_left > 0)
              _UndoRow(left: _left, onUndo: _undo)
            else
              _Actions(
                children: switch (job.kind!) {
                  WaitKind.tryOut => [
                    FilledButton(
                      onPressed: () => toast(context, '预览版没放真的成品，按钮手感可以先看'),
                      child: const Text('试用'),
                    ),
                    FilledButton.tonal(
                      // 合并要网，离线禁用。
                      onPressed: widget.store.offline ? null : _merge,
                      child: const Text('合并'),
                    ),
                  ],
                  _ => [
                    FilledButton.tonal(
                      // 让它改测试是 AI 活，要网，离线禁用。
                      onPressed: widget.store.offline
                          ? null
                          : () => widget.store.start(p, job.title, live: '正在改测试'),
                      child: const Text('让它改测试'),
                    ),
                    FilledButton.tonal(
                      onPressed: () => widget.store.stopped(p),
                      child: const Text('先停下'),
                    ),
                  ],
                },
              ),
          ],
        ],
      ),
    );
  }
}

/// 两个按钮并排。字放得很大时上下排。
class _Actions extends StatelessWidget {
  const _Actions({required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) {
    final stacked = MediaQuery.textScalerOf(context).scale(16) > 26;
    if (stacked) {
      return Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          children.first,
          const SizedBox(height: 8),
          children.last,
        ],
      );
    }
    return Row(
      children: [
        Expanded(child: children.first),
        const SizedBox(width: 8),
        Expanded(child: children.last),
      ],
    );
  }
}

class _UndoRow extends StatelessWidget {
  const _UndoRow({required this.left, required this.onUndo});

  final int left;
  final VoidCallback onUndo;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Row(
      children: [
        Expanded(
          child: Text(
            '$left 秒后合并',
            style: qfliText(16, 550, color: t.mute, tabular: true),
          ),
        ),
        FilledButton.tonal(onPressed: onUndo, child: const Text('撤销')),
      ],
    );
  }
}

/// 一组行是一整块：外面四个角一个弧度，里面只留 2 的缝。
class RowGroup extends StatelessWidget {
  const RowGroup({required this.children, super.key});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) => ClipRRect(
    borderRadius: QfliTokens.of(context).corners,
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        for (final (i, child) in children.indexed) ...[
          if (i > 0) const SizedBox(height: 2),
          child,
        ],
      ],
    ),
  );
}

class ProjectRow extends StatelessWidget {
  const ProjectRow({
    required this.project,
    required this.store,
    required this.onDetails,
    this.selecting = false,
    this.selected = false,
    this.onToggle,
    super.key,
  });

  final Project project;
  final PreviewStore store;
  final VoidCallback onDetails;

  /// 多选模式：点行是勾选，头像换成勾。
  final bool selecting;
  final bool selected;
  final VoidCallback? onToggle;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final p = project;
    final job = p.job;
    final running = p.running;
    final large = MediaQuery.textScalerOf(context).scale(16) > 26;
    final Widget? action = switch (p.local) {
      _ when job != null => null,
      LocalState.push => FilledButton.tonal(
        style: ButtonStyle(
          minimumSize: const WidgetStatePropertyAll(Size(44, 36)),
          padding: const WidgetStatePropertyAll(
            EdgeInsets.only(left: 10, right: 14),
          ),
          textStyle: WidgetStatePropertyAll(qfliText(14, 600)),
        ),
        // 推送要网，离线禁用。
        onPressed: store.offline ? null : () => store.push(p),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            const SymIcon(Sym.upload, size: 18),
            const SizedBox(width: 4),
            Text('推送 ${p.value}'),
          ],
        ),
      ),
      LocalState.missing => IconButton(
        tooltip: '下载',
        // 下载要网，离线禁用。
        onPressed: store.offline ? null : () => store.download(p),
        icon: SymIcon(Sym.download, size: 22, color: t.ink),
      ),
      _ => null,
    };
    final text = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          p.name,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
          style: qfliText(16, 550, height: 1.45, color: t.ink),
        ),
        if (running)
          _LiveLine(job!)
        else
          Text(
            job != null
                ? job.title
                : p.local == LocalState.push
                ? '${p.branch} · ${p.size}'
                : p.summary,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: qfliText(14, 400, height: 1.4, color: t.mute, tabular: true),
          ),
        if (large && !selecting && action != null)
          Padding(padding: const EdgeInsets.only(top: 6), child: action),
      ],
    );
    return Material(
      color: t.card,
      child: InkWell(
        onTap: selecting ? onToggle : () => toast(context, '这一版还没画项目页，点右边三个点看详情'),
        onLongPress: selecting ? null : onToggle,
        child: ConstrainedBox(
          constraints: const BoxConstraints(minHeight: 72),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(14, 10, 4, 10),
            child: Row(
              children: [
                // 多选时头像换成勾：选中上色打勾，没选是灰块。
                if (selecting)
                  SizedBox.square(
                    dimension: 44,
                    child: DecoratedBox(
                      decoration: BoxDecoration(
                        color: selected ? t.tonal : t.sunk,
                        borderRadius: t.corners,
                      ),
                      child: selected
                          ? Center(
                              child: SymIcon(Sym.check, size: 22, color: t.onTonal),
                            )
                          : null,
                    ),
                  )
                else
                  ProjectAvatar(p),
                const SizedBox(width: 14),
                Expanded(child: text),
                if (running)
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 12),
                    child: Semantics(
                      label: '在${job!.whereName}上跑',
                      child: SymIcon(job.where, size: 20, color: t.mute),
                    ),
                  )
                else if (selecting)
                  const SizedBox(width: 12)
                else ...[
                  if (!large) ?action,
                  IconButton(
                    tooltip: '${p.name}的详情',
                    onPressed: onDetails,
                    icon: SymIcon(Sym.moreHoriz, size: 22, color: t.mute),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// 一行工作区：名字、成员、有事时的状态行。
class WorkspaceRow extends StatelessWidget {
  const WorkspaceRow({
    required this.workspace,
    required this.onDetails,
    super.key,
  });

  final Workspace workspace;
  final VoidCallback onDetails;

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final w = workspace;
    final waiting = w.waitingCount;
    final running = w.runningCount;
    final missing = w.missingCount;
    final status = <Widget>[];
    if (waiting > 0) {
      status.add(Text('$waiting 件等你', style: qfliText(14, 600, color: t.wait)));
    }
    if (running > 0) {
      status.add(Text('$running 件在跑', style: qfliText(14, 600, color: t.running)));
    }
    if (missing > 0) {
      status.add(Text('$missing 个没下载', style: qfliText(14, 400, color: t.mute)));
    }
    return Material(
      color: t.card,
      child: InkWell(
        onTap: onDetails,
        child: ConstrainedBox(
          constraints: const BoxConstraints(minHeight: 72),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(14, 10, 4, 10),
            child: Row(
              children: [
                SizedBox.square(
                  dimension: 42,
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      color: t.tonal,
                      borderRadius: t.corners,
                    ),
                    child: Center(
                      child: SymIcon(Sym.groupWork, size: 24, color: t.onTonal),
                    ),
                  ),
                ),
                const SizedBox(width: 14),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        w.name,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: qfliText(16, 550, height: 1.45, color: t.ink),
                      ),
                      Text(
                        '${w.members.length} 个项目 · ${w.memberNames}…',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: qfliText(14, 400, height: 1.4, color: t.mute),
                      ),
                      if (status.isNotEmpty) ...[
                        const SizedBox(height: 2),
                        Wrap(spacing: 10, runSpacing: 2, children: status),
                      ],
                    ],
                  ),
                ),
                IconButton(
                  tooltip: '${w.name}的详情',
                  onPressed: onDetails,
                  icon: SymIcon(Sym.moreHoriz, size: 22, color: t.mute),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// 正在做什么和用了多久，每秒走一次。
class _LiveLine extends StatefulWidget {
  const _LiveLine(this.job);

  final Job job;

  @override
  State<_LiveLine> createState() => _LiveLineState();
}

class _LiveLineState extends State<_LiveLine> {
  late final Timer _timer;

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(
      const Duration(seconds: 1),
      (_) => setState(() {}),
    );
  }

  @override
  void dispose() {
    _timer.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    final d = DateTime.now().difference(widget.job.started);
    final time = '${d.inMinutes}:${(d.inSeconds % 60).toString().padLeft(2, '0')}';
    return Text.rich(
      TextSpan(
        text: widget.job.live,
        children: [TextSpan(text: '  $time')],
      ),
      maxLines: 1,
      overflow: TextOverflow.ellipsis,
      style: qfliText(14, 500, height: 1.4, color: t.running, tabular: true),
    );
  }
}
