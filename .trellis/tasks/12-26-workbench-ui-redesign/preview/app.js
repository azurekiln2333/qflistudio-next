{
const $=s=>document.querySelector(s);
const ic=(n,s=24)=>`<svg class="ic" width="${s}" height="${s}" viewBox="0 -960 960 960" aria-hidden="true"><path d="${ICONS[n]}"/></svg>`;

/* 闭环一圈五段：需求、改代码、构建、试用、合并 */
const ring=(step,st)=>`<svg class="ring" viewBox="0 0 56 56" aria-hidden="true">${[0,1,2,3,4].map(i=>`<circle cx="28" cy="28" r="26" pathLength="100" class="${i<step?'d':i===step?st:'t'}" stroke-dasharray="13.5 86.5" transform="rotate(${-90+4.5+i*72} 28 28)"/>`).join('')}</svg>`;
const load=n=>`<svg class="ring" viewBox="0 0 56 56" aria-hidden="true"><circle cx="28" cy="28" r="26" class="t"/><circle cx="28" cy="28" r="26" pathLength="100" class="d" stroke-dasharray="${n} 100" transform="rotate(-90 28 28)"/></svg>`;
const av=(p,s='')=>`<span class="av ${s}" style="--h:${p.h}">${p.step!=null?ring(p.step,p.st):p.dl?load(p.dl):''}<b>${p.n[0]}</b></span>`;

const W=[
 {n:'记账小本',h:165,step:3,st:'wait',tag:'等你试用',t:'首页加上「本月还能花」',ago:'刚刚',meta:'构建通过，改了 3 个文件',loc:'已下载',br:'main',mb:'61 MB',bak:'已备份'},
 {n:'天气墙',h:235,step:1,st:'wait',tag:'选一个',t:'加一套深色外观',ago:'8 分钟前',meta:'两种都做好了，选一个接着做',loc:'已下载',br:'main',mb:'38 MB',bak:'已备份'},
 {n:'番茄钟',h:25,step:2,st:'red',tag:'构建没过',t:'锁屏后计时不准',ago:'20 分钟前',meta:'同一个测试连着 3 次没过',loc:'落后 3 个提交',br:'develop',mb:'22 MB',bak:'已备份'}];
const R=[
 {n:'旅行清单',h:200,step:2,st:'run',t:'行李可以按天分组',live:'GitHub 正在构建',time:'1:40',at:'这台手机',ati:'mobile',k:'4/6',loc:'已下载',br:'main',mb:'19 MB',bak:'已备份'},
 {n:'小博客',h:290,step:1,st:'run',t:'文章页加目录',live:'正在改 Post.astro',time:'0:32',at:'我的 VPS',ati:'dns',k:'2/5',loc:'已下载',br:'main',mb:'12 MB',bak:'差一点'},
 {n:'背单词',h:85,step:1,st:'run',t:'错词自动进复习',live:'4 个 agent 在改',time:'6:05',at:'家里的电脑',ati:'computer',k:'3/7',loc:'已下载',br:'main',mb:'3 MB',bak:'已备份'}];
const NOTE='v1.3 构建通过|正在拉最近的历史|写到第 12 题|构建通过|v0.9 构建通过|上游有 5 个新提交|构建通过|改过一次标题|构建通过|v2.1 构建通过|构建通过|构建通过|写到联表查询|改过一次规则|构建通过|还没有构建|线上正常，v18|写完就没动过'.split('|');
const Q=[
 ['菜谱盒子',45,'2 个提交没推送','main','74 MB','push',2,'昨天','差一点'],['颜色卡片',320,'下载中 62%','main','26 MB','dl',62,'昨天','已备份'],
 ['算法练习',250,'只在这台设备','','不到 1 MB','only',0,'昨天','没备份'],['习惯打卡',150,'落后 3 个提交','main','40 MB','',0,'昨天','已备份'],
 ['图片压缩',10,'没下载','main','612 MB','none',0,'2 天前','备份不全'],['电子书架',215,'已下载','main','96 MB','',0,'3 天前','复刻自 sample/ebook'],
 ['课程表',100,'没下载','main','14 MB','none',0,'3 天前','已备份'],['备忘录',60,'已下载','','不到 1 MB','',0,'4 天前','云端'],
 ['密码生成器',270,'没下载','main','7 MB','none',0,'5 天前','已备份'],['倒数日',340,'已下载','main','9 MB','',0,'6 天前','已备份'],
 ['白噪音素材整理和循环播放器',185,'只有近期历史','main','88 MB','',0,'上周','已备份'],['二维码工具',30,'已下载','main','13 MB','',0,'上周','已备份'],
 ['查询练习',130,'只在这台设备','','不到 1 MB','only',0,'上周','没备份'],['配置检查',300,'只在这台设备','','不到 1 MB','only',0,'上周','没备份'],
 ['汇率换算',220,'没下载','main','2 MB','none',0,'2 周前','复刻自 sample/rates'],['五子棋',75,'只在备用机','','不到 1 MB','',0,'2 周前','没备份'],
 ['公告板',5,'没下载','','不到 1 MB','none',0,'上个月','云端'],['计算器',160,'只在这台设备','','不到 1 MB','only',0,'上个月','没备份']
].map((a,i)=>({note:NOTE[i],n:a[0],h:a[1],loc:a[2],br:a[3],mb:a[4],k:a[5],v:a[6],ago:a[7],bak:a[8],dl:a[5]==='dl'?a[6]:0}));

/* 三件等你的事，各自直接把要看的东西摆出来 */
const shotA=()=>`<div class="pv budget"><div class="scr"><span class="mo">十二月</span><span class="lb">本月还能花</span><strong>¥1,260</strong><span class="bar"><i style="width:68%"></i></span><span class="ln"><em>已花 ¥2,740</em><em>预算 ¥4,000</em></span><span class="li"><em>买菜</em><b>-86</b></span><span class="li"><em>地铁</em><b>-12</b></span></div></div>`;
const wx=(k,n)=>`<button class="wx ${k}"><span class="wt"><b>7°</b><em>多云</em></span><svg viewBox="0 0 120 34" preserveAspectRatio="none" aria-hidden="true"><path d="M0 24 C18 20 26 8 44 10 S72 26 88 20 S110 8 120 12"/></svg><span class="wn">${n}</span></button>`;
const shotB=()=>`<div class="two">${wx('night','夜空蓝')}${wx('oled','纯黑省电')}</div>`;
const shotC=()=>`<div class="log"><span>timer_drift_test</span><span>锁屏 10 分钟再回来</span><span class="bad">预期 600 秒，得到 478 秒</span></div>`;
const shot=[shotA,shotB,shotC];
const acts=[`<button class="bt pri sl">试用</button><button class="bt sl">合并</button>`,'',`<button class="bt sl">让它改测试</button><button class="bt sl">先停下</button>`];

const SB=`<div class="sb"><span>9:41</span><span>${ic('signal_cellular_alt',17)}${ic('wifi',17)}${ic('battery_full',19)}</span></div>`;
const NAV=[['grid_view-fill','项目'],['construction','工具'],['menu_book','教程'],['person','我的']];
const nav=`<nav class="nav glass">${NAV.map((n,i)=>`<button class="${i?'':'on'}"><i>${ic(n[0])}</i><span>${n[1]}</span></button>`).join('')}</nav>`;
const chips=['全部','收藏','没推送 1','没备份 5','没下载 5','复刻来的'];

const qrow=(p,i)=>{
 const sub=[p.k==='push'?'':p.loc,p.br,p.mb].filter(Boolean).join(' · ');
 const more=`<button class="ib q" data-info="${i}" aria-label="${p.n}的详情">${ic('more_horiz',22)}</button>`;
 const end=p.k==='push'?`<button class="mini sl">${ic('upload',18)}推送 ${p.v}</button>`:p.k==='none'?`<button class="ib sl" aria-label="下载">${ic('download',22)}</button>`:'';
 return `<div class="rw sl">${av(p)}<span class="tx"><b>${p.n}</b><span>${sub}</span></span>${end}${more}</div>`};
const rrow=p=>`<div class="rw sl">${av(p)}<span class="tx"><b>${p.n}</b><span class="lv">${p.live}<i>${p.time}</i></span></span><span class="at">${ic(p.ati,20)}</span></div>`;

/* 项目详情：MD3 底部弹层，玻璃底 */
const D=p=>[['call_split','分支',p.br||'没用 Git'],['hard_drive','大小',p.mb],['cloud_done','备份或来源',p.bak],['devices','哪些设备有',p.k==='none'?'家里的电脑':p.k==='only'?'只有这台手机':/备用机/.test(p.loc)?'只有备用机':'这台手机、家里的电脑'],['history','最近',`${p.ago}，${p.note}`]];
const sheet=p=>`<div class="scrim"><div class="bs glass" role="dialog" aria-label="${p.n}的详情"><i class="hd1"></i><div class="ch">${av(p,'l')}<span class="tx"><b>${p.n}</b><span>${p.loc}</span></span><button class="ib sl" aria-label="收藏">${ic('star-fill',22)}</button></div>
<div class="qa">${p.k==='push'?`<button class="bt pri sl">${ic('upload',20)}推送</button>`:p.k==='none'?`<button class="bt pri sl">${ic('download',20)}下载</button>`:''}<button class="bt sl${p.k==='push'||p.k==='none'?'':' pri'}">进项目</button></div>
<div class="ls">${D(p).map(d=>`<div>${ic(d[0],22)}<span><em>${d[1]}</em>${d[2]}</span></div>`).join('')}</div>
<div class="ma">${[['public','仓库网页'],['share','分享'],['inventory_2','导出'],['delete','移除']].map(m=>`<button class="sl">${ic(m[0],22)}<span>${m[1]}</span></button>`).join('')}</div></div></div>`;

const phoneA=o=>`<div class="scroll"><div class="stick"><div class="tpb"><span class="gl glass"></span><button class="sbar sl">${ic('search')}<span>找项目</span></button><button class="ib sl" aria-label="添加项目">${ic('add')}</button></div></div>
<div class="chips">${chips.map((c,i)=>`<button class="sl ${i?'':'on'}">${i?'':ic('check',18)}${c}</button>`).join('')}</div>
<div class="sec"><h3>等你</h3><span>3</span></div>
${[0,2,1].map(i=>[W[i],i]).map(([p,i])=>`<article class="card"><div class="ch">${av(p,'l')}<span class="tx"><b>${p.n}</b><span class="${p.st}">${p.tag}</span></span><time>${p.ago}</time></div><h4>${p.t}</h4>${shot[i]()}${acts[i]?`<div class="ac">${acts[i]}</div>`:''}</article>`).join('')}
<div class="sec"><h3>在跑</h3><span>3</span></div><div class="grp">${R.map(rrow).join('')}</div>
<div class="sec"><h3>其他</h3><span>18</span></div><div class="grp">${Q.map(qrow).join('')}</div></div>
<button class="fab sl">${ic('add_comment',24)}<span>说件事</span></button>${nav}${o?sheet(Q[0]):''}`;

/* ---------- 电脑 ---------- */
const WC=`<div class="wc">${ic('minimize',16)}${ic('crop_square',14)}${ic('close',16)}</div>`;
const fav=[W[0],W[1],R[0],Q[0]];
const side=`<aside><div class="br"><img src="logo.png" alt="" width="26" height="26"><b>QFLI</b></div>
<nav>${[['grid_view-fill','项目','24'],['forum','会话','6'],['construction','工具',''],['menu_book','教程','']].map((n,i)=>`<button class="${i?'':'on'}">${ic(n[0],19)}<span>${n[1]}</span><i>${n[2]}</i></button>`).join('')}</nav>
<h5>收藏</h5><nav>${fav.map(p=>`<button>${av(p,'s')}<span>${p.n}</span>${p.k==='push'?'<i>2</i>':''}</button>`).join('')}</nav>
<div class="sp"></div><nav><button>${ic('settings',19)}<span>设置</span></button><button>${ic('person',19)}<span>我的</span></button></nav></aside>`;
const cmd=`<div class="cmd">${ic('search',18)}<span>找项目，或者说一件要做的事</span><kbd>Ctrl K</kbd></div>`;
const locc=p=>p.k==='push'?`<button class="mini">推送 ${p.v} 个提交</button>`:p.k==='dl'?`<span class="dlb"><i style="width:${p.v}%"></i></span><span>${p.v}%</span>`:`<span class="${/落后|只在/.test(p.loc)?'':'mu'}">${p.loc}</span>`;
const trow=(p,i)=>`<div class="tr${p.live?' lv':''}${i===4?' hov':''}"><span class="nm">${av(p,'s')}<b>${p.n}</b></span><span class="do">${p.live?`${p.t}<em>${p.live} ${p.time}</em>`:`<span class="mu el">${p.note}</span>`}</span><span>${locc(p)}</span><code>${p.br||''}</code><span class="mu nu">${p.mb}</span><span class="${/没备份|不全|差/.test(p.bak)?'':'mu'} el">${p.bak}</span><span class="mu">${i===4?`<span class="ha">${ic('terminal',18)}${ic('download',18)}${ic('more_horiz',18)}</span>`:p.ago||'刚刚'}</span></div>`;
const table=`<div class="tb"><div class="tr th"><span>项目</span><span>在做的事</span><span>这台电脑</span><span>分支</span><span class="nu">大小</span><span>备份或来源</span><span>最近</span></div>${[...R,...Q].map(trow).join('')}</div>`;
const steps=[['看懂现在的清单页',1],['加日期字段',1],['按天分组显示',1],['跑测试',1],['等 GitHub 构建',2],['叫你试用',0]];
const prog=`<section class="prog"><div class="ph5"><b>行李可以按天分组</b><i>4/6</i></div><p>旅行清单</p><ol>${steps.map(s=>`<li class="${['','ok','now'][s[1]]}"><span>${s[1]===1?ic('check',14):''}</span>${s[0]}${s[1]===2?'<i>1:40</i>':''}</li>`).join('')}</ol></section>`;
const mach=`<section class="mach"><div class="ph5"><b>在哪跑</b></div>${[['computer','家里的电脑','4 个 agent，1 个看门狗',1],['dns','我的 VPS','1 个 agent',1],['mobile','我的手机','1 个 agent',1],['computer','公司的电脑','不在线',0]].map(m=>`<div class="mc${m[3]?'':' off'}">${ic(m[0],19)}<span><b>${m[1]}</b><em>${m[2]}</em></span></div>`).join('')}</section>`;

const live=`<section class="mach"><div class="ph5"><b>线上</b></div>${[['cloud_done','小博客','v42，正常'],['cloud_done','公告板','v18，正常']].map(m=>`<div class="mc">${ic(m[0],19)}<span><b>${m[1]}</b><em>${m[2]}</em></span></div>`).join('')}</section>`;
const flt=`<div class="flt">${['全部','收藏','没推送','没备份','没下载','复刻来的'].map((c,i)=>`<button class="${i?'':'on'}">${c}</button>`).join('')}</div>`;
function pcA(){return `${side}<div class="tbar">${cmd}${WC}</div>
<div class="sheet"><div class="hd2"><h2>项目</h2>${flt}<button class="bt pri">${ic('add_comment',17)}说件事</button></div>
<div class="tri">${W.map((p,i)=>`<article class="card"><div class="ch">${av(p)}<span class="tx"><b>${p.t}</b><span>${p.n}，<em class="${p.st}">${p.tag}</em></span></span></div>${shot[i]()}<div class="ac">${acts[i]||`<button class="bt">先看对比</button>`}</div></article>`).join('')}</div>${table}</div>
<div class="right">${prog}${mach}${live}</div>`}

/* ---------- 页面 ---------- */
const PW=390,PH=844,CW=1360,CH=860;
let gl=true;
const phone=(m,o,bare)=>`<div class="ph dir-a ${m}${gl?'':' flat'}${bare?' bare':''}">${bare?'':SB}${phoneA(o)}${bare?'':'<div class="hi"></div>'}</div>`;
const pc=m=>`<div class="pc dir-a ${m}">${pcA()}</div>`;
const P=[['lt','首页，浅色',0],['lt','点三个点出详情',1],['dk','首页，深色',0],['dk','详情，深色',1]];
const MD=[['lt','浅色'],['dk','深色']];
function draw(){
 $('#out').innerHTML=`<section class="ps"><h2 class="s">手机</h2><div class="phones">${P.map((m,i)=>`<figure><div class="fit" data-w="${PW+20}" data-h="${PH+20}" data-max="1"><div class="dev">${phone(m[0],m[2])}</div></div><figcaption><span>${m[1]}</span><button data-full="ph" data-i="${i}">全屏看</button></figcaption></figure>`).join('')}</div></section>
 <section><h2 class="s">电脑</h2>${MD.map((m,i)=>`<figure class="wide"><div class="fit" data-w="${CW}" data-h="${CH}" data-max="1">${pc(m[0])}</div><figcaption><span>${m[1]}</span><button data-full="pc" data-i="${i}">放大看</button></figcaption></figure>`).join('')}</section>`;
 fit();wire()}
function fit(){document.querySelectorAll('.fit').forEach(f=>{const w=+f.dataset.w,k=Math.min(f.clientWidth/w,+f.dataset.max),c=f.firstElementChild;c.style.transform=`scale(${k})`;f.style.height=f.dataset.h*k+'px';c.style.left=Math.max(0,(f.clientWidth-w*k)/2)+'px'})}
/* 往下滑：顶栏变玻璃，主按钮收成圆角方块 */
const wire=()=>document.querySelectorAll('.ph .scroll').forEach(s=>{const p=s.parentNode;s.onscroll=()=>p.classList.toggle('up',s.scrollTop>12)});
function open(k,i){const o=document.createElement('div');o.className='ov o-'+k;o.innerHTML=(k==='ph'?phone(P[i][0],P[i][2],1):`<div class="pan"><div class="pz">${pc(MD[i][0])}</div></div>`)+`<button class="x">${ic('close',20)}关闭</button>`;document.body.append(o);document.documentElement.classList.add('lock');wire();if(k==='pc')o.querySelector('.pan').scrollLeft=185;o.querySelector('.x').onclick=()=>{o.remove();document.documentElement.classList.remove('lock')}}
document.addEventListener('click',e=>{const f=e.target.closest('[data-full]'),d=e.target.closest('[data-gl]'),n=e.target.closest('[data-info]');
 if(f)open(f.dataset.full,+f.dataset.i);
 if(d){gl=d.dataset.gl==='1';document.querySelectorAll('[data-gl]').forEach(b=>b.setAttribute('aria-pressed',b===d));document.querySelectorAll('.ph').forEach(p=>p.classList.toggle('flat',!gl))}
 if(n){n.closest('.ph').insertAdjacentHTML('beforeend',sheet(Q[n.dataset.info]))}
 if(e.target.classList.contains('scrim'))e.target.remove()});
addEventListener('resize',fit);
draw();
}
