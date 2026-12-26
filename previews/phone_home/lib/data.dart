import 'dart:async';

import 'package:flutter/foundation.dart';

import 'symbols.dart';

/// 全部是编的示例，不连网，也不读写文件。

enum LocalState { ready, push, pushing, downloading, missing, onlyHere, elsewhere }

/// 闭环一圈五段：需求、改代码、构建、试用、合并。
enum LoopState { run, wait, failed }

enum WaitKind { tryOut, choose, log }

class Job {
  Job({
    required this.step,
    required this.state,
    required this.title,
    this.live = '',
    this.where = Sym.mobile,
    this.whereName = '这台手机',
    this.kind,
    Duration elapsed = Duration.zero,
  }) : started = DateTime.now().subtract(elapsed);

  final int step;
  final LoopState state;
  final String title;
  final String live;
  final Sym where;
  final String whereName;
  final WaitKind? kind;
  final DateTime started;
}

class Project {
  Project(
    this.name,
    this.hue, {
    required this.local,
    required this.localText,
    required this.branch,
    required this.size,
    required this.backup,
    required this.ago,
    required this.note,
    this.language = 'Dart',
    this.account = 'lichengyu',
    this.value = 0,
    this.job,
    this.favorite = false,
  });

  final String name;

  /// 头像颜色在 avatar.dart 的色表里排第几。
  final int hue;
  LocalState local;
  String localText;
  final String branch;
  final String size;
  final String backup;
  String ago;
  String note;

  /// 主要语言，给「按语言」筛选用。假数据，不连网。
  final String language;

  /// 属于哪个 GitHub 账号，给「按 GitHub 账号」筛选用。假数据。
  final String account;

  /// 没推送的提交数，或下载进度。
  int value;
  Job? job;
  bool favorite;

  bool get waiting => job != null && job!.state != LoopState.run;
  bool get running => job != null && job!.state == LoopState.run;
  bool get unbacked => backup == '没备份';
  bool get fork => backup.startsWith('复刻自');

  String get devices => switch (local) {
    LocalState.missing => '家里的电脑',
    LocalState.onlyHere => '只有这台手机',
    LocalState.elsewhere => '只有备用机',
    _ => '这台手机、家里的电脑',
  };

  String get summary => [
    localText,
    branch,
    size,
  ].where((e) => e.isNotEmpty).join(' · ');
}

enum HomeFilter {
  all('全部'),
  favorite('收藏'),
  push('没推送'),
  backup('没备份'),
  missing('没下载'),
  fork('复刻来的'),
  language('语言'),
  account('GitHub 账号');

  const HomeFilter(this.label);

  final String label;

  /// 无参匹配。语言和账号要带选中的值，在首页 `_projects` 里特判。
  bool test(Project p) => switch (this) {
    HomeFilter.all => true,
    HomeFilter.favorite => p.favorite,
    HomeFilter.push => p.local == LocalState.push,
    HomeFilter.backup => p.unbacked,
    HomeFilter.missing => p.local == LocalState.missing,
    HomeFilter.fork => p.fork,
    HomeFilter.language || HomeFilter.account => true,
  };
}

/// 「按语言」的候选值。Kotlin 暂时没有项目，选它出空态。
const filterLanguages = ['Dart', 'Python', 'JS', 'Kotlin'];

/// 「按 GitHub 账号」的候选值。
const filterAccounts = ['lichengyu', 'qfli-studio'];

/// 首页顶行能演示的提示状态。离线单独走 offline 开关，不在这里。
enum HomeNotice {
  syncOff('项目同步没开'),
  githubExpired('GitHub 登录过期'),
  githubNoRepos('还没选仓库');

  const HomeNotice(this.label);

  /// 设置页演示选项上显示的名字。
  final String label;
}

/// 几个项目合成一个工作区。项目能同时在好几个工作区里。
class Workspace {
  Workspace(
    this.name, {
    required this.members,
    this.main = 0,
    this.ago = '',
  });

  final String name;

  /// 直接保留成员引用。项目列表按最近使用时间重新排序时，成员不变。
  final List<Project> members;
  final int main;
  String ago;

  String get memberNames => members.take(2).map((p) => p.name).join('、');

  int get waitingCount => members.where((p) => p.waiting).length;

  int get runningCount => members.where((p) => p.running).length;

  int get missingCount =>
      members.where((p) => p.local == LocalState.missing).length;
}

class PreviewStore extends ChangeNotifier {
  /// 演示用的离线开关。需要网的按钮（推送、下载、合并）离线时禁用。
  bool offline = true;
  bool wasOffline = false;

  void toggleOffline() {
    wasOffline = offline;
    offline = !offline;
    notifyListeners();
  }

  /// 演示首页顶行提示：同步关着、GitHub 过期、没授权到仓库。
  /// null 是不演示。离线那一行走 offline 字段，不在这里。
  HomeNotice? notice;

