import 'package:flutter/material.dart';

import 'avatar.dart';
import 'cards.dart';
import 'data.dart';
import 'glass.dart';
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
      sheetAnimationStyle: const AnimationStyle(
        duration: Duration(milliseconds: 280),
        reverseDuration: Duration(milliseconds: 200),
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
  const ProjectSheet({required this.project, required this.store, super.key});

  final Project project;
  final PreviewStore store;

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
      final primary = switch (p.local) {
        LocalState.push => FilledButton(
          onPressed: () => store.push(p),
          child: const _IconLabel(Sym.upload, '推送'),
        ),
        LocalState.missing => FilledButton(
          onPressed: () => store.download(p),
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
              ])
                Expanded(
                  child: InkWell(
                    borderRadius: t.corners,
                    onTap: () {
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

/// 加号里的五项，和现在的首页一样多。
class AddSheet extends StatelessWidget {
  const AddSheet({super.key});

  @override
  Widget build(BuildContext context) {
    final t = QfliTokens.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text('添加项目', style: qfliText(22, 600, height: 1.3, color: t.ink)),
        const SizedBox(height: 12),
        Material(
          color: t.sheetList,
          shape: t.shape,
          clipBehavior: Clip.antiAlias,
          child: Column(
            children: [
              for (final (i, (sym, name)) in const [
                (Sym.add, '新建项目'),
                (Sym.folderOpen, '打开这台手机上的文件夹'),
                (Sym.callSplit, '克隆仓库'),
                (Sym.inventory2, '导入 .qsz 项目包'),
                (Sym.close, '移除找不到的项目'),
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
    );
  }
}