  void showNotice(HomeNotice? value) {
    notice = value;
    notifyListeners();
  }

  /// 演示列表加载失败。重试会成功。
  bool loadFailed = false;

  void retryLoad() {
    loadFailed = false;
    notifyListeners();
  }

  /// 筛选项的顺序。预览存内存里，关掉再开保持着，重开应用回默认。
  final List<HomeFilter> filterOrder = List.of(HomeFilter.values);

  /// 排序层里上移/下移一位。键盘和屏幕朗读都能到。
  void moveFilter(HomeFilter filter, int delta) {
    final from = filterOrder.indexOf(filter);
    final to = (from + delta).clamp(0, filterOrder.length - 1);
    if (from == to) return;
    filterOrder.removeAt(from);
    filterOrder.insert(to, filter);
    notifyListeners();
  }

  /// 拖动落点换序。
  void reorderFilter(int from, int to) {
    final filter = filterOrder.removeAt(from);
    filterOrder.insert(to > from ? to - 1 : to, filter);
    notifyListeners();
  }

  void resetFilterOrder() {
    filterOrder
      ..clear()
      ..addAll(HomeFilter.values);
    notifyListeners();
  }
  PreviewStore() : projects = _samples() {
    workspaces = _workspaces(projects);
  }

  final List<Project> projects;
  late final List<Workspace> workspaces;
  final List<Timer> _timers = [];

  Iterable<Project> get waiting => projects.where((p) => p.waiting);
  Iterable<Project> get running => projects.where((p) => p.running);
  Iterable<Project> get quiet => projects.where((p) => p.job == null);

  /// 项目名字出现在哪些工作区里，给详情弹层用。
  List<String> workspaceNamesOf(Project p) {
    return [
      for (final w in workspaces)
        if (w.members.contains(p)) w.name,
    ];
  }

  /// 多选合成：用起好的名字把选中的项目存成一个工作区。
  void mergeWorkspace(String name, Set<String> names) {
    final members = [
      for (final p in projects)
        if (names.contains(p.name)) p,
    ];
    if (members.length < 2) return;
    workspaces.insert(0, Workspace(name, members: members, ago: '刚刚'));
    notifyListeners();
  }

  void _done(Project p, String note) {
    p
      ..job = null
      ..ago = '刚刚'
      ..note = note;
    projects
      ..remove(p)
      ..insert(0, p);
    notifyListeners();
  }

  void merged(Project p) => _done(p, '刚合并');

  void stopped(Project p) => _done(p, '停在存好的地方');

  void start(Project p, String title, {String live = '正在看要改哪里', int step = 1}) {
    p.job = Job(step: step, state: LoopState.run, title: title, live: live);
    projects
      ..remove(p)
      ..insert(0, p);
    notifyListeners();
  }

  void toggleFavorite(Project p) {
    p.favorite = !p.favorite;
    notifyListeners();
  }

  void push(Project p) {
    p
      ..local = LocalState.pushing
      ..localText = '正在推送';
    notifyListeners();
    _timers.add(
      Timer(const Duration(milliseconds: 1400), () {
        p
          ..local = LocalState.ready
          ..localText = '已下载'
          ..value = 0
          ..note = '推送了 2 个提交';
        notifyListeners();
      }),
    );
  }

  void download(Project p) {
    p
      ..local = LocalState.downloading
      ..value = 0
      ..localText = '下载中 0%';
    notifyListeners();
    _timers.add(
      Timer.periodic(const Duration(milliseconds: 120), (timer) {
        p.value += 4;
        if (p.value >= 100) {
          timer.cancel();
          p
            ..local = LocalState.ready
            ..localText = '已下载';
        } else {
          p.localText = '下载中 ${p.value}%';
        }
        notifyListeners();
      }),
    );
  }

  @override
  void dispose() {
    for (final timer in _timers) {
      timer.cancel();
    }
    super.dispose();
  }
}

List<Project> _samples() {
  Project q(
    String name,
    int hue,
    LocalState local,
    String localText,
    String branch,
    String size,
    String ago,
    String backup,
    String note, {
    int value = 0,
    bool favorite = false,
    String language = 'Dart',
    String account = 'lichengyu',
  }) => Project(
    name,
    hue,
    local: local,
    localText: localText,
    branch: branch,
    size: size,
    ago: ago,
    backup: backup,
    note: note,
    language: language,
    account: account,
    value: value,
    favorite: favorite,
  );

  Project w(
    String name,
    int hue,
    String size,
    String ago,
    String note,
    Job job, {
    String localText = '已下载',
    String branch = 'main',
    bool favorite = false,
    String language = 'Dart',
    String account = 'lichengyu',
  }) => Project(
    name,
    hue,
    local: LocalState.ready,
    localText: localText,
    branch: branch,
    size: size,
    ago: ago,
    backup: '已备份',
    note: note,
    language: language,
    account: account,
    job: job,
    favorite: favorite,
  );

  const ready = LocalState.ready;
  const missing = LocalState.missing;
  const only = LocalState.onlyHere;
  return [
    w('记账小本', 3, '61 MB', '刚刚', '构建通过，改了 3 个文件',
        Job(step: 3, state: LoopState.wait, title: '首页加上「本月还能花」', kind: WaitKind.tryOut),
        favorite: true),
    w('番茄钟', 0, '22 MB', '20 分钟前', '同一个测试连着 3 次没过',
        Job(step: 2, state: LoopState.failed, title: '锁屏后计时不准', kind: WaitKind.log),
        localText: '落后 3 个提交', branch: 'develop'),
    w('天气墙', 5, '38 MB', '8 分钟前', '两种都做好了，选一个接着做',
        Job(step: 1, state: LoopState.wait, title: '加一套深色外观', kind: WaitKind.choose),
        favorite: true),
    w('旅行清单', 4, '19 MB', '刚刚', 'GitHub 正在构建',
        Job(step: 2, state: LoopState.run, title: '行李可以按天分组', live: 'GitHub 正在构建',
            elapsed: const Duration(seconds: 100)),
        favorite: true),
    w('小博客', 6, '12 MB', '刚刚', '正在改 Post.astro',
        Job(step: 1, state: LoopState.run, title: '文章页加目录', live: '正在改 Post.astro',
            where: Sym.dns, whereName: '我的 VPS', elapsed: const Duration(seconds: 32)),
        language: 'JS'),
    w('背单词', 2, '3 MB', '刚刚', '4 个 agent 在改',
        Job(step: 1, state: LoopState.run, title: '错词自动进复习', live: '4 个 agent 在改',
            where: Sym.computer, whereName: '家里的电脑', elapsed: const Duration(seconds: 365))),
    q('菜谱盒子', 1, LocalState.push, '2 个提交没推送', 'main', '74 MB', '昨天', '差一点', 'v1.3 构建通过', value: 2, favorite: true),
    q('颜色卡片', 7, LocalState.downloading, '下载中 62%', 'main', '26 MB', '昨天', '已备份', '正在拉最近的历史', value: 62, language: 'Python', account: 'qfli-studio'),
    q('算法练习', 5, only, '只在这台设备', '', '不到 1 MB', '昨天', '没备份', '写到第 12 题', account: 'qfli-studio'),
    q('习惯打卡', 3, ready, '落后 3 个提交', 'main', '40 MB', '昨天', '已备份', '构建通过'),
    q('图片压缩', 0, missing, '没下载', 'main', '612 MB', '2 天前', '备份不全', 'v0.9 构建通过'),
    q('电子书架', 4, ready, '已下载', 'main', '96 MB', '3 天前', '复刻自 sample/ebook', '上游有 5 个新提交', account: 'qfli-studio'),
    q('课程表', 2, missing, '没下载', 'main', '14 MB', '3 天前', '已备份', '构建通过'),
    q('备忘录', 1, ready, '已下载', '', '不到 1 MB', '4 天前', '云端', '改过一次标题', language: 'JS'),
    q('密码生成器', 6, missing, '没下载', 'main', '7 MB', '5 天前', '已备份', '构建通过'),
    q('倒数日', 7, ready, '已下载', 'main', '9 MB', '6 天前', '已备份', 'v2.1 构建通过'),
    q('白噪音素材整理和循环播放器', 5, ready, '只有近期历史', 'main', '88 MB', '上周', '已备份', '构建通过'),
    q('二维码工具', 1, ready, '已下载', 'main', '13 MB', '上周', '已备份', '构建通过'),
    q('查询练习', 3, only, '只在这台设备', '', '不到 1 MB', '上周', '没备份', '写到联表查询', language: 'Python', account: 'qfli-studio'),
    q('配置检查', 6, only, '只在这台设备', '', '不到 1 MB', '上周', '没备份', '改过一次规则', language: 'Python', account: 'qfli-studio'),
    q('汇率换算', 5, missing, '没下载', 'main', '2 MB', '2 周前', '复刻自 sample/rates', '构建通过', account: 'qfli-studio'),
    q('五子棋', 2, LocalState.elsewhere, '只在备用机', '', '不到 1 MB', '2 周前', '没备份', '还没有构建'),
    q('公告板', 0, missing, '没下载', '', '不到 1 MB', '上个月', '云端', '线上正常，v18'),
    q('计算器', 4, only, '只在这台设备', '', '不到 1 MB', '上个月', '没备份', '写完就没动过'),
  ];
}

/// 三个工作区分别演示等待处理、缺少成员和空闲状态。
List<Workspace> _workspaces(List<Project> projects) => [
  Workspace('家用账本', members: [projects[0], projects[4], projects[7]], ago: '刚刚'),
  Workspace('旅行出行', members: [projects[3], projects[10], projects[12]], ago: '昨天'),
  Workspace('日常记录', members: [projects[9], projects[15], projects[6]], ago: '上周'),
];
