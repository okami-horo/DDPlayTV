/* Offline reconstruction of the maintained TV UI. All service outcomes are fixtures. */
(() => {
    'use strict';
    const $ = (selector, scope = document) => scope.querySelector(selector);
    const $$ = (selector, scope = document) => [...scope.querySelectorAll(selector)];
    const stage = $('#stage');
    const native = window.NativeUI;
    const esc = value => String(value ?? '').replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#39;');
    const str = (key, fallback = key) => native.strings[key] || fallback;
    const artwork = '../assets/series-cinema/';
    const oldArt = '../previews/series-detail/';
    const paths = {
        play:'<path fill="currentColor" stroke="none" d="m7 4 14 8-14 8z"/>',
        pause:'<path fill="currentColor" stroke="none" d="M6 4h4v16H6zm8 0h4v16h-4z"/>',
        next:'<path d="m7 5 9 7-9 7zm11 0v14"/>', previous:'<path d="m17 5-9 7 9 7zM6 5v14"/>',
        picker:'<path d="M7 2h10M5 6h14M5 10h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2Z"/>',
        subtitle:'<rect x="2.5" y="4.5" width="19" height="15" rx="3"/><path d="M6 9h3m4 0h5M6 14h5m3 0h4"/>',
        audio:'<path d="m11 4-6 5H2v6h3l6 5zM15 8a6 6 0 0 1 0 8m3-11a10 10 0 0 1 0 14"/>',
        danmaku:'<path d="M5 4h14a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-8l-5 3v-3H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z"/><path d="M7 9h10M7 13h7"/>',
        folder:'<path d="M2 6a2 2 0 0 1 2-2h5l3 4h8a2 2 0 0 1 2 2v10H2z"/>',
        file:'<path d="M6 2h8l5 5v15H6zM14 2v6h5"/><path d="m10 12 5 3-5 3z"/>',
        drive:'<rect x="3" y="3" width="18" height="18" rx="4"/><path d="M3 14h18M7 17h1m8 0h1"/>',
        search:'<circle cx="10.5" cy="10.5" r="6.5"/><path d="m16 16 5 5"/>', plus:'<path d="M12 4v16M4 12h16"/>',
        settings:'<path d="m9 3 1-2h4l1 2 3 2 2 1 2 4-2 2v2l2 2-2 4-2 1-3 1-1 2h-4l-1-2-3-1-2-1-2-4 2-2v-2L2 10l2-4 2-1z" transform="translate(2 1) scale(.82)"/><circle cx="12" cy="12" r="3"/>',
        check:'<path d="m4 12 5 5L20 5"/>', chevron:'<path d="m9 5 7 7-7 7"/>',
        refresh:'<path d="M20 8a8 8 0 0 0-14-3L3 8m0-5v5h5M4 16a8 8 0 0 0 14 3l3-3m0 5v-5h-5"/>',
        sort:'<path d="M4 5h16M4 11h12M4 17h7"/>', eye:'<path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7-10-7-10-7Z"/><circle cx="12" cy="12" r="3"/>',
        user:'<circle cx="12" cy="7" r="4"/><path d="M3 22v-3a9 9 0 0 1 18 0v3"/>',
        cloud:'<path d="M6 18a5 5 0 1 1 0-10 7 7 0 0 1 13-1 5.5 5.5 0 0 1-1 11z"/>',
        cast:'<rect x="3" y="3" width="19" height="15" rx="2"/><path d="M2 13a9 9 0 0 1 9 9M2 17a5 5 0 0 1 5 5M2 21h1"/>',
        trash:'<path d="M3 6h18M8 6V3h8v3M5 6l1 16h12l1-16M10 10v8m4-8v8"/>',
        download:'<path d="M12 2v14m-5-5 5 5 5-5M3 17v5h18v-5"/>',
        clock:'<circle cx="12" cy="12" r="9"/><path d="M12 6v6l4 2"/>',
        info:'<circle cx="12" cy="12" r="9"/><path d="M12 11v6m0-10v1"/>',
        network:'<path d="M2 8a16 16 0 0 1 20 0M5 12a11 11 0 0 1 14 0m-10 4a5 5 0 0 1 6 0m-3 4h.01"/>',
        heart:'<path d="M12 21 3 12C-3 3 8-1 12 6c4-7 15-3 9 6z"/>'
    };
    function icon(name) { return `<svg viewBox="0 0 24 24" aria-hidden="true">${paths[name] || paths.file}</svg>`; }
    const films = [
        {id:'sea',title:'深海来信',episode:'潮汐之外',kind:'movie',year:'2024',duration:1420,colors:['#09131e','#2e525e','#152f41','#395762'],overview:'有些故事，值得慢慢看。从上次停下的地方，再次出发。',source:'nas',count:1},
        {id:'nia',title:'乱世千金倪亚·利斯顿转生成为娇弱千金的弑神武人华丽无双录',episode:'舞台落幕之后',kind:'tv',year:'2026',duration:1440,colors:['#182724','#789382','#35594e','#506d58'],overview:'拥有最强前世的转生千金，第二人生也要大闹天下。在病弱的千金倪亚·利斯顿体内苏醒后，她决定以自己的方式，重新踏上这片未知的世界。',source:'cloud115',count:12,image:artwork+'key-visual.webp'},
        {id:'train',title:'落日列车',episode:'下一站',kind:'tv',year:'2025',duration:1440,colors:['#251f2d','#ba8175','#544453','#7f5460'],overview:'在暮色消失之前，寻找最后一班列车。',source:'nas',count:8},
        {id:'space',title:'星际漫游',episode:'启程',kind:'movie',year:'2025',duration:7100,colors:['#11152d','#62637e','#303957','#454d6e'],overview:'向遥远的星光出发，寻找我们的下一段旅程。',source:'local',count:1},
        {id:'mountain',title:'山野之间',episode:'云的方向',kind:'tv',year:'2024',duration:1450,colors:['#182724','#789382','#35594e','#506d58'],overview:'穿过山谷，听见风与森林的回声。',source:'local',count:12},
        {id:'apothecary',title:'药屋少女的呢喃',episode:'新的故事',kind:'tv',year:'2025',duration:1440,colors:['#121729','#75586b','#3a384e','#51566d'],overview:'在故事与日常之间，寻找每一处细微的线索。',source:'cloud115',count:52,image:artwork+'scene-3.jpg'}
    ];
    const schema = {
        external:{name:'设备存储库',title:'添加设备存储库',layout:'dialog_external_storage_edit',fields:[['name','显示名称'],['root','根目录']]},
        ftp:{name:'FTP媒体库',title:'添加FTP帐号',layout:'dialog_ftp_login',fields:[['url','FTP地址'],['port','端口','21'],['name','显示名称'],['encoding','编码','UTF-8'],['account','账号'],['password','密码']]},
        webdav:{name:'WebDav媒体库',title:'添加WebDav帐号',layout:'dialog_web_dav_login',fields:[['url','服务器地址'],['name','显示名称'],['account','账号'],['password','密码']]},
        smb:{name:'SMB媒体库',title:'添加SMB帐号',layout:'dialog_smb_login',fields:[['url','IP地址'],['port','端口','445'],['name','显示名称'],['path','共享文件夹'],['account','账号'],['password','密码']]},
        alist:{name:'Alist存储库',title:'添加Alist帐号',layout:'dialog_alist_login',fields:[['url','服务器地址'],['name','显示名称'],['account','账号'],['password','密码']]},
        baidu:{name:'百度网盘存储库',title:'百度网盘存储库',layout:'dialog_baidu_pan_storage',fields:[['name','显示名称']]},
        open115:{name:'115 Open 存储库',title:'115 Open 存储库',layout:'dialog_open115_storage',fields:[['name','显示名称'],['access','Access Token'],['refresh','Refresh Token']]},
        cloud115:{name:'115 Cloud 存储库',title:'115 Cloud 存储库',layout:'dialog_cloud115_storage',fields:[['name','显示名称']]}
    };
    const defaults = () => ({
        version:1,
        settings:{player_type:'Media3 Player',auto_play_next:false,exo_proxy_range_interval_ms:0,exo_local_proxy_mode:'自动（推荐）',mpv_proxy_range_interval_ms:0,mpv_local_proxy_mode:'自动（推荐）',mpv_audio_output:'默认（交给 MPV）',mpv_video_sync:'默认（交给 MPV）',surface_renders:true,auto_load_same_name_subtitle:true,auto_match_subtitle:false,same_name_subtitle_priority:'',subtitle_shadow_enabled:true,auto_load_same_name_danmu:true,auto_match_danmu:true,danmu_language:'原始',danmu_update_in_choreographer:true,danmu_cloud_block:false,danmu_debug:false,hide_file:false,splash_page:true,backup_domain_enable:false,backup_domain_address:'',dark_mode:'深色',app_version:'4.2.8',developer_log_level:'INFO',app_log_enable:false,http_log_server_enable:false,http_log_server_retention_days:'7天',developer_credential_plaintext_fallback:false,cast_enabled:false,cast_confirm:true,cast_start:false,cast_password:'',theme_system:true},
        sources:[{id:'local',type:'local',name:'本地媒体库',url:'设备媒体'}, {id:'nas',type:'smb',name:'客厅 NAS',url:'192.168.1.100',path:'Media',anonymous:true},{id:'cloud115',type:'cloud115',name:'115',url:'已授权',authorized:true}],
        history:{'sea:1:nas':875,'nia:3:cloud115':608,'train:7:nas':144,'space:1:local':2100},
        recent:['sea','nia','train','space'],historyLatest:{},user:null,follows:['nia','apothecary'],cloudHistory:['apothecary','nia'],
        subtitle:'简体中文',audio:'日语 · 立体声',video:'1080P · HEVC',danmaku:true,subtitleOffset:0,danmakuOffset:0,speed:1,aspect:'默认',
        subtitleStyle:{size:100,stroke:2,color:'#ffffff',strokeColor:'#000000',opacity:100,scale:100,vertical:0},
        danmakuStyle:{size:100,speed:100,opacity:85,strokeOpacity:100},danmakuConfig:{language:'原始',scroll:true,top:true,bottom:true,lines:6,count:'自动'},
        blockedWords:[],scan:['/storage/emulated/0/Movies'],filter:['/storage/emulated/0/Android'],common:['/storage/emulated/0/Movies'],lastFolder:true,currentFolder:false,extensions:'mkv,mp4,avi,webm,mov,flv,ts,m2ts',
        caches:{system:128,danmaku:12,subtitle:6,play:420,font:24,other:2},tasks:[],bindings:{},cover:0,developerConfigured:false
    });
    const storageKey = 'ddplaytv-current-ui-review-v1';
    let store = defaults();
    try {
        const saved = JSON.parse(localStorage.getItem(storageKey) || 'null');
        if (saved?.version === 1) store = {...store,...saved,settings:{...store.settings,...saved.settings}};
    } catch { /* Private/file previews can run without persistent browser storage. */ }
    function persist() {
        try { localStorage.setItem(storageKey, JSON.stringify(store)); }
        catch { $('#route-status').textContent = '浏览器未允许本地保存 · 当前会话仍可操作'; }
    }
    const pageRecords = [
        ['home','首页','主界面','local_component/src/main/res/layout/fragment_cinema.xml'],
        ['library','媒体库与来源','主界面','local_component/src/main/res/layout/fragment_media.xml'],
        ['search','搜索你的媒体','主界面','local_component/src/main/res/layout/dialog_metadata_search.xml'],
        ['works','已入库作品 / 分类 / 待识别','媒体与存储','local_component/src/main/res/layout/activity_metadata_library.xml'],
        ['detail','剧集详情 · 全景剧场 A','媒体与存储','local_component/src/main/res/layout/activity_metadata_detail.xml'],
        ['movie','电影详情 / 多版本','媒体与存储','local_component/src/main/res/layout/activity_metadata_detail.xml'],
        ['files','文件浏览 · 列表与预览 C','媒体与存储','storage_component/src/main/res/layout/activity_storage_file.xml'],
        ['add-source','新增网络媒体库','媒体与存储','local_component/src/main/java/com/xyoye/local_component/ui/fragment/media/MediaFragment.kt'],
        ...Object.entries(schema).map(([key,item]) => ['source-'+key,item.name+'配置','来源配置','storage_component/src/main/res/layout/'+item.layout+'.xml']),
        ['qr-cloud115','115 扫码授权 / 设备来源','来源配置','storage_component/src/main/res/layout/dialog_cloud115_login.xml'],
        ['qr-baidu','百度网盘扫码授权','来源配置','storage_component/src/main/res/layout/dialog_baidu_pan_login.xml'],
        ['tasks','作品资料与扫描任务','媒体与存储','user_component/src/main/res/layout/activity_metadata_settings.xml'],
        ['match','资料与识别问题 / 重新识别','媒体与存储','local_component/src/main/res/layout/activity_metadata_match.xml'],
        ['history','播放历史','媒体与存储','local_component/src/main/res/layout/activity_play_history.xml'],
        ['player','播放器 · 七项底栏 B','播放与面板','player_component/src/main/res/layout/layout_player_bottom.xml'],
        ...[['settings','播放设置','PlayerSettingView'],['picker','选集','SwitchVideoSourceView'],['subtitle','字幕单选快捷菜单','SubtitleQuickView'],['audio','音轨选择','SettingTracksView'],['video-track','视频轨选择','SettingTracksView'],['danmaku-tracks','弹幕轨道 / 添加轨道','SettingTracksView'],['danmaku-config','弹幕配置 / 关键词屏蔽','SettingDanmuConfigureView'],['danmaku-style','弹幕样式','SettingDanmuStyleView'],['subtitle-style','字幕样式与位置','SettingSubtitleStyleView'],['subtitle-time','字幕时间同步','SettingOffsetTimeView'],['danmaku-time','弹幕时间同步','SettingOffsetTimeView'],['speed','播放倍速','SettingVideoSpeedView'],['aspect','画面比例','SettingVideoAspectView']].map(([key,title,file]) => ['panel-'+key,title,'播放与面板','player_component/src/main/java/com/xyoye/player/controller/setting/'+file+'.kt']),
        ['settings','设置 · 四个分类','设置与工具','user_component/src/main/res/layout/fragment_cinema_settings.xml'],
        ['player-settings','播放器高级设置 · 视频','设置与工具','user_component/src/main/res/xml/preference_player_setting.xml'],
        ['danmaku-settings','播放器高级设置 · 弹幕','设置与工具','user_component/src/main/res/xml/preference_danmu_setting.xml'],
        ['subtitle-settings','播放器高级设置 · 字幕','设置与工具','user_component/src/main/res/xml/preference_subtitle_setting.xml'],
        ['app-settings','应用高级设置','设置与工具','user_component/src/main/res/xml/preference_app_setting.xml'],
        ['theme','外观 / 深浅色','设置与工具','user_component/src/main/res/layout/activity_switch_themes.xml'],
        ['scan','扫描目录 / 屏蔽目录','设置与工具','user_component/src/main/res/layout/activity_scan_manager.xml'],
        ['extensions','扫描文件扩展名','设置与工具','user_component/src/main/res/layout/dialog_video_extension_support_setting.xml'],
        ['cache','缓存目录管理','设置与工具','user_component/src/main/res/layout/activity_cache_manager.xml'],
        ['folders','常用文件夹','设置与工具','user_component/src/main/res/layout/activity_commonly_folder.xml'],
        ['cast','投屏接收设置','设置与工具','storage_component/src/main/res/layout-land/activity_screen_cast.xml'],
        ['developer','开发者选项','设置与工具','user_component/src/main/res/xml/preference_developer_setting.xml'],
        ['developer-auth','开发者鉴权','设置与工具','user_component/src/main/res/layout/dialog_developer_authenticate.xml'],
        ['about','关于我们 / TMDB 署名','设置与工具','user_component/src/main/res/layout/activity_about_us.xml'],
        ['license','开源许可全文','设置与工具','user_component/src/main/res/layout/activity_license.xml'],
        ['web','内置网页阅读','设置与工具','user_component/src/main/res/layout/activity_web_view.xml'],
        ['account','账户与工具','账户与番剧','user_component/src/main/res/layout/fragment_personal.xml'],
        ['login','账户登录','账户与番剧','user_component/src/main/res/layout/activity_login.xml'],
        ['profile','账户资料 / 昵称','账户与番剧','user_component/src/main/res/layout/activity_user_info.xml'],
        ['password','修改密码','账户与番剧','user_component/src/main/res/layout/dialog_update_password.xml'],
        ['cover','选择头像','账户与番剧','user_component/src/main/res/layout/dialog_user_cover.xml'],
        ['follow','追番记录','账户与番剧','anime_component/src/main/res/layout/activity_anime_follow.xml'],
        ['cloud-history','云端历史','账户与番剧','anime_component/src/main/res/layout/activity_anime_history.xml'],
        ['anime','番剧详情 / 简介 / 剧集','账户与番剧','anime_component/src/main/res/layout/activity_anime_detail.xml'],
        ['tags','番剧标签','账户与番剧','anime_component/src/main/res/layout/activity_anime_tag.xml'],
        ['bind','弹幕 / 字幕绑定','弹幕与字幕','local_component/src/main/res/layout/activity_bind_extra_source.xml'],
        ['danmaku-search','弹幕搜索 / 候选词','弹幕与字幕','local_component/src/main/res/layout/dialog_search_danmu.xml'],
        ['danmaku-download','下载弹幕','弹幕与字幕','local_component/src/main/res/layout/dialog_danmu_dowanload.xml'],
        ['subtitle-search','网络字幕搜索','弹幕与字幕','local_component/src/main/res/layout/activity_shooter_subtitle.xml'],
        ['subtitle-detail','字幕详情 / 下载','弹幕与字幕','local_component/src/main/res/layout/dialog_subtitle_detail.xml'],
        ['subtitle-files','字幕压缩包文件列表','弹幕与字幕','local_component/src/main/res/layout/dialog_subtitle_file_list.xml'],
        ['subtitle-secret','字幕搜索密钥','弹幕与字幕','local_component/src/main/res/layout/dialog_shooter_secret.xml'],
        ['segment','分词 / 搜索候选词','弹幕与字幕','local_component/src/main/res/layout/dialog_segment_word.xml'],
        ['font-cache','缓存目录字体','弹幕与字幕','storage_component/src/main/res/layout/dialog_font_cache_progress.xml'],
        ['file-picker','文件 / 目录选择','公共界面','core_ui_component/src/main/res/layout/dialog_file_manager.xml'],
        ['confirm','确认 / 取消弹窗','公共界面','core_ui_component/src/main/res/layout/dialog_common.xml'],
        ['edit','文本编辑弹窗','公共界面','core_ui_component/src/main/res/layout/dialog_common_edit.xml'],
        ['loading','加载弹窗','公共界面','core_ui_component/src/main/res/layout/dialog_base_loading.xml'],
        ['splash','启动页','公共界面','app/src/main/res/layout/activity_splash.xml']
    ].map(([id,title,group,source]) => ({id,title,group,source}));
    const byPage = Object.fromEntries(pageRecords.map(record => [record.id,record]));
    const scenes = {normal:'常规',empty:'空状态',loading:'加载中',error:'失败 / 重试',expired:'登录 / 授权过期',long:'长标题',missing:'文件不可用',noart:'缺少图片',seasons:'多季 / 特别篇',first:'首集',last:'末集',single:'单文件',unseekable:'不可快进',tracksEmpty:'无可用轨道'};
    let route = {page:'home',params:{}};
    let scene = 'normal', font = 1;
    let overlays = [], panels = [];
    let playback = {film:'nia',episode:3,season:1,source:'cloud115',position:608,playing:false,controls:true,feedback:'',seeking:false};
    let sourceDraft = null, autoSaveTimer, toastTimer, feedbackTimer, controllerTimer, asyncVersion = 0;
    const initialUi = {category:'playback',advanced:'video',filter:'all',season:1,tab:'简介',bindTab:'danmaku',scanTab:'scan',selectedFile:0,fileSearch:'',fileSort:'名称升序',folder:[],source:'cloud115',search:'',subtitleQuery:'',animeQuery:''};
    const ui = structuredClone(initialUi);
    const routeFrames = new Map();
    let currentEntry = 0, routeSerial = 0, lastExit = 0;

    function b(key,label,action,extra = '',classes = 'btn') {
        return `<button class="${classes}" data-key="${esc(key)}" data-action="${esc(action)}" ${extra}>${label}</button>`;
    }
    function row(key,title,subtitle,action,extra = '',value = '') {
        return b(key,`<span class="grow">${esc(title)}${subtitle?`<small>${esc(subtitle)}</small>`:''}</span>${value?`<span class="value">${value}</span>`:icon('chevron')}`,action,extra,'list-row');
    }
    function field(key,label,value = '',type = 'text',extra = '') {
        const input = `<input id="field-${esc(key)}" data-key="field-${esc(key)}" data-field="${esc(key)}" type="${type}" value="${esc(value)}" aria-label="${esc(label)}" autocomplete="off" ${extra}>`;
        return `<label class="form-field"><span>${esc(label)}</span>${type==='password'?`<div class="password-wrap">${input}${b('eye-'+key,icon('eye'),'password-visibility',`data-target="field-${esc(key)}" aria-label="显示或隐藏${esc(label)}"`,'')}</div>`:input}</label>`;
    }
    function toggle(key,title,summary = '',value = store.settings[key],action = 'toggle-setting') {
        return b('pref-'+key,`<span class="preference-label">${esc(title)}${summary?`<small>${esc(summary)}</small>`:''}</span><span class="switch ${value?'on':''}" aria-hidden="true"></span>`,action,`data-setting="${esc(key)}" role="switch" aria-checked="${!!value}"`,'preference');
    }
    function title(text,actions = '') { return `<div class="page-title"><h1>${esc(text)}</h1>${actions}</div>`; }
    function page(text,content,actions = '',toolbar = false) { return `<section class="page ${toolbar?'toolbar-page':''}">${toolbar?`<header class="native-toolbar">${esc(text)}</header>`:title(text)}${content}${actions?`<div class="footer-actions">${actions}</div>`:''}</section>`; }
    function nav(active = route.page) {
        return `<header class="topnav"><div class="brand"><span class="brand-mark">${icon('play')}</span>DDPlayTV</div><nav class="nav-items" aria-label="主导航">${[['home','首页'],['library','媒体库'],['search','搜索'],['settings','设置']].map(([key,label])=>b('nav-'+key,label,'navigate',`data-page="${key}" aria-current="${active===key?'page':'false'}"`,active===key?'active':'')).join('')}</nav><time class="clock">${clock()}</time></header>`;
    }
    function clock() { return new Intl.DateTimeFormat('zh-CN',{hour:'2-digit',minute:'2-digit',hour12:false,timeZone:'Asia/Shanghai'}).format(new Date()); }
    function film(id = route.params.film || 'nia') { return films.find(item => item.id === id) || films[1]; }
    function source(id = ui.source) { return store.sources.find(item => item.id === id) || store.sources[0]; }
    function art(index) { return window.reviewArtwork(index % films.length, films).replace('url("', "url('").replace(/"\)$/, "')"); }
    function background(item) { return scene!=='noart'&&item.image ? `url('${item.image}')` : art(films.indexOf(item)); }
    function fileName(item = film(playback.film),episode = playback.episode,season = playback.season,ext = 'mkv') { return item.kind==='movie'?`${item.title} (${item.year}).${ext}`:`${item.title} - S${String(season).padStart(2,'0')}E${String(episode).padStart(2,'0')}.${ext}`; }
    function historyKey(id = playback.film,episode = playback.episode,src = playback.source,season = playback.season) { return `${id}:${season===1?episode:`s${season}e${episode}`}:${src}`; }
    function historyParts(key) { const [id,part,src]=key.split(':');const match=/^s(\d+)e(\d+)$/.exec(part);return {id,episode:Number(match?match[2]:part),season:match?Number(match[1]):1,src}; }
    function latestHistory(id) { const key=store.historyLatest[id]||Object.keys(store.history).find(key=>key.startsWith(id+':'));return key?{key,...historyParts(key),position:store.history[key]||0}:null; }
    function bindingId() { return route.params.film||playback.film; }
    function seasonCount(item,season = playback.season) { return item.kind==='movie'?1:season===2?6:season===0?2:item.count; }
    function time(seconds) { const value=Math.max(0,Math.floor(seconds));return value>=3600?`${Math.floor(value/3600)}:${String(Math.floor(value%3600/60)).padStart(2,'0')}:${String(value%60).padStart(2,'0')}`:`${String(Math.floor(value/60)).padStart(2,'0')}:${String(value%60).padStart(2,'0')}`; }
    function progress(item,episode = 1,src = item.source,season = ui.season) { return Math.round((store.history[historyKey(item.id,episode,src,season)] || 0) / item.duration * 100); }
    function card(item,index = 0,action = 'open-detail',portrait = false) {
        if(portrait)return b('film-'+item.id,`<div class="thumbnail" style="background-image:${background(item)}"></div><span class="card-title">${esc(item.title)}</span>`,'open-anime',`data-film="${item.id}"`,'anime-card');
        const recentEntry=latestHistory(item.id);
        const watched=recentEntry?Math.round(recentEntry.position/item.duration*100):0;
        const episode=recentEntry?.episode||1;
        return b('film-'+item.id,`<div class="thumbnail" style="background-image:${background(item)}">${watched?`<span class="progress"><i style="width:${Math.min(100,watched)}%"></i></span>`:''}</div><span class="card-title">${esc(scene==='long'?item.title+' · 特别收藏完整版（含未公开片段）':item.title)}</span><span class="card-sub">${item.kind==='tv'?`第 ${episode} 集 · `:''}${watched?`已观看 ${watched}%`:`${item.year} · ${item.kind==='tv'?'剧集 / 番剧':'电影'}`}</span>`,action,`data-film="${item.id}" data-index="${index}"`,'media-card'+(portrait?' portrait':''));
    }
    function stateBody(emptyTitle = '暂无内容',emptyText = '',retryAction = 'retry') {
        if (scene==='normal'||!['empty','loading','error','expired'].includes(scene)) return '';
        if (scene==='loading') return `<div class="empty-state"><i class="spinner"></i><p>正在读取…</p></div>`;
        if (scene==='empty') return `<div class="empty-state">${icon('folder')}<h2>${esc(emptyTitle)}</h2><p>${esc(emptyText)}</p></div>`;
        return `<div class="empty-state">${icon('info')}<h2>${scene==='expired'?'授权已失效':'加载失败'}</h2><p>${scene==='expired'?'请重新授权后再试。':'暂时无法连接，请检查网络后重试。'}</p>${b('retry',scene==='expired'?'重新授权':'重试',scene==='expired'?'reauthorize':retryAction,'','btn primary')}</div>`;
    }
    function home() {
        const featured=film(store.recent[0] || 'sea');
        return `<div class="home-art" style="background-image:${background(featured)}"></div>${nav('home')}<div class="home-scroll" data-scroll="home"><section class="home-copy"><span class="eyebrow">D D P L A Y T V · ${scene==='empty'?'你的私人放映室':'继续观看'}</span><h1>${scene==='loading'?'正在读取观看足迹…':scene==='empty'?'让故事继续':esc(scene==='long'?film('nia').title:featured.title)}</h1><div class="meta"><span>${featured.kind==='tv'?`第 ${latestHistory(featured.id)?.episode||1} 集 · ${featured.episode}`:featured.episode}</span><span class="badge">1080P</span><span>${Math.round(featured.duration/60)} 分钟</span></div><p>${scene==='empty'?'添加媒体来源，开启你的观影时光。':'有些故事，值得慢慢看。<br>从上次停下的地方，再次出发。'}</p>${b('resume',icon('play')+(scene==='empty'?'浏览媒体库':'继续播放'),scene==='empty'?'navigate':'resume-film',scene==='empty'?'data-page="library"':`data-film="${featured.id}"`,'btn primary')}</section><div class="section-heading"><h2>你的观看足迹</h2></div>${stateBody('还没有观看记录','播放后，会在这里保留观看足迹。')||`<div class="cards">${store.recent.map(id=>card(film(id))).join('')}</div>`}</div>`;
    }
    function sourceStrip() {
        return `<div class="source-strip scroll-x" data-scroll="sources">${store.sources.map(item=>b('source-'+item.id,icon(item.type==='local'?'drive':'folder')+esc(item.name),'browse-source',`data-source="${item.id}" title="${esc(item.url)}"`,'source-pill')).join('')}${b('add-source','＋ 添加来源','open-source-picker','','source-pill')}</div>`;
    }
    function library() {
        return `${nav('library')}<section class="shell-content"><h1 class="library-heading">媒体库</h1><p class="caption" style="margin-top:15px">全部来源  ›  视频</p>${sourceStrip()}<div class="section-heading"><h2>最近添加</h2><span class="inline">${b('metadata-tasks','资料与任务','navigate','data-page="tasks"','text-btn')}${b('all-works','全部作品  ›','navigate','data-page="works"','text-btn')}</span></div>${stateBody('还没有已入库作品。','打开来源目录，选择识别或扫描目录。')||`<div class="scroll" data-scroll="library" style="height:420px"><div class="cards library-cards">${films.map(item=>card(item)).join('')}</div></div>`}</section>`;
    }
    const listOptions = {
        player_type:['Media3 Player','mpv Player'],exo_local_proxy_mode:['关闭','自动（推荐）','强制开启'],mpv_local_proxy_mode:['关闭','自动（推荐）','强制开启'],mpv_audio_output:['默认（交给 MPV）','OpenSL ES 优先','AudioTrack 优先'],mpv_video_sync:['默认（交给 MPV）','audio','display-resample（推荐）','display-resample-vdrop','display-resample-desync','display-tempo','display-vdrop','display-adrop','display-desync','desync'],danmu_language:['原始','简体中文','繁体中文']
    };
    function preference(item) {
        const key=item.key, value=store.settings[key];
        if (item.type==='SwitchPreference') return toggle(key,item.title,item.summary||'');
        if (item.type==='SeekBarPreference') return `<div class="preference"><span class="preference-label">${esc(item.title)}<small>${esc(item.summary||'')}</small><span class="pref-slider"><input data-key="pref-${key}" type="range" data-pref-range="${key}" min="${item.min||0}" max="${item.max||100}" step="${item.seekBarIncrement||1}" value="${value||0}" aria-label="${esc(item.title)}"><output data-output="${key}">${value||0}</output></span></span></div>`;
        const staticKeys=['app_version','http_log_server_address','http_log_server_storage_usage','subtitle_session_status','bugly_status'];
        const summary=key==='app_version'?'4.2.8':(item.type==='ListPreference'||item.type==='EditTextPreference')?(value||item.summary||'未设置'):item.summary;
        const label=`<span class="preference-label">${esc(item.title)}${summary?`<small>${esc(summary)}</small>`:''}</span>${staticKeys.includes(key)?'':`<span class="preference-value">${icon('chevron')}</span>`}`;
        if (staticKeys.includes(key)) return `<div class="preference" data-key="info-${key}">${label}</div>`;
        return b('pref-'+key,label,'preference',`data-setting="${esc(key)}"`,'preference');
    }
    function prefList(type,compact = false,section = '') {
        let items=native.preferences[type] || [];
        const mpv=store.settings.player_type==='mpv Player';
        if (type==='player') items=items.filter(item=>compact?['player_type','auto_play_next'].includes(item.key):!(mpv?['exo_proxy_range_interval_ms','exo_local_proxy_mode','surface_renders']:['mpv_proxy_range_interval_ms','mpv_local_proxy_mode','mpv_audio_output','mpv_video_sync']).includes(item.key));
        if (section) items=items.filter(item=>(section==='media'?['metadata_settings','hide_file']:['app_version','license','about_us']).includes(item.key));
        if (type==='app'&&!section&&!store.settings.backup_domain_enable) items=items.filter(item=>item.key!=='backup_domain_address');
        let previous='', html='';
        for(const item of items){if(!compact&&!section&&item.group&&item.group!==previous)html+=`<p class="pref-heading">${esc(item.group)}</p>`;previous=item.group;html+=preference(item);}
        return html;
    }
    function prefLink(key,label,summary,target,params = '') { return b(key,`<span class="preference-label">${label}<small>${summary}</small></span><span class="preference-value">${icon('chevron')}</span>`,'navigate',`data-page="${target}" ${params}`,'preference'); }
    function settings() {
        const categories=[['playback','播放'],['captions','字幕与弹幕'],['media','媒体与存储'],['about','关于']];
        let body='';
        if(ui.category==='playback')body=prefList('player',true)+prefLink('advanced','高级播放设置','视频输出、音频与网络播放选项','player-settings');
        if(ui.category==='captions')body=toggle('auto_load_same_name_subtitle','自动加载字幕','播放时加载同文件夹内的同名字幕')+toggle('auto_load_same_name_danmu','自动加载弹幕','播放时加载同文件夹内的同名弹幕')+prefLink('subtitle-settings','字幕设置','匹配、加载与显示偏好','subtitle-settings')+prefLink('danmaku-settings','弹幕设置','匹配、加载与显示偏好','danmaku-settings');
        if(ui.category==='media')body=prefList('app',false,'media')+prefLink('manage-sources','管理媒体来源','本地文件与网络媒体','library');
        if(ui.category==='about')body=prefList('app',false,'about')+prefLink('account-tools','账户与工具','账户、收藏、字幕搜索与应用工具','account')+prefLink('app-advanced','应用高级设置','主题、启动页与网络服务','app-settings');
        return `${nav('settings')}<section class="shell-content"><h1 class="library-heading">设置</h1><div class="settings-layout"><nav class="category-list" aria-label="设置分类">${categories.map(([id,label])=>b('category-'+id,label,'settings-category',`data-category="${id}" aria-pressed="${ui.category===id}"`,ui.category===id?'selected':'')).join('')}</nav><div class="settings-right"><h2>${categories.find(([id])=>id===ui.category)[1]}</h2><div class="preference-group" data-scroll="settings">${body}</div></div></div></section>`;
    }
    function advancedSettings() {
        const tabs=[['video','视频'],['danmu','弹幕'],['subtitle','字幕']];
        const type=ui.advanced==='video'?'player':ui.advanced;
        return page('播放器设置',`<div class="advanced-settings"><nav class="category-list"><p class="caption" style="padding:12px">偏好设置</p>${tabs.map(([id,label])=>b('advanced-'+id,label,'advanced-category',`data-category="${id}" aria-pressed="${ui.advanced===id}"`,ui.advanced===id?'selected':'')).join('')}</nav><section class="preference-group" data-scroll="advanced">${prefList(type)}</section></div>`,'',true);
    }
    function works() {
        const available=films, filtered=ui.filter==='movies'?available.filter(item=>item.kind==='movie'):ui.filter==='series'?available.filter(item=>item.kind==='tv'):available;
        const content=ui.filter==='unmatched'?`<div class="row-list">${row('unmatched-file','Unknown.Documentary.2026.mkv','客厅 NAS · 尚未识别','navigate','data-page="match"')}${row('unmatched-file-2','Recording_20261111.mp4','本地媒体库 · 尚未识别','navigate','data-page="match"')}</div>`:`<div class="cards library-cards">${filtered.map(item=>card(item)).join('')}</div>`;
        return page('已入库作品',`<nav class="tabs">${[['all','全部'],['movies','电影'],['series','剧集 / 番剧'],['unmatched','待识别文件']].map(([id,label])=>b('filter-'+id,label,'works-filter',`data-filter="${id}" aria-pressed="${ui.filter===id}"`,ui.filter===id?'selected':'')).join('')}</nav><p class="caption">${ui.filter==='unmatched'?'2 个待识别文件':`${filtered.length} 部作品`}</p><div class="scroll grow" data-scroll="works">${stateBody('还没有已入库作品','从媒体来源识别或扫描后，作品会出现在这里。')||content}</div>`);
    }
    function detail() {
        const item=film(), movie=item.kind==='movie', loading=scene==='loading', empty=scene==='empty', missing=scene==='missing';
        const count=movie?1:ui.season===2?6:ui.season===0?2:item.count;
        const recentEntry=latestHistory(item.id), selected=movie?1:recentEntry?.season===ui.season?recentEntry.episode:1, src=recentEntry?.src||item.source;
        const watched=progress(item,selected,src), artMissing=scene==='noart';
        const action=loading?'正在读取':empty?'暂无可播放文件':missing?'上次文件不可用':`${recentEntry?'继续播放':'开始观看'}${movie?'':` · 第 ${selected} 集`}`;
        const header=`<header class="sc-top"><div class="sc-top-left"><div class="sc-brand"><span class="sc-brand-mark">${icon('play')}</span>DDPlayTV</div><span>作品详情</span></div><span>${esc(source(src).name)} · 媒体库</span></header>`;
        const hero=`<section class="sc-hero"><div class="sc-copy"><div class="sc-eyebrow">${loading?'你的私人放映室':'回到故事之中'}</div><h1 class="sc-title">${loading?'正在读取作品资料…':esc(scene==='long'?item.title+'：第二人生与未知世界的冒险篇章':item.title)}</h1>${loading?'':`<div class="sc-meta"><span>${item.year}</span><i></i><span>${movie?'剧情':'动画 · 奇幻'}</span><span class="sc-type">${movie?'电影':'剧集'}</span></div><p class="sc-overview">${esc(item.overview)}</p>`}<div class="sc-actions">${b('resume',icon('play')+action,'play-detail',`data-episode="${selected}" ${loading||empty||missing?'disabled':''}`,'sc-play')}${loading?'':b('synopsis','完整简介','synopsis','','sc-secondary')+b('manage','管理资料','manage-metadata','','sc-manage')}</div><div class="sc-progress-note">${watched&&!loading?`<span class="sc-mini-track"><i style="width:${watched}%"></i></span>`:''}${loading?'':empty?'文件入库后，可在这里开始观看':`${movie?'':`第 ${ui.season} 季 · 第 ${selected} 集 · `}${missing?'进度已保留 · 原文件暂不可用':`本${movie?'文件':'集'} ${watched}%`}`}</div></div></section>`;
        const seasons=!movie&&(scene==='seasons'||route.params.seasons)?[1,2,0].map(n=>b('season-'+n,n===0?'特别篇':`第 ${n} 季`,'season',`data-season="${n}" aria-pressed="${ui.season===n}"`,'sc-season')).join(''):`<span class="sc-season-label">${movie?'':`第 ${ui.season} 季`}</span>`;
        const names=['自黑暗中浮现','王都的工作','舞台落幕之后'];
        const episodeCards=Array.from({length:count},(_,i)=>{const n=i+1;const picture=artMissing||n>4?'':n===1?oldArt+'episode-1.png':n===2?oldArt+'episode-2.png':artwork+(n===3?'scene-3.jpg':'scene-1.jpg');const recent=n===selected&&recentEntry?.season===ui.season;const p=progress(item,n,src);return b('episode-'+n,`<div class="sc-still">${picture?`<img src="${picture}" alt="">`:`<span class="sc-placeholder">${String(n).padStart(2,'0')}</span>`}${recent?'<span class="sc-badge">上次观看</span>':''}${p?`<span class="sc-card-progress"><i style="width:${p}%"></i></span>`:''}</div><span class="sc-card-name">${movie?esc(fileName(item,1)):String(n).padStart(2,'0')+' · '+(ui.season===0?'特别篇 '+n:names[i]||'第 '+n+' 集')}</span><span class="sc-card-sub">${missing&&recent?'原文件暂不可用 · ':recent?`本集 ${p}% · `:''}${recent?'<b>2 个版本</b>':esc(source(src).name)}</span>`,'episode-versions',`data-episode="${n}"`,'sc-episode');}).join('');
        const content=loading?`<div class="sc-episodes">${[1,2,3,4].map(()=>'<div style="flex:0 0 300px"><div class="sc-skeleton"></div><div class="sc-skeleton-line"></div></div>').join('')}</div>`:empty?`<div class="sc-empty"><strong>还没有发现这部作品的文件</strong><p>作品资料会保留，先到媒体库查看来源。</p>${b('browse','浏览媒体库','navigate','data-page="library"','sc-secondary')}</div>`:`<div class="sc-episodes" data-scroll="episodes">${episodeCards}</div>`;
        return `<div class="sc-screen ${artMissing||loading?'sc-no-art':''}" style="--fs:${font}" data-scroll="detail"><div class="sc-art">${!artMissing&&!loading?`<img src="${item.image||background(item).slice(5,-2)}" alt="">`:''}</div>${header}<main class="sc-content">${hero}<section class="sc-shelf"><div class="sc-shelf-heading"><h2>${movie?'影片文件':'剧集'}</h2><span class="sc-count">${loading?'读取中':movie?'2 个版本':`${empty?0:count} 集已入库`}</span><div class="sc-seasons">${seasons}</div></div>${scene==='error'?'<p class="sc-alert">暂时无法连接来源，播放进度已保留。可重试播放，或选择其他文件版本。</p>':''}${content}</section></main></div>`;
    }
    function directoryEntries() {
        if (!ui.folder.length) return ['Anime','chara card','Comic','Movies','Music','TV'].map(name=>({name,folder:true}));
        if(ui.folder.length===1&&ui.folder[0]==='Anime')return [{name:film('nia').title,folder:true,film:'nia'},{name:'药屋少女的呢喃',folder:true,film:'apothecary'},{name:'山野之间',folder:true,film:'mountain'},{name:'Subtitles',folder:true},{name:'Fonts',folder:true}];
        if(ui.folder.at(-1)==='Fonts')return ['NotoSansSC-Regular.otf','NotoSansCJK-Bold.ttc','SourceHanSansSC.ttf'].map(name=>({name,ext:'ttf'}));
        if(ui.folder.at(-1)==='Subtitles')return ['简体中文.ass','English.srt','简繁双语.ass'].map(name=>({name,ext:name.split('.').at(-1)}));
        const item=ui.folder[0]==='Movies'?film('sea'):film(ui.folder.at(-1)==='药屋少女的呢喃'?'apothecary':'nia');
        const entries=Array.from({length:item.kind==='movie'?3:12},(_,i)=>({name:fileName(item,i+1,1,i===1?'mp4':'mkv'),film:item.id,episode:i+1,ext:'mkv',size:i%2?'1.42 GB':'824 MB'}));
        entries.push({name:item.title+' - S01E03.ass',film:item.id,ext:'ass'},{name:item.title+' - S01E03.xml',film:item.id,ext:'xml'},{name:'字幕',folder:true},{name:'Fonts',folder:true});
        if(store.settings.hide_file)entries.push({name:'.nomedia',ext:'nomedia'});
        return entries;
    }
    function visibleFiles() { let entries=directoryEntries().filter(item=>item.name.toLowerCase().includes(ui.fileSearch.toLowerCase()));if(ui.fileSort.includes('降序'))entries=entries.slice().reverse();if(ui.fileSort.includes('大小'))entries=entries.slice().sort((a,b)=>(a.size||'').localeCompare(b.size||''));return entries; }
    function previewMarkup(entry = visibleFiles()[ui.selectedFile] || visibleFiles()[0]) {
        if(!entry)return `<div class="file-preview-art">${icon('folder')}</div><div class="file-preview-copy"><h2>当前目录</h2><p>选择文件以查看详细信息。</p></div>`;
        const item=entry.film?film(entry.film):null;
        return `<div class="file-preview-art" ${!entry.folder&&item?`style="background-image:${background(item)}"`:''}>${entry.folder?icon('folder'):!item?icon('file'):''}</div><div class="file-preview-copy"><h2>${esc(entry.name)}</h2><p>${entry.folder?'文件夹':`${entry.ext.toUpperCase()} · ${entry.size||'128 KB'}`}</p><p>当前位置</p><p>${esc(source().name)} / ${esc(ui.folder.join(' / ')||'根目录')}</p>${!entry.folder&&entry.film?`<p>${time(store.history[`${entry.film}:${entry.episode}:${ui.source}`]||0)} / ${time(film(entry.film).duration)}</p>`:''}</div>`;
    }
    function filesPage() {
        const entries=visibleFiles();
        return `${nav('library')}<div class="file-toolbar"><div class="grow"><h1>${esc(source().name)}</h1><p class="caption">浏览文件</p></div>${b('file-search',icon('search')+'搜索','file-search')}${b('file-sort',icon('sort')+esc(ui.fileSort),'file-sort')}${b('file-refresh',icon('refresh')+'刷新','file-refresh')}${b('file-tools','⋯','file-tools','aria-label="目录工具"')}</div><nav class="file-breadcrumb" aria-label="当前目录">${b('path-root','根目录','file-path','data-depth="0"','')}${ui.folder.map((folder,i)=>`${icon('chevron')}${b('path-'+i,esc(folder),'file-path',`data-depth="${i+1}"`,'')}`).join('')}<span>${ui.fileSearch?'搜索结果 · ':''}${entries.length} 个${entries.every(e=>e.folder)?'文件夹':'项目'}</span></nav><div class="file-split"><section class="file-rows" data-scroll="files">${stateBody('当前目录为空',ui.fileSearch?'没有匹配的文件':'这里还没有文件。')||entries.map((entry,i)=>`<div class="file-item">${b('file-'+i,icon(entry.folder?'folder':'file')+`<span class="file-copy">${esc(scene==='long'&&i===0?entry.name+' · 1080p HEVC FLAC ASS 特别收藏完整版本':entry.name)}${!entry.folder?`<small>${entry.size||'128 KB'} · ${entry.ext.toUpperCase()}</small>`:''}</span>`+(entry.folder?icon('chevron'):''),'file-open',`data-file-index="${i}"`,'file-main')}${!entry.folder?b('file-more-'+i,'⋯','file-context',`data-file-index="${i}" aria-label="${esc(entry.name)}的更多操作"`,'file-more'):''}</div>`).join('')}</section><aside class="file-preview" id="file-preview">${previewMarkup()}</aside></div><p class="file-status">${scene==='loading'?'正在读取目录…':scene==='error'?'读取目录失败，可重试。':ui.fileSearch?`正在筛选「${esc(ui.fileSearch)}」`:'已全部显示'}</p>`;
    }
    function playControl(key,label,action,graphic = key,classes = '',permanent = true) {
        const slashed=(key==='subtitle'&&store.subtitle==='关')||(key==='danmaku'&&!store.danmaku);
        const glyph=slashed?icon(graphic).replace('</svg>','<path d="M3 2 22 22" stroke-width="2.2"/></svg>'):icon(graphic);
        return `<div class="player-control-wrap ${key==='play'?'play-wrap':''}">${b('control-'+key,glyph,action,`aria-label="${esc(label)}"`,'player-control '+classes)}<span class="${permanent?'':'focus-label'}">${label}</span></div>`;
    }
    function playerPage() {
        const item=film(playback.film), count=scene==='single'?1:seasonCount(item), controls=playback.controls;
        const n=playback.episode;
        const body=`<div class="player-frame" style="background-image:url('${artwork}scene-3.jpg');background-size:${store.aspect==='原始比例'?'contain':store.aspect==='4:3'?'75% 100%':'cover'};background-repeat:no-repeat"></div>${store.danmaku?`<div class="danmaku-layer" style="opacity:${store.danmakuStyle.opacity/100};font-size:${store.danmakuStyle.size*.3}px;max-height:${store.danmakuConfig.lines*52}px">${['好故事值得慢慢看','欢迎来到 DDPlayTV','一起继续这段旅程'].filter(text=>!store.blockedWords.some(word=>text.includes(word))).map((text,i)=>`<span class="danmaku-line" style="--i:${i};animation-duration:${22*100/store.danmakuStyle.speed}s">${text}</span>`).join('')}</div>`:''}<div class="player-subtitle" style="font-size:${32*store.subtitleStyle.size/100}px;color:${store.subtitleStyle.color};opacity:${store.subtitleStyle.opacity/100};bottom:${51+store.subtitleStyle.vertical}px">${store.subtitle==='关'?'':'为什么那次衣服没被撞破啊？'}</div>`;
        const chrome=controls?`<header class="player-top"><span class="player-title">${esc(fileName(item))}</span><time class="clock">${clock()}</time>${b('player-settings',icon('settings'),'open-player-panel','data-panel="settings" aria-label="播放设置"','player-setting-button')}</header><section class="player-bottom"><div class="player-time"><time id="position">${time(playback.position)}</time><span class="decode">${store.settings.player_type==='mpv Player'?'mpv':'HW'}</span><time>${time(item.duration)}</time></div><input class="timeline" aria-label="播放进度" type="range" min="0" max="${item.duration}" value="${playback.position}" step="1" tabindex="-1" style="--progress:${playback.position/item.duration*100}%" ${scene==='unseekable'?'disabled':''}><div class="transport">${playControl('play',playback.playing?'暂停':'播放','toggle-play',playback.playing?'pause':'play','',false)}${count>1?playControl('previous','上一集','previous','previous','episode-control',false)+playControl('next','下一集','next','next','episode-control',false)+playControl('picker','选集','open-player-panel','picker','',true):'<span class="caption" style="margin:22px">单个视频</span>'}</div><div class="player-tracks">${playControl('subtitle','字幕','open-player-panel','subtitle')}${playControl('audio','音轨','open-player-panel','audio')}${playControl('danmaku',store.danmaku?'弹幕开':'弹幕关','toggle-danmaku','danmaku')}</div></section>`:'';
        const status=['loading','error','expired'].includes(scene)?`<div class="player-status">${scene==='loading'?'<i class="spinner"></i><p>正在准备播放…</p>':`<p>${scene==='expired'?'来源授权已失效':'播放失败，请重试或选择其他来源'}</p>${b('player-retry','重试播放','player-retry','','btn primary')}`}</div>`:'';
        return `<section class="player ${playback.playing?'':'paused'}">${body}${chrome}${status}${playback.feedback?`<div class="seek-feedback">${esc(playback.feedback)}</div>`:''}${panels.length?panelMarkup():''}</section>`;
    }
    function panelChoice(key,title,value,selected,action = 'panel-select') {
        return b(key,`<span class="grow">${esc(title)}</span>${selected?`<span class="check">${icon('check')}</span>`:''}`,action,`data-value="${esc(value)}" aria-pressed="${!!selected}"`,'list-row'+(selected?' selected':''));
    }
    function panelSlider(key,label,value,min,max,step = 1,kind = 'subtitleStyle') {
        return `<div class="panel-slider"><label for="slider-${key}"><span>${label}</span><output data-style-output="${key}">${value}</output></label><input id="slider-${key}" data-key="slider-${key}" data-style="${key}" data-kind="${kind}" type="range" min="${min}" max="${max}" step="${step}" value="${value}" aria-label="${label}"></div>`;
    }
    function panelMarkup() {
        const current=panels.at(-1), kind=current.kind;
        if(kind==='subtitle')return `<div class="side-scrim"></div><section class="quick-menu" role="dialog" aria-modal="true" aria-label="字幕"><h2>字幕</h2><div class="quick-list">${['关',...(scene==='tracksEmpty'?[]:['简体中文','English','简体中文 / English · 内嵌 ASS · 经过本地缓存的超长字幕轨道名称'])].map((name,i)=>b('track-'+i,`<span class="track-name ${name.length>28?'long-name':''}"><span>${esc(name)}</span></span><span class="check">${icon('check')}</span>`,'select-subtitle',`data-value="${esc(name)}" aria-pressed="${name===store.subtitle}"`,'quick-option'+(name===store.subtitle?' selected':''))).join('')}</div></section>`;
        let heading='', body='', note='返回键逐层返回';
        if(kind==='settings'){
            heading='播放设置';
            const groups=[['视频',[['audio','音轨'],...(scene==='single'?[]:[['video-track','视频轨']]),['aspect','比例'],['speed','倍速']]],['弹幕',[['danmaku-tracks','弹幕轨'],['danmaku-config','配置'],['danmaku-style','样式'],['danmaku-time','时间']]],['字幕',[['subtitle-style','样式与位置'],['subtitle-time','时间同步'],['subtitle-add','添加外挂字幕']]],['其它',[['auto-next','顺序播放']]]];
            body=groups.map(([group,entries])=>`<p class="pref-heading">${group}</p>${entries.map(([key,label])=>row('panel-'+key,label,'',key==='auto-next'?'toggle-setting':key==='subtitle-add'?'add-player-subtitle':'open-player-panel',key==='auto-next'?'data-setting="auto_play_next"':`data-panel="${key}"`,key==='auto-next'?`<span class="switch ${store.settings.auto_play_next?'on':''}"></span>`:'')).join('')}`).join('');
        } else if(kind==='picker'){
            heading='选集';const item=film(playback.film);body=`<p class="caption">${esc(item.title)}</p>${(playback.multiSeason?[1,2]:[playback.season]).map(season=>`<p class="pref-heading">${season===0?'特别篇':`第 ${season} 季`}</p>${Array.from({length:seasonCount(item,season)},(_,i)=>panelChoice(season===1?'pick-'+(i+1):`pick-s${season}-${i+1}`,`第 ${i+1} 集`,i+1,playback.episode===i+1&&playback.season===season,'pick-episode').replace('data-value=',`data-season="${season}" data-value=`)).join('')}`).join('')}`;
        } else if(kind==='audio'||kind==='video-track'){
            heading=kind==='audio'?'音轨':'视频轨';const values=kind==='audio'?['日语 · 立体声','中文 · 立体声','English · AAC 5.1']:['1080P · HEVC','720P · AVC'];
            body=scene==='tracksEmpty'?'<div class="empty-state"><p>暂无可用轨道</p></div>':values.map((value,i)=>panelChoice('track-'+i,value,value,kind==='audio'?store.audio===value:store.video===value)).join('');
        } else if(kind==='speed'){
            heading='播放倍速';body=[.5,.75,1,1.25,1.5,1.75,2,3].map(value=>panelChoice('speed-'+value,value+'×',value,store.speed===value)).join('')+b('reset-speed','重置速度','reset-speed','','btn');
        } else if(kind==='aspect'){
            heading='画面比例';body=['默认','16:9','4:3','铺满','原始比例'].map((value,i)=>panelChoice('aspect-'+i,value,value,store.aspect===value)).join('');
        } else if(kind==='subtitle-time'||kind==='danmaku-time'){
            heading='时间偏移';const key=kind==='subtitle-time'?'subtitleOffset':'danmakuOffset';body=`<p class="caption">修改即时生效</p><output class="offset-value" id="offset-value">${store[key].toFixed(1)}</output><div class="offset-grid">${[-10,10,-5,5,-.5,.5].map(value=>b('offset-'+value,(value>0?'+':'')+value,'offset',`data-value="${value}"`,'')).join('')}</div>${b('offset-reset','重置','offset-reset','','btn')}<p class="body-copy small" style="margin-top:20px">单位：秒<br>增加时间提前显示，减少时间延迟显示。</p>`;
        } else if(kind==='subtitle-style'){
            heading='字幕样式';body=b('reset-style','重置','reset-style','','text-btn')+panelSlider('size','字号',store.subtitleStyle.size,50,200)+panelSlider('stroke','描边宽度',store.subtitleStyle.stroke,0,10,.5)+['color','strokeColor'].map((key,i)=>`<div class="panel-slider"><label for="color-${key}">${i?'描边颜色':'文字颜色'}</label><input id="color-${key}" data-key="color-${key}" type="color" data-style="${key}" data-kind="subtitleStyle" value="${store.subtitleStyle[key]}" aria-label="${i?'描边颜色':'文字颜色'}"></div>`).join('')+panelSlider('opacity','透明度',store.subtitleStyle.opacity,0,100)+panelSlider('scale','字体缩放修正',store.subtitleStyle.scale,50,200)+panelSlider('vertical','垂直位置',store.subtitleStyle.vertical,-100,300);
        } else if(kind==='danmaku-style'){
            heading='弹幕样式';body=b('reset-style','重置','reset-style','','text-btn')+panelSlider('size','字号',store.danmakuStyle.size,50,200,5,'danmakuStyle')+panelSlider('speed','速度',store.danmakuStyle.speed,50,200,5,'danmakuStyle')+panelSlider('opacity','透明度',store.danmakuStyle.opacity,0,100,1,'danmakuStyle')+panelSlider('strokeOpacity','描边透明度',store.danmakuStyle.strokeOpacity,0,100,1,'danmakuStyle');
        } else if(kind==='danmaku-config'){
            heading='弹幕配置';body=`<p class="pref-heading">弹幕语言</p><div class="option-group">${['原始','简体','繁体'].map(value=>b('language-'+value,value,'danmaku-language',`data-value="${value}"`,store.danmakuConfig.language===value?'selected':'')).join('')}</div><p class="pref-heading">屏蔽设置</p>${row('block-words','关键词屏蔽',store.blockedWords.length+' 个词语','block-words')}${['scroll','top','bottom'].map((key,i)=>toggle(key,['滚动弹幕','顶部弹幕','底部弹幕'][i],'',store.danmakuConfig[key],'toggle-danmaku-type')).join('')}${panelSlider('lines','行数限制',store.danmakuConfig.lines,1,15,1,'danmakuConfig')}${row('danmaku-count','同屏弹幕数量',store.danmakuConfig.count,'danmaku-count')}`;
        } else if(kind==='danmaku-tracks'){
            heading='弹幕轨道';body=(scene==='tracksEmpty'?'<div class="empty-state"><p>暂无可用轨道</p></div>':panelChoice('danmaku-local','本地弹幕 · S01E03.xml','local',true))+b('add-track','添加轨道','add-danmaku-track','','btn')+b('track-style','显示样式','open-player-panel','data-panel="danmaku-style"','btn');
        }
        return `<div class="side-scrim"></div><aside class="player-panel ${kind==='picker'?'episode-picker':''}" role="dialog" aria-modal="true" aria-label="${heading}"><h2>${heading}</h2><div class="panel-content" data-scroll="panel">${body}</div><p class="panel-note">${note}</p></aside>`;
    }

    function account() {
        const tools=[['player-settings','播放设置','play'],['scan','扫描管理','search'],['cache','缓存管理','drive'],['folders','常用文件夹','folder'],['subtitle-search','字幕下载','subtitle'],['cast','投屏接收','cast'],['app-settings','应用设置','settings'],['developer','开发者选项','info']];
        return page('账户与工具',`<div class="scroll grow account-list" data-scroll="account"><div class="account-card" data-key="account-profile" data-action="account-profile" role="button" tabindex="0">${b('account-cover',native.covers[store.cover]||native.covers[0],'cover','aria-label="选择头像"','avatar')}<span class="grow"><strong>${esc(store.user?.name||'登录账号')}</strong></span><small class="caption">${store.user?'账户资料':'登录  ›'}</small></div>${row('follow','追番记录','','account-gated','data-page="follow"',store.user?store.follows.length+' 部':'—')}${row('cloud-history','云端历史','','account-gated','data-page="cloud-history"',store.user?store.cloudHistory.length+' 条':'—')}${tools.map(([id,label])=>row('tool-'+id,label,'','navigate',`data-page="${id}"`,id==='cast'&&store.settings.cast_enabled?'接收中':'')).join('')}</div>`,'',true);
    }
    function login() {
        return page('',`<div class="profile-grid native-split"><aside><h1>登录账户</h1><p class="body-copy">使用已有账户同步追番和观看记录。</p></aside><form id="login-form" class="surface scroll">${field('account',str('tips_input_account','账号'),route.params.account||'', 'text', 'required')}${field('password',str('tips_input_password','密码'),'', 'password', 'required')}<p class="field-error" id="login-error" role="status"></p>${b('login','登录','login','','btn primary')}<p class="caption" style="margin-top:24px">${scene==='expired'?'登录状态已过期，请重新登录。':''}</p></form></div>`,'',true);
    }
    function profile() {
        return page('用户信息',`<div class="profile-grid native-split"><aside><h1>账户资料</h1><p class="body-copy">管理头像、昵称与密码。</p></aside><div class="surface scroll profile-fields"><p class="pref-heading">账号信息</p><div class="list-row"><span class="muted">账号</span><span class="grow">${esc(store.user?.account||'demo')}</span><span class="avatar">${native.covers[store.cover]||native.covers[0]}</span></div>${b('profile-name',`<span class="muted">昵称</span><span class="grow">${esc(store.user?.name||'我的账户')}</span><span class="caption">修改  ›</span>`,'profile-name','','list-row')}<p class="pref-heading">安全信息</p>${b('profile-password','<span class="grow muted">密码</span><span class="caption">修改  ›</span>','password','','list-row')}</div></div>`,'',true).replace('</header>',`${b('logout','退出登录','logout','','text-btn')}</header>`);
    }
    function animeList() {
        const follow=route.page==='follow', list=follow?store.follows:store.cloudHistory;
        const filtered=list.map(id=>film(id)).filter(item=>item.title.includes(ui.animeQuery));
        return page(follow?'我的追番':'云端播放历史',`<div class="inline"><input data-key="anime-search" id="anime-search" value="${esc(ui.animeQuery)}" placeholder="搜索当前列表" aria-label="搜索当前列表">${b('anime-clear','清空','anime-clear')}${b('anime-refresh','刷新','retry')}</div><p class="caption">${filtered.length} 部番剧</p><div class="scroll grow" data-scroll="anime-list">${stateBody(follow?'还没有追番记录':'还没有云端历史')||`<div class="anime-list-grid">${filtered.map(item=>card(item,0,'open-anime',true)).join('')}</div>${filtered.length?'':'<div class="empty-state">没有找到匹配的番剧</div>'}`}</div>`,'',true);
    }
    function animeDetail() {
        const item=film(route.params.film||'nia');
        let body='';
        if(ui.tab==='简介')body=`<div class="body-copy readable" tabindex="0" data-key="anime-intro">${esc(item.overview)}\n\n共 ${item.count} 集 · 原作改编\n\n在这里查看作品信息、角色与相关标签。</div><p class="pref-heading">标签</p><div class="inline">${['动画','奇幻','冒险'].map((tag,i)=>b('tag-'+i,tag,'navigate',`data-page="tags" data-label="${tag}"`,'text-btn')).join('')}</div>`;
        else body=`<div class="anime-episode-grid">${Array.from({length:item.count},(_,i)=>b('anime-episode-'+i,`第 ${i+1} 集`,'anime-episode',`data-episode="${i+1}"`,'')).join('')}</div>`;
        return page('番剧详情',`<div class="anime-layout"><aside><img class="anime-poster" src="${oldArt}poster.png" alt="作品封面">${b('anime-follow',store.follows.includes(item.id)?'已追番':'追番','toggle-follow','','btn')}<p class="caption">${item.year} · TV · 连载中</p></aside><section class="anime-content"><h1>${esc(item.title)}</h1><nav class="tabs">${['简介','剧集'].map(tab=>b('anime-tab-'+tab,tab,'anime-tab',`data-tab="${tab}"`,ui.tab===tab?'selected':'')).join('')}</nav><div class="scroll grow" data-scroll="anime-detail">${stateBody('暂无剧集信息')||body}</div></section></div>`,'',true);
    }
    function tags() { return page(route.params.label||'番剧标签',`<div class="scroll grow"><div class="anime-list-grid">${films.filter(item=>item.kind==='tv').map(item=>card(item,0,'open-anime',true)).join('')}</div></div>`,'',true); }
    function tasks() {
        const list=store.tasks.length?store.tasks:[{title:'家庭媒体库 · 播放触发 · 当前文件及同目录同剧',status:'已完成 · 已入库 12 · 未识别 1 · 失败 0'},{title:'本地媒体 · 主动扫描（含子目录）',status:'已完成 · 已入库 24 · 未识别 0 · 失败 0'}];
        return page('作品资料与扫描任务',`<p class="body-copy">${scene==='error'?'TMDB 配置不可用，请检查网络或密钥配置。':'TMDB 配置可用'}</p><div class="surface scroll grow" data-scroll="tasks">${stateBody('暂无扫描任务')||list.map((task,i)=>row('task-'+i,task.title,task.status,'task-detail',`data-index="${i}"`)).join('')}</div>`,b('clear-tmdb','清理 TMDB 请求缓存','clear-cache','data-cache="tmdb"')+b('clear-images','清理图片缓存','clear-cache','data-cache="system"'));
    }
    function match() {
        return page('资料与识别问题',`<p class="caption">${esc(fileName())}</p><section class="surface scroll grow readable" tabindex="0" data-key="match-status"><h2 style="font-size:27px">${scene==='loading'?'正在重新识别…':scene==='error'?'识别失败':scene==='empty'?'尚未识别':'已识别作品资料'}</h2><p class="body-copy" style="margin-top:24px">${scene==='error'?'暂时无法取得作品资料，可稍后重试。':'播放视频时会自动核对文件并识别作品；原有手动绑定与播放进度会保留。'}\n\n电影：片名 (2024).mkv\n剧集：剧名 S01E03.mkv\n\n重新识别会重新核对文件；刷新资料只更新已关联作品的简介与图片。</p></section>`,b('match-retry','重新识别','match-retry')+b('metadata-refresh','刷新资料','metadata-refresh'));
    }
    function historyPage() {
        const entries=Object.entries(store.history).filter(([,position])=>position>0);
        return page('播放历史',`<p class="caption">观看记录 · 保留原来源与播放进度</p><div class="scroll grow" data-scroll="history">${stateBody('暂无播放历史')||entries.map(([key,position],i)=>{const {id,episode,season,src}=historyParts(key);return row('history-'+i,`${film(id).title}${film(id).kind==='tv'?` · 第 ${season} 季 · 第 ${episode} 集`:''}`,`${source(src).name} · 已观看 ${time(position)} / ${time(film(id).duration)}`,'history-play',`data-history="${key}"`);}).join('')}</div>`,'',true);
    }
    function scan() {
        const list=ui.scanTab==='scan'?store.scan:store.filter;
        return page('扫描目录管理',`<div class="advanced-settings"><nav class="category-list">${[['scan','扫描'],['filter','屏蔽']].map(([id,label])=>b('scan-'+id,label,'scan-tab',`data-tab="${id}"`,ui.scanTab===id?'selected':'')).join('')}</nav><section class="surface scroll"><p class="body-copy">${str(ui.scanTab==='scan'?'tips_extend_folder':'tips_filter_folder',ui.scanTab==='scan'?'扫描下列目录内的视频文件。':'扫描时跳过下列目录。')}</p><div class="row-list">${list.map((folder,i)=>row('scan-folder-'+i,folder,'选择可移除此目录','remove-folder',`data-index="${i}"`)).join('')}</div>${b('add-folder','＋ 添加目录','add-scan-folder','','btn')}</section></div>`,ui.scanTab==='scan'?b('extensions','支持的视频格式','extensions'):'' ,true);
    }
    function folders() {
        return page('常用文件夹',`<p class="body-copy">配置快捷目录与默认打开位置。</p><div class="scroll grow"><div class="row-list">${store.common.map((folder,i)=>row('common-'+i,folder,'点击选择 / 长按移除','common-folder',`data-index="${i}"`)).join('')}</div>${b('common-add','添加常用文件夹','add-common-folder')}${toggle('lastFolder',str('tips_last_choose_folder','记住上次选择的文件夹'),'',store.lastFolder,'toggle-folder-option')}${toggle('currentFolder',str('tips_current_open_folder','优先打开当前文件夹'),'',store.currentFolder,'toggle-folder-option')}</div>`,'',true);
    }
    function cache() {
        return page('缓存目录管理',`<p class="pref-heading">系统缓存</p>${row('cache-system','系统缓存','图片缓存、日志缓存','clear-cache','data-cache="system"',store.caches.system+' MB')}<p class="pref-heading">文件缓存</p><div class="row-list scroll grow">${[['danmaku','弹幕缓存','danmu'],['subtitle','字幕缓存','subtitle'],['play','播放缓存','play_cache'],['font','字体缓存','fonts'],['other','其它文件','other']].map(([key,label,dir])=>row('cache-'+key,label,`文件夹名称：${dir}`,'clear-cache',`data-cache="${key}"`,store.caches[key]+' MB')).join('')}</div>`,'',true);
    }
    function theme() {
        return page('深色模式',`<div class="profile-grid native-split"><aside><h1>外观</h1></aside><div class="scroll theme-fields">${toggle('theme_system',str('text_theme_follow_system','跟随系统'),str('tips_theme_follow_system','根据系统设置切换深色模式'))}${store.settings.theme_system?'':`<p class="pref-heading">${str('tips_theme_manual_switch','手动切换')}</p>${[['浅色',str('text_theme_normal_mode','普通模式')],['深色',str('text_theme_dark_mode','深色模式')]].map(([value,label])=>b('theme-'+value,`<span class="grow">${label}</span>${store.settings.dark_mode===value?icon('check'):''}`,'theme-select',`data-value="${value}" aria-pressed="${store.settings.dark_mode===value}"`,'list-row')).join('')}`}</div></div>`,'',true);
    }
    function qrCode() {
        return `<div class="qr-code" role="img" aria-label="授权二维码外观示例，不包含真实授权链接">${Array.from({length:441},(_,i)=>{const x=i%21,y=Math.floor(i/21);const finder=(x<7&&y<7)||(x>13&&y<7)||(x<7&&y>13);const xx=x>13?x-14:x,yy=y>13?y-14:y;const dark=finder?(xx===0||xx===6||yy===0||yy===6||(xx>=2&&xx<=4&&yy>=2&&yy<=4)):((x*7+y*13+x*y)%11<5);return `<i class="${dark?'dark':''}"></i>`;}).join('')}</div>`;
    }
    function cast() {
        return page('投屏接收',`<div class="profile-grid"><aside>${qrCode()}<p class="qr-note">${str('tips_connect_qe_code','扫码连接设备')}</p></aside><section class="scroll grow"><p class="body-copy">连接信息</p>${row('cast-ip','IP地址','192.168.1.88','cast-info')}${row('cast-port','端口','23333','cast-info')}${toggle('cast_enabled','投屏接收服务','',store.settings.cast_enabled)}${row('cast-password','连接密码',store.settings.cast_password?'已设置':'未设置','cast-password')}${toggle('cast_confirm','接收投屏时需要确认')}${toggle('cast_start','启动应用时开启接收')}${store.settings.cast_enabled?'<p class="caption status-success">接收中 · 等待连接</p>':''}</section></div>`,'',true);
    }
    function about() {
        const describe='《弹弹play 概念版》是一个本地视频播放器，是弹弹play系列应用安卓平台的实现，致力于视频+弹幕的播放，为您带来愉悦的观影体验。\n\n《弹弹play 概念版》亦是一个免费、开源Android项目，遵循Apache 2.0协议。项目仅用于个人学习、研究，不参与任何商业行为。';
        return page('',`<div class="about-layout"><aside><div class="about-logo">${icon('play')}</div><h1>DDPlayTV</h1><p class="body-copy">v4.2.8</p></aside><section class="scroll readable" tabindex="0" data-key="about-text"><p class="body-copy">${describe}</p><p class="body-copy" style="margin-top:25px">This product uses the TMDB API but is not endorsed or certified by TMDB.</p>${row('official','官方网站','https://dandanplay.com','web-open','data-url="https://dandanplay.com"')}${row('github','GitHub 开源项目','okami-horo/DDPlayTV','web-open','data-url="https://github.com/okami-horo/DDPlayTV"')}${row('licenses','开源许可协议','','navigate','data-page="license"')}</section></div>`);
    }
    function license() {
        return page('开源许可协议',`<div class="scroll grow" data-scroll="license" style="padding:18px">${native.licenses.map((item,i)=>`<article class="license-article readable" tabindex="0" data-key="license-${i}"><p class="license-project">${esc(item.name)}${item.url?' ( '+esc(item.url)+' )':''}</p><p class="license-body">${esc(item.text)}</p></article>`).join('')}</div>`,'',true);
    }
    function web() { return page('网页',`<p class="caption">${esc(route.params.url||'https://github.com/okami-horo/DDPlayTV')}</p><div class="surface scroll readable grow" tabindex="0" data-key="web-content"><h2>DDPlayTV</h2><p class="body-copy" style="margin-top:24px">${scene==='error'?'页面加载失败，可稍后重试。':'网页阅读区域\n\n此处使用本地文档内容检查滚动、焦点与返回交互。'}\n\n${Array.from({length:12},(_,i)=>`第 ${i+1} 节\n${film('nia').overview}\n\n`).join('')}</p>${b('web-retry','刷新','retry')}</div>`,'',true); }
    function binding() {
        const subtitles=ui.bindTab==='subtitle', current=store.bindings[bindingId()+':'+ui.bindTab];
        return page('弹幕 / 字幕绑定',`<div class="inline"><input data-key="binding-search" id="binding-search" placeholder="${str('tips_search_danmu','搜索弹幕 / 字幕')}" aria-label="搜索关键词">${b('binding-search-button','搜索',subtitles?'subtitle-search-action':'danmaku-search-action')}</div><nav class="tabs">${[['danmaku','弹幕'],['subtitle','字幕']].map(([id,label])=>b('bind-tab-'+id,label,'bind-tab',`data-tab="${id}"`,ui.bindTab===id?'selected':'')).join('')}</nav><div class="inline">${b('unbind','解除'+(subtitles?'字幕':'弹幕')+'绑定','unbind')}${b('bind-file','选择'+(subtitles?'字幕':'弹幕')+'文件','bind-file')}${subtitles?b('subtitle-secret','字幕搜索密钥','subtitle-secret'):''}</div><div class="scroll grow">${current?row('bound-file',current,'已绑定 · 播放时使用此文件','bound-file'):stateBody('暂无数据')||'<div class="empty-state">暂无数据</div>'}</div>`,'',true);
    }
    function subtitleSearch() {
        return page('字幕下载',`<div class="inline"><input data-key="subtitle-search" id="subtitle-search" value="${esc(ui.subtitleQuery)}" placeholder="输入影片名称" aria-label="字幕搜索关键词">${b('subtitle-search-go',icon('search')+'搜索','subtitle-search-action')}${b('secret','密钥设置','subtitle-secret')}</div><p class="caption">${str('tips_api_limit','网络字幕搜索受 API 配额限制')}</p><div class="scroll grow" id="subtitle-results">${stateBody('没有找到字幕')||['简体中文 · ASS','English · SRT','简繁双语 · ASS'].map((language,i)=>row('subtitle-result-'+i,`${ui.subtitleQuery||film().title} · ${language}`,'1080p · 128 KB · 2 个文件','subtitle-detail',`data-index="${i}"`)).join('')}</div>`,'',true);
    }

    function sourceForm() {
        const data=sourceDraft, type=data.type, definition=schema[type], cloud=['cloud115','baidu'].includes(type);
        const fields=definition.fields.filter(([key])=>!(['account','password'].includes(key)&&data.anonymous));
        const paired=['ftp','smb'].includes(type);
        let body=`<div class="source-fields ${paired?'paired-'+type:''}">${fields.map(([key,label,initial])=>`<div class="source-field ${['url','port','name','encoding','path'].includes(key)&&paired?'':'full'}">${key==='root'?`<p class="body-copy small">${esc(data.root||'根目录')}</p>${b('choose-root','选择根目录','choose-root','','btn primary')}`:field(key,label,data[key]??initial??'',key==='password'||['access','refresh'].includes(key)?'password':key==='port'?'number':'text',`data-source-field="${key}" ${key==='port'?'min="1" max="65535"':''}`)}</div>`).join('')}</div>`;
        if(['ftp','smb','webdav'].includes(type))body+=`<div class="source-option-row"><span>登录模式</span><div class="source-options-inline">${[['account','账号登录'],['anonymous','匿名登录']].map(([value,label])=>b('login-mode-'+value,label,'source-option',`data-option="anonymous" data-value="${value==='anonymous'}"`,data.anonymous===(value==='anonymous')?'selected':'')).join('')}</div></div>`;
        const groups=type==='ftp'?[['ftpMode','连接模式',['被动模式','主动模式']]]:type==='smb'?[['smbVersion','SMB版本',['SMB v2 / v3','SMB v1']]]:type==='webdav'?[['parseMode','解析模式',['严格解析','普通解析']],['tlsMode','TLS 模式',['严格 TLS','不安全 TLS']]]:[];
        for(const [key,label,options] of groups)body+=`<div class="source-option-row"><span>${label}</span><div class="source-options-inline">${options.map((value,i)=>b(key+'-'+i,value,'source-option',`data-option="${key}" data-value="${value}"`,(data[key]||options[0])===value?'selected':'')).join('')}</div></div>`;
        if(cloud)body+=`<div class="source-option-row"><span>授权状态</span><span class="source-option-value">${data.authorized?'已授权':'未授权'}</span>${b('authorize',data.authorized?'重新授权':'授权','source-authorize','','')}</div><div class="source-option-row"><span>账号标识</span><span class="source-option-value">${data.authorized?(type==='cloud115'?'115cloud':'baidupan')+'://uid/100001':'—'}</span></div><p class="body-copy small" style="margin-top:15px">授权完成后自动保存。连接失效时，可重新授权。</p>`;
        if(type==='open115')body+='<p class="body-copy small">不需要填写 115 密码，使用 Access Token 与 Refresh Token。</p>';
        if((cloud&&data.authorized)||type==='open115')body+=b('disconnect','断开连接/清除授权','source-disconnect','','source-disconnect');
        if(!cloud&&type!=='external')body+=`<div class="source-option-row"><span>测试连接</span><span class="source-option-value" id="source-status">${esc(data.status||'')}</span>${b('source-test',str('action_test_server','测试连接'),'source-test','','')}</div>`;
        return {title:data.id?'编辑'+definition.name:definition.title,body:body+`<p id="source-error" class="field-error" role="status">${esc(data.error||'')}</p>`,classes:'source-dialog'};
    }
    function modalContent(record) {
        const {kind,data}=record;
        if(kind==='source-picker')return {title:'新增网络媒体库',body:`<div class="source-options">${Object.entries(schema).map(([type,item])=>row('type-'+type,item.name,'','choose-source',`data-type="${type}"`)).join('')}</div>`,buttons:b('source-picker-cancel','取消','close-dialog'),classes:'action-dialog'};
        if(kind==='source')return sourceForm();
        if(kind==='qr')return {title:data.type==='baidu'?'百度网盘扫码授权':'115 扫码授权',body:`${data.type==='cloud115'?`<div class="inline"><span class="caption">设备来源</span>${b('qr-device',esc(data.device||'Android'),'qr-device')}</div>`:''}<div class="qr-layout"><aside>${qrCode()}<p class="qr-note">二维码为交互示例</p></aside><div><p class="body-copy" id="qr-status">${scene==='expired'?'二维码已失效':scene==='loading'?'正在获取二维码…':esc(data.status||'请使用手机端扫描二维码并确认授权')}</p>${b('qr-refresh','刷新二维码','qr-refresh')}${b('qr-confirm','模拟扫码确认','qr-confirm','','btn primary')}</div></div><p class="caption">提示：授权信息仅保存在本机，可在媒体库管理中移除存储源以清除</p>`,classes:'wide'};
        if(kind==='search')return {title:'搜索你的媒体',body:`<input data-key="media-search" id="media-search" value="${esc(ui.search)}" placeholder="输入片名" aria-label="搜索片名"><div class="row-list scroll" id="search-results" style="max-height:370px;margin-top:16px">${searchResults()}</div>`,classes:'wide'};
        if(kind==='confirm')return {title:data.title||'确认操作',body:`<p class="body-copy">${esc(data.message||'确认执行此操作？')}</p>`,buttons:b('cancel','取消','close-dialog')+b('confirm',esc(data.confirm||'确认'),'confirm-action','','btn primary')};
        if(kind==='edit')return {title:data.title||'修改内容',body:`${data.message?`<p class="body-copy small">${esc(data.message)}</p>`:''}${field('edit-value',data.label||data.title||'内容',data.value||'',data.password?'password':'text')}<p class="field-error" id="edit-error"></p>`,buttons:b('cancel','取消','close-dialog')+b('save','保存','save-edit','','btn primary')};
        if(kind==='choice')return {title:data.title,body:data.options.map((value,i)=>panelChoice('choice-'+i,value,value,value===data.value,'choice-select')).join('')};
        if(kind==='synopsis')return {title:film().title,body:`<div class="body-copy readable" tabindex="0" data-key="synopsis-text">${esc(film().overview)}\n\n${esc(film().overview)}</div>`};
        if(kind==='versions'){
            const item=film(), ep=data.episode, src=item.source;
            return {title:data.manage?'选择要管理的文件':'选择实际文件版本',body:`<p class="caption">${item.kind==='tv'?`第 ${ui.season} 季 · 第 ${ep} 集`:'影片文件'}</p>${[src,...store.sources.filter(s=>s.id!==src).map(s=>s.id)].slice(0,2).map((id,i)=>row('version-'+i,source(id).name,fileName(item,ep,ui.season,i?'mkv':'mp4')+` · ${store.history[historyKey(item.id,ep,id,ui.season)]?`本文件 ${progress(item,ep,id)}%`:'尚未观看'}`,'choose-version',`data-source="${id}" data-episode="${ep}" ${scene==='missing'&&i===0&&!data.manage?'disabled':''}`)).join('')}`,buttons:b('version-cancel','取消','close-dialog'),classes:'action-dialog'};
        }
        if(kind==='actions')return {title:data.title||'请选择操作',body:data.items.map(([label,action,value],i)=>row('action-'+i,label,'',action,`data-value="${esc(value??'')}"`)).join(''),buttons:b('actions-cancel','取消','close-dialog'),classes:'action-dialog'};
        if(kind==='file-picker')return {title:data.directory?'选择目录':'选择文件',body:`<p class="caption">${esc(data.path||'/storage/emulated/0')}</p><div class="row-list" style="margin-top:16px">${row('picker-parent','上一级','返回父目录','picker-parent')}${['Movies','Download','Subtitles','Fonts'].map(name=>row('pick-folder-'+name,name,'文件夹','picker-folder',`data-name="${name}"`)).join('')}${!data.directory?[['ass','简体中文.ass'],['srt','English.srt'],['xml','S01E03.xml']].filter(([ext])=>data.extension?data.extension==='xml'?ext==='xml':ext!=='xml':true).map(([,name])=>row('pick-file-'+name,name,'本地文件','picker-select-file',`data-name="${name}"`)).join(''):''}</div>`,buttons:b('picker-cancel','取消','close-dialog')+(data.directory?b('picker-select-directory','选择当前目录','picker-select-directory','','btn primary'):''),classes:'wide'};
        if(kind==='danmaku-search')return {title:'搜索弹幕',body:`<div class="inline"><input data-key="danmaku-keyword" id="danmaku-keyword" value="${esc(data.query||film().title)}" placeholder="输入番剧名称" aria-label="弹幕搜索关键词">${b('danmaku-go','搜索','search-danmaku')}${b('segment','候选词','segment')}</div><p class="caption" style="margin:16px 0">全部结果 · 支持集数、OVA 与历史关键词</p><div class="row-list" id="danmaku-results">${stateBody('没有找到弹幕')||Array.from({length:6},(_,i)=>row('danmaku-result-'+i,`${film().title} · 第 ${i+1} 集`,'弹弹play · 24 分钟','download-danmaku',`data-episode="${i+1}"`)).join('')}</div>`,classes:'wide'};
        if(kind==='danmaku-download')return {title:'下载弹幕',body:`<p class="caption">下载位置</p><p class="body-copy small">应用弹幕目录 / ${esc(fileName().replace('.mkv','.xml'))}</p><p class="option-label">弹幕来源</p><div class="option-group">${['全部来源','仅弹弹play官方'].map(value=>b('download-source-'+value,value,'download-source',`data-value="${value}"`,(data.from||'全部来源')===value?'selected':'')).join('')}</div>${data.status?`<p class="body-copy">${esc(data.status)}</p>`:''}`,buttons:b('download-cancel','取消','close-dialog')+b('download-confirm','下载','perform-danmaku-download','','btn primary')};
        if(kind==='subtitle-detail')return {title:'字幕详情',body:`${field('zip-name',str('tips_subtitle_zip_name','压缩包文件名'),film().title+' S01E03')}<p class="body-copy">文件大小：128 KB\n文件数量：2\n字幕语种：简体中文\n上传时间：2026-11-11</p>${data.status?`<p class="field-error">${esc(data.status)}</p>`:''}`,buttons:b('subtitle-cancel','取消','close-dialog')+b('subtitle-download','下载','perform-subtitle-download','','btn primary')};
        if(kind==='subtitle-files')return {title:'字幕文件',body:['简体中文.ass','English.srt'].map(name=>row('subtitle-file-'+name,name,'选择后使用此字幕','select-downloaded-subtitle',`data-name="${name}"`)).join('')};
        if(kind==='subtitle-secret')return {title:'字幕搜索密钥',body:`<div class="body-copy small">${esc(str('question_why_need_secret','为什么需要密钥？'))}\n${esc(str('answer_why_need_secret','搜索服务需要 API 密钥。'))}\n\n${esc(str('question_where_get_secret','在哪里获取密钥？'))}\n${esc(str('answer_where_get_secret','可前往字幕服务网站申请。'))}</div>${field('secret',str('hint_shooter_secret','API 密钥'),'','password')}`,buttons:b('secret-website','获取密钥','secret-website')+b('secret-save','保存','save-secret','','btn primary')};
        if(kind==='segment')return {title:'搜索内容',body:`${field('segment-query','搜索内容',data.query||fileName())}<div class="inline">${b('segment-clear','清空','segment-clear')}</div><p class="pref-heading">候选词</p><div class="option-group">${['乱世千金','倪亚 利斯顿','S01E03','第 3 集'].map(value=>b('segment-'+value,value,'segment-select',`data-value="${value}"`,'')).join('')}</div>`,buttons:b('segment-search','搜索','segment-search','','btn primary')};
        if(kind==='extensions')return {title:'支持的视频格式',body:`<p class="body-copy">扫描时只识别下列格式的文件。</p>${field('extensions','扩展名 · 用英文逗号分隔',store.extensions)}<p class="caption">不需要输入点号。例如：mkv,mp4,avi</p><p class="field-error" id="extensions-error"></p>`,buttons:b('extensions-reset','恢复默认并保存','reset-extensions')+b('extensions-save','保存','save-extensions','','btn primary')};
        if(kind==='password')return {title:'修改密码',body:field('old-password',str('test_old_password','旧密码'))+field('new-password',str('test_new_password','新密码'),'','password','maxlength="20"')+'<p class="field-error" id="password-error"></p>',buttons:b('password-cancel','取消','close-dialog')+b('password-save','确认','save-password','','btn primary')};
        if(kind==='cover')return {title:'选择头像',body:`<div class="cover-grid scroll" data-scroll="covers">${native.covers.map((svg,i)=>b('cover-'+i,`<span class="avatar">${svg}</span><span class="caption">${esc(native.arrays.cover_name[i])}</span>`,'select-cover',`data-index="${i}" aria-label="${esc(native.arrays.cover_name[i])}"`,'')).join('')}</div><p class="caption" style="text-align:center;margin-top:12px">${esc(str('text_copyright_cover','封面版权归原作者所有'))}</p>`,buttons:b('cover-cancel','取消','close-dialog'),classes:'cover-dialog'};
        if(kind==='developer-auth')return {title:'开发者鉴权',body:`<p class="body-copy small">${esc(str('dandanplay_local_tips','配置弹弹play服务的应用身份。'))}</p>${field('app-id','App ID')}${field('app-secret','App Secret','','password')}`,buttons:b('developer-document','阅读开发文档','developer-document')+b('developer-save','保存','save-developer-auth','','btn primary')};
        if(kind==='loading'||kind==='font-cache')return {title:kind==='font-cache'?'缓存目录字体':'正在加载',body:`<div class="empty-state"><i class="spinner"></i><p>${data.status||'正在准备…'}</p></div>${kind==='font-cache'?'<p class="body-copy small">将目录中的字体缓存到本机，用于字幕显示。</p><div class="progress-line"><i style="width:65%"></i></div>':''}`,buttons:b('loading-cancel','取消','close-dialog')};
        if(kind==='block-words')return {title:'关键词屏蔽',body:`${field('blocked-word','屏蔽关键词')}<div class="inline">${b('block-add','添加','add-blocked-word')}</div><div style="margin-top:16px">${store.blockedWords.map((word,i)=>b('blocked-'+i,esc(word)+' ×','remove-blocked-word',`data-index="${i}"`,'keyword-chip')).join('')||'<p class="caption">尚未添加屏蔽词</p>'}</div>`};
        return {title:data.title||'提示',body:`<p class="body-copy">${esc(data.message||'')}</p>`,buttons:b('info-ok','确定','close-dialog','','btn primary')};
    }
    function overlayMarkup(record,index) {
        const content=modalContent(record);
        return `<div class="dialog-shade" style="z-index:${12+index}" ${index<overlays.length-1?'inert':''}><section class="dialog-box ${content.classes||''}" role="dialog" aria-modal="true" aria-label="${esc(content.title)}" data-dialog="${record.kind}">${content.title?`<h2>${esc(content.title)}</h2>`:''}<div class="dialog-body" data-scroll="dialog-${index}">${content.body||''}</div>${content.buttons?`<div class="dialog-buttons">${content.buttons}</div>`:''}</section></div>`;
    }
    function searchResults() {
        const matching=films.filter(item=>item.title.toLowerCase().includes(ui.search.toLowerCase()));
        return matching.length?matching.map(item=>row('search-'+item.id,item.title,item.year+' · '+(item.kind==='tv'?'剧集 / 番剧':'电影'),'search-detail',`data-film="${item.id}"`)).join(''):'<div class="empty-state">没有找到匹配的视频</div>';
    }

    function routeMarkup() {
        const id=route.page;
        if(id==='home'||id==='search')return home();
        if(id==='library'||id==='add-source'||id.startsWith('source-')||id.startsWith('qr-'))return library();
        if(id==='works')return works();
        if(id==='detail'||id==='movie')return detail();
        if(id==='files'||id==='font-cache')return filesPage();
        if(id==='player'||id.startsWith('panel-'))return playerPage();
        if(id==='settings')return settings();
        if(['player-settings','danmaku-settings','subtitle-settings'].includes(id))return advancedSettings();
        if(id==='app-settings')return page('应用设置',`<section class="preference-group scroll grow" data-scroll="app-preferences" style="max-height:none">${prefList('app')}</section>`,'',true);
        if(id==='developer'||id==='developer-auth')return page('开发者选项',`<section class="preference-group scroll grow" data-scroll="developer-preferences" style="max-height:none">${prefList('developer')}${prefLink('developer-auth','开发者鉴权','App ID 与 App Secret','developer-auth')}</section>`,'',true);
        if(['account','cover'].includes(id))return account();
        if(id==='login')return login();
        if(['profile','password'].includes(id))return profile();
        if(['follow','cloud-history'].includes(id))return animeList();
        if(id==='anime')return animeDetail();
        if(id==='tags')return tags();
        if(id==='tasks')return tasks();
        if(id==='match')return match();
        if(id==='history')return historyPage();
        if(['scan','extensions'].includes(id))return scan();
        if(id==='folders')return folders();
        if(id==='cache')return cache();
        if(id==='theme')return theme();
        if(id==='cast')return cast();
        if(id==='about')return about();
        if(id==='license')return license();
        if(id==='web')return web();
        if(['bind','danmaku-search','danmaku-download','segment'].includes(id))return binding();
        if(['subtitle-search','subtitle-secret','subtitle-detail','subtitle-files'].includes(id))return subtitleSearch();
        if(id==='splash')return `<section class="splash"><div class="about-logo">${icon('play')}</div><h1>DDPlayTV</h1><p>让故事继续</p>${b('splash-continue','进入应用','navigate','data-page="home"','text-btn')}<span class="splash-footer">DDPlayTV · v4.2.8</span></section>`;
        return home();
    }
    function captureScroll() { return Object.fromEntries($$('[data-scroll]',stage).map(node=>[node.dataset.scroll,{top:node.scrollTop,left:node.scrollLeft}])); }
    function restoreScroll(positions) { $$('[data-scroll]',stage).forEach(node=>{const p=positions[node.dataset.scroll];if(p){node.scrollTop=p.top;node.scrollLeft=p.left;}}); }
    function inputKey(node) { return (node.closest('[data-dialog]')?.dataset.dialog||'page')+':'+node.dataset.key; }
    function textInputs() { return $$('input[data-key]:not([data-source-field]):not([type=range]):not([type=color]),textarea[data-key]',stage); }
    function captureInputs() { return Object.fromEntries(textInputs().map(node=>[inputKey(node),node.value])); }
    function restoreInputs(values) { textInputs().forEach(node=>{const key=inputKey(node);if(Object.hasOwn(values,key))node.value=values[key];}); }
    function captureFrame() { return {route:structuredClone(route),key:currentKey(),ui:structuredClone(ui),overlays:structuredClone(overlays),panels:structuredClone(panels),playback:{...playback},sourceDraft:sourceDraft?{...sourceDraft}:null,scroll:captureScroll(),inputs:captureInputs()}; }
    function currentKey() { return document.activeElement?.dataset.key; }
    function resolveAssets(markup) {
        for(const [file,url] of Object.entries(window.ReviewAssets||{}))markup=markup.replaceAll(file,url);
        return markup;
    }
    function scope() { return $$('.dialog-box',stage).at(-1) || $('.quick-menu,.player-panel',stage) || stage; }
    function focusables(parent = scope()) { return $$('button:not(:disabled),input:not(:disabled):not([tabindex="-1"]),textarea,[tabindex="0"]',parent).filter(node=>node.getClientRects().length&&getComputedStyle(node).visibility!=='hidden'&&!node.closest('[inert]')); }
    function focusKey(key,scroll = true) {
        const parent=scope();
        let node=focusables(parent).find(item=>item.dataset.key===key);
        if(!node)node=focusables(parent)[0];
        if(!node){stage.tabIndex=0;stage.focus({preventScroll:true});return;}
        node.focus({preventScroll:true});
        if(scroll)node.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'});
    }
    function defaultKey() {
        if(overlays.length){const modal=overlays.at(-1);return {search:'media-search',source:'field-url','danmaku-search':'danmaku-keyword',edit:'field-edit-value','file-picker':'picker-parent',confirm:'cancel'}[modal.kind];}
        if(panels.length){const kind=panels.at(-1).kind;if(kind==='subtitle')return 'track-'+['关','简体中文','English','简体中文 / English · 内嵌 ASS · 经过本地缓存的超长字幕轨道名称'].indexOf(store.subtitle);if(kind==='picker')return playback.season===1?'pick-'+playback.episode:`pick-s${playback.season}-${playback.episode}`;return undefined;}
        if(route.page==='settings')return 'category-'+ui.category;
        if(['player-settings','danmaku-settings','subtitle-settings'].includes(route.page))return 'advanced-'+ui.advanced;
        if(route.page==='scan')return 'scan-'+ui.scanTab;
        if(route.page==='follow'||route.page==='cloud-history')return 'anime-refresh';
        if(route.page==='files')return 'file-0';
        if(route.page==='player'||route.page.startsWith('panel-'))return 'control-play';
        if(['detail','movie'].includes(route.page))return scene==='missing'?'episode-1':scene==='empty'?'browse':'resume';
        if(['home','library','search'].includes(route.page))return 'nav-'+(route.page==='search'?'home':route.page);
        return undefined;
    }
    function render(key,options = {}) {
        const positions=options.fresh?{}:captureScroll();
        const inputs=options.fresh?{}:captureInputs();
        stage.classList.toggle('light',store.settings.dark_mode==='浅色'&&!['player','detail','movie'].includes(route.page)&&!route.page.startsWith('panel-'));
        stage.style.setProperty('--fs',font);
        stage.innerHTML=resolveAssets(routeMarkup()+overlays.map(overlayMarkup).join(''));
        restoreScroll(positions);
        restoreInputs(inputs);
        document.title=`DDPlayTV · ${byPage[route.page]?.title||'界面检查'}`;
        $('#route-status').textContent=`${byPage[route.page]?.title||route.page}${overlays.length?' / '+$('.dialog-box:last-child h2',stage)?.textContent:''}`;
        if(!$('#catalog').open)focusKey(key||defaultKey(),options.scroll!==false);
        if(isPlayer()){
            updatePlayerAppearance();
            const previous=$('[data-key="control-previous"]',stage), next=$('[data-key="control-next"]',stage);
            if(previous)previous.disabled=playback.episode<=1&&!(playback.multiSeason&&playback.season===2);
            if(next)next.disabled=playback.episode>=seasonCount(film(playback.film))&&!(playback.multiSeason&&playback.season===1);
        }
    }
    function toast(message) {
        clearTimeout(toastTimer);$('#toast').textContent=message;$('#toast').style.display='block';toastTimer=setTimeout(()=>$('#toast').style.display='none',2400);
    }
    function pushOverlay(kind,data = {},key) { overlays.push({kind,data,opener:currentKey()});asyncVersion++;render(key); }
    function openSource(type,original) {
        sourceDraft={type,anonymous:false,...Object.fromEntries(schema[type].fields.map(([key,,value])=>[key,value||''])),...original};
        pushOverlay('source');
    }
    function sourceValid(show = false) {
        if(!sourceDraft)return false;
        const data=sourceDraft;
        let error='';
        if(data.type==='external'&&!data.root)error='请选择根目录';
        if(['cloud115','baidu'].includes(data.type)&&!data.authorized)error='请先完成扫码授权';
        if(data.type==='open115'&&(!data.access||!data.refresh))error='请填写 Access Token 与 Refresh Token';
        if(['ftp','smb','webdav','alist'].includes(data.type)){
            if(!data.url.trim())error='请填写服务器地址';
            else if(['webdav','alist'].includes(data.type)&&!/^https?:\/\//i.test(data.url))error='请填写服务器协议：http或https';
            else if(['ftp','smb'].includes(data.type)&&(!Number(data.port)||Number(data.port)>65535||Number(data.port)<1))error='请填写正确端口';
            else if(!data.anonymous&&!data.account)error='请填写帐号';
            else if(!data.anonymous&&!data.password)error='请填写密码';
        }
        if(show){data.error=error;const message=$('#source-error');if(message)message.textContent=error;}
        return !error;
    }
    function saveSource() {
        clearTimeout(autoSaveTimer);
        if(!sourceValid())return;
        const data=sourceDraft;
        if(!data.id)data.id='source-'+Date.now().toString(36);
        // Only public review configuration is persisted. Passwords/tokens remain in this form.
        const safe={id:data.id,type:data.type,name:data.name.trim()||schema[data.type].name,url:data.url||data.root||'已授权',path:data.path||'',root:data.root||'',port:data.port,anonymous:data.anonymous,authorized:!!data.authorized,ftpMode:data.ftpMode,smbVersion:data.smbVersion,parseMode:data.parseMode,tlsMode:data.tlsMode};
        const index=store.sources.findIndex(item=>item.id===data.id);
        if(index<0)store.sources.push(safe);else store.sources[index]=safe;
        persist();
    }
    function closeOverlay() {
        const previous=overlays.pop();
        if(previous?.kind==='source'){saveSource();sourceDraft=null;}
        asyncVersion++;
        if(!overlays.length&&isModalRoute(route.page)){navigate(baseFor(route.page),{},true);return;}
        render(previous?.opener);
    }
    function isPlayer() { return route.page==='player'||route.page.startsWith('panel-'); }
    function isModalRoute(id) { return id==='search'||id==='add-source'||id.startsWith('source-')||id.startsWith('qr-')||['extensions','password','cover','developer-auth','danmaku-search','danmaku-download','subtitle-detail','subtitle-files','subtitle-secret','segment','font-cache','file-picker','confirm','edit','loading'].includes(id); }
    function baseFor(id) { return id==='search'?'home':id.startsWith('source-')||id.startsWith('qr-')||id==='add-source'?'library':id==='extensions'?'scan':id==='password'?'profile':id==='cover'?'account':id==='developer-auth'?'developer':id.startsWith('subtitle-')?'subtitle-search':id==='font-cache'?'files':id.includes('danmaku')||id==='segment'?'bind':'home'; }
    function initRoute() {
        panels=[];overlays=[];ui.folder=route.params.folder?route.params.folder.split('/'):ui.folder;
        if(route.params.source)ui.source=route.params.source;
        if(isPlayer()){
            if(route.params.film)playback.film=route.params.film;
            else playback={film:'nia',episode:3,season:1,source:'cloud115',position:608,playing:false,controls:true,feedback:'',seeking:false};
        }
        if(route.page==='movie'&&!route.params.film)route.params.film='sea';
        if(route.page==='detail'&&!route.params.film)route.params.film='nia';
        if(route.page==='detail'||route.page==='movie')ui.season=latestHistory(film().id)?.season||1;
        if(['player-settings','danmaku-settings','subtitle-settings'].includes(route.page))ui.advanced={ 'player-settings':'video','danmaku-settings':'danmu','subtitle-settings':'subtitle'}[route.page];
        if(route.page==='source-open115')sourceDraft={type:'open115',name:'',access:'',refresh:''};
        else if(route.page.startsWith('source-')&&schema[route.page.slice(7)]){const type=route.page.slice(7);sourceDraft={type,anonymous:false,...Object.fromEntries(schema[type].fields.map(([key,,value])=>[key,value||'']))};}
        if(route.page.startsWith('source-'))overlays.push({kind:'source',data:{}});
        if(route.page.startsWith('qr-'))overlays.push({kind:'qr',data:{type:route.page.slice(3)}});
        const modal={search:'search','add-source':'source-picker',extensions:'extensions',password:'password',cover:'cover','developer-auth':'developer-auth','danmaku-search':'danmaku-search','danmaku-download':'danmaku-download','subtitle-detail':'subtitle-detail','subtitle-files':'subtitle-files','subtitle-secret':'subtitle-secret',segment:'segment','font-cache':'font-cache','file-picker':'file-picker',confirm:'confirm',edit:'edit',loading:'loading'}[route.page];
        if(modal)overlays.push({kind:modal,data:{}});
        if(route.page.startsWith('panel-')){playback.controls=true;panels.push({kind:route.page.slice(6),opener:'control-play'});}
        if(isPlayer())applyPlayerScene();
    }
    function serializeRoute() { const params=new URLSearchParams({...route.params,...(scene!=='normal'?{state:scene}:{}),...(font!==1?{font}: {})});return '#'+route.page+(params.size?'?'+params:''); }
    function readHash() {
        const [id,query]=location.hash.slice(1).split('?');
        const params=Object.fromEntries(new URLSearchParams(query||''));
        scene=Object.hasOwn(scenes,params.state)?params.state:'normal';font=params.font==='1.3'?1.3:1;delete params.state;delete params.font;
        route={page:byPage[id]?id:'home',params};
        $('#scene').value=scene;$('#font-size').value=font;
    }
    function navigate(id,params = {},replace = false) {
        if(!byPage[id]){toast('页面未收录：'+id);return;}
        savePlayback();if(sourceDraft)saveSource();
        if(!replace)routeFrames.set(currentEntry,captureFrame());
        route={page:id,params};scene='normal';$('#scene').value=scene;routeSerial++;asyncVersion++;
        if(!replace)currentEntry=routeSerial;
        const state={review:true,serial:currentEntry,depth:(history.state?.depth||0)+(replace?0:1)};
        if(replace)history.replaceState(state,'',serializeRoute());else history.pushState(state,'',serializeRoute());
        clearTimeout(controllerTimer);sourceDraft=null;initRoute();render(undefined,{fresh:true});
        if(isPlayer())scheduleHide();
    }
    function goBack() {
        if($('#catalog').open){$('#catalog').close();focusKey(defaultKey());return;}
        if(overlays.length){closeOverlay();return;}
        if(panels.length){const panel=panels.pop();render(panel.opener);if(!panels.length&&route.page.startsWith('panel-')){route.page='player';history.replaceState(history.state,'',serializeRoute());}return;}
        if(isPlayer()&&playback.controls){playback.controls=false;render();return;}
        if(route.page==='files'&&ui.folder.length){ui.folder.pop();ui.selectedFile=0;ui.fileSearch='';render('file-0',{fresh:true});return;}
        if(route.page==='settings'&&document.activeElement?.closest('.settings-right')){focusKey('category-'+ui.category);return;}
        if(['player-settings','danmaku-settings','subtitle-settings'].includes(route.page)&&document.activeElement?.closest('.preference-group')){focusKey('advanced-'+ui.advanced);return;}
        if(['home','library','settings'].includes(route.page)&&!document.activeElement?.closest('.nav-items')){focusKey('nav-'+route.page);return;}
        savePlayback();
        if(history.state?.depth>0){history.back();return;}
        if(route.page!=='home'){navigate('home',{},true);return;}
        if(Date.now()-lastExit<2000){pushOverlay('info',{title:'已退出',message:'应用退出路径已完成。按返回可继续检查。'});lastExit=0;}
        else{lastExit=Date.now();toast('再按一次返回键退出应用');}
    }
    addEventListener('popstate',event=>{
        savePlayback();if(sourceDraft)saveSource();routeFrames.set(currentEntry,captureFrame());
        currentEntry=event.state?.serial??++routeSerial;
        const previous=routeFrames.get(currentEntry);
        readHash();asyncVersion++;sourceDraft=null;clearTimeout(controllerTimer);
        if(!event.state?.review)history.replaceState({review:true,serial:currentEntry,depth:0},'',serializeRoute());
        if(previous)Object.assign(ui,previous.ui);
        initRoute();
        if(previous){Object.assign(ui,previous.ui);overlays=structuredClone(previous.overlays);panels=structuredClone(previous.panels);playback={...previous.playback};sourceDraft=previous.sourceDraft?{...previous.sourceDraft}:null;}
        render(previous?.key,{fresh:true,scroll:false});
        if(previous){restoreScroll(previous.scroll);restoreInputs(previous.inputs);}
        if(isPlayer())scheduleHide();
    });
    addEventListener('hashchange',()=>{if(location.hash!==serializeRoute()){readHash();initRoute();render(undefined,{fresh:true});}});

    function savePlayback() {
        if(!isPlayer())return;
        store.history[historyKey()]=Math.max(0,Math.min(playback.position,film(playback.film).duration));store.historyLatest[playback.film]=historyKey();persist();
    }
    function startPlayback(id,episode = 1,src,position,season = 1) {
        const item=film(id), selectedSource=src||item.source;
        playback={film:item.id,episode:Number(episode),season,source:selectedSource,position:position??store.history[historyKey(item.id,episode,selectedSource,season)]??0,playing:true,controls:true,feedback:'',seeking:false,multiSeason:season!==0&&(scene==='seasons'||!!route.params.seasons||season===2)};
        store.recent=[item.id,...store.recent.filter(value=>value!==item.id)].slice(0,4);persist();
        navigate('player',{film:item.id});
        playback.playing=true;scheduleHide();
    }
    function applyPlayerScene() {
        if(scene==='first')playback.episode=1;
        if(scene==='last')playback.episode=seasonCount(film(playback.film));
        if(scene==='single'){playback.film='sea';playback.episode=1;}
        if(scene==='seasons')playback.multiSeason=true;
    }
    function scheduleHide() {
        clearTimeout(controllerTimer);
        if(playback.playing&&!panels.length&&!overlays.length)controllerTimer=setTimeout(()=>{if(isPlayer()&&playback.playing&&!panels.length&&!overlays.length){playback.controls=false;render();}},6000);
    }
    function openPanel(kind) {
        const panel=kind==='danmaku'?'danmaku-tracks':kind;
        panels.push({kind:panel,opener:currentKey()});playback.controls=true;clearTimeout(controllerTimer);render();
    }
    function feedback(message) {
        clearTimeout(feedbackTimer);playback.feedback=message;render(currentKey());feedbackTimer=setTimeout(()=>{playback.feedback='';if(isPlayer())render(currentKey());},1200);
    }
    function seek(delta) {
        if(scene==='unseekable'){toast('当前视频不支持进度跳转');return;}
        playback.position=Math.max(0,Math.min(film(playback.film).duration,playback.position+delta));savePlayback();feedback(`${delta>0?'快进':'后退'} ${Math.abs(delta)} 秒 · ${time(playback.position)}`);
    }
    function changeEpisode(delta) {
        let next=playback.episode+delta,season=playback.season;
        const item=film(playback.film);
        if(playback.multiSeason&&season===1&&next>seasonCount(item,1)){season=2;next=1;}
        else if(playback.multiSeason&&season===2&&next<1){season=1;next=seasonCount(item,1);}
        if(next<1||next>seasonCount(item,season)){toast(delta>0?'已经是最后一集':'已经是第一集');return;}
        savePlayback();playback.episode=next;playback.season=season;playback.position=store.history[historyKey()]||0;panels=[];playback.controls=true;playback.playing=true;render('control-play');scheduleHide();
    }
    function simulation(callback,record = overlays.at(-1)) {
        const revision=++asyncVersion, serial=routeSerial;
        setTimeout(()=>{if(asyncVersion!==revision||routeSerial!==serial||(record&&!overlays.includes(record)))return;callback(!['error','expired'].includes(scene));},450);
    }
    function openConfirm(titleText,message,action,data = {}) { pushOverlay('confirm',{title:titleText,message,action,...data}); }
    function openEdit(titleText,value,action,data = {}) { pushOverlay('edit',{title:titleText,value,action,...data}); }
    function setScene(value) {
        scene=value;asyncVersion++;applyPlayerScene();history.replaceState(history.state,'',serializeRoute());render();
    }
    function retry() {scene='normal';$('#scene').value=scene;history.replaceState(history.state,'',serializeRoute());render(currentKey());}
    function chooseSetting(key,titleText,value,options) { pushOverlay('choice',{title:titleText,key,value,options,action:'setting'}); }

    function action(button) {
        const data=button.dataset, key=data.key, value=data.value, record=overlays.at(-1);
        switch(data.action){
            case 'navigate': if(data.page==='search'){pushOverlay('search');break;}navigate(data.page,data.url?{url:data.url}:data.film?{film:data.film}:{});break;
            case 'settings-category':ui.category=data.category;render(key);break;
            case 'advanced-category':ui.advanced=data.category;render(key);break;
            case 'works-filter':ui.filter=data.filter;render(key,{fresh:true});break;
            case 'open-detail':case 'search-detail':navigate(film(data.film).kind==='movie'?'movie':'detail',{film:data.film});break;
            case 'open-anime':navigate('anime',{film:data.film});break;
            case 'resume-film':{const entry=latestHistory(data.film);startPlayback(data.film,entry?.episode||1,entry?.src,entry?.position,entry?.season||1);break;}
            case 'play-detail':if(scene==='error'){toast('暂时无法连接来源，播放进度已保留');break;}startPlayback(film().id,Number(data.episode),film().source,undefined,ui.season);break;
            case 'episode-versions':pushOverlay('versions',{episode:Number(data.episode)});break;
            case 'choose-version':{const manage=record.data.manage;closeOverlay();if(manage)navigate('match',{film:film().id,source:data.source});else startPlayback(film().id,Number(data.episode),data.source,undefined,ui.season);break;}
            case 'synopsis':pushOverlay('synopsis');break;
            case 'manage-metadata':pushOverlay('versions',{episode:3,manage:true});break;
            case 'season':ui.season=Number(data.season);render(key,{fresh:true});break;
            case 'toggle-setting':store.settings[data.setting]=!store.settings[data.setting];persist();render(key);break;
            case 'preference':handlePreference(data.setting);break;
            case 'choice-select':handleChoice(value);break;
            case 'browse-source':ui.source=data.source;ui.folder=[];ui.selectedFile=0;ui.fileSearch='';navigate('files',{source:data.source});break;
            case 'open-source-picker':pushOverlay('source-picker');break;
            case 'choose-source':closeOverlay();openSource(data.type);break;
            case 'source-option':sourceDraft[data.option]=value==='true'?true:value==='false'?false:value;if(data.option==='anonymous'&&sourceDraft.anonymous){sourceDraft.account='';sourceDraft.password='';}clearTimeout(autoSaveTimer);autoSaveTimer=setTimeout(saveSource,400);render(key);break;
            case 'source-test':if(!sourceValid(true))break;sourceDraft.status='正在测试连接…';render(key);simulation(success=>{sourceDraft.status=success?'连接成功':'连接失败';saveSource();render(key);});break;
            case 'choose-root':pushOverlay('file-picker',{directory:true,action:'source-root',path:sourceDraft.root||'/storage/emulated/0'});break;
            case 'source-authorize':pushOverlay('qr',{type:sourceDraft.type});break;
            case 'source-disconnect':openConfirm('断开连接','确认清除当前来源的授权？','source-disconnect');break;
            case 'qr-device':pushOverlay('choice',{title:'设备来源',options:['Android','iOS','Android TV','Web','Windows'],value:record.data.device||'Android',action:'qr-device'});break;
            case 'qr-refresh':record.data.status='正在获取二维码…';scene='normal';$('#scene').value=scene;render();simulation(()=>{record.data.status='请扫码确认授权';toast('二维码已刷新');render();});break;
            case 'qr-confirm':if(scene==='expired'){toast('二维码已失效，请先刷新');break;}if(sourceDraft){sourceDraft.authorized=true;saveSource();closeOverlay();toast('授权完成');}else{record.data.status='授权完成';pushOverlay('info',{title:'授权完成',message:'授权成功分支已展示，可返回来源设置。'});}break;
            case 'password-visibility':{const target=$('#'+data.target);target.type=target.type==='password'?'text':'password';button.setAttribute('aria-pressed',String(target.type==='text'));break;}
            case 'file-open':openFile(Number(data.fileIndex));break;
            case 'file-path':ui.folder=ui.folder.slice(0,Number(data.depth));ui.selectedFile=0;ui.fileSearch='';render('file-0',{fresh:true});break;
            case 'file-search':openEdit('搜索文件',ui.fileSearch,'file-search',{label:'输入文件名'});break;
            case 'file-sort':pushOverlay('choice',{title:'排序',options:['名称升序','名称降序','时间升序','时间降序','大小升序','大小降序'],value:ui.fileSort,action:'file-sort'});break;
            case 'file-refresh':scene='normal';$('#scene').value=scene;render(key);toast('目录已刷新');break;
            case 'file-tools':pushOverlay('actions',{title:'目录工具',items:[['扫描当前目录（含子目录）','scan-directory'],['缓存目录字体','cache-fonts'],['加入常用文件夹','add-current-common']]});break;
            case 'file-context':fileContext(Number(data.fileIndex));break;
            case 'file-resume':closeOverlay();openFile(ui.selectedFile);break;
            case 'file-restart':{const entry=visibleFiles()[ui.selectedFile];closeOverlay();startPlayback(entry.film,entry.episode,ui.source,0);break;}
            case 'file-bind':closeOverlay();navigate('bind',{film:visibleFiles()[ui.selectedFile]?.film||'nia'});break;
            case 'file-metadata':closeOverlay();navigate('match',{film:visibleFiles()[ui.selectedFile]?.film||'nia'});break;
            case 'file-info':pushOverlay('info',{title:'文件信息',message:visibleFiles()[ui.selectedFile]?.name+'\n来源：'+source().name+'\n大小：824 MB\n格式：MKV / HEVC / AAC'});break;
            case 'scan-directory':store.tasks.unshift({title:source().name+' · '+(ui.folder.join('/')||'根目录'),status:'已完成 · 已入库 12 · 未识别 1 · 失败 0'});persist();closeOverlay();toast('扫描任务已完成（本地示例）');break;
            case 'cache-fonts':pushOverlay('font-cache');simulation(()=>{closeOverlay();toast('已缓存 3 个字体文件');});break;
            case 'add-current-common':{const path='/'+ui.folder.join('/');if(!store.common.includes(path))store.common.push(path);persist();closeOverlay();toast('已加入常用文件夹');break;}
            case 'open-history':navigate('history');break;
            case 'toggle-play':playback.playing=!playback.playing;render(key);scheduleHide();break;
            case 'previous':changeEpisode(-1);break;
            case 'next':changeEpisode(1);break;
            case 'open-player-panel':openPanel(data.panel||key.replace('control-',''));break;
            case 'toggle-danmaku':store.danmaku=!store.danmaku;persist();render(key);break;
            case 'select-subtitle':store.subtitle=value;persist();panels.pop();render('control-subtitle');break;
            case 'panel-select':{const kind=panels.at(-1).kind;if(kind==='audio')store.audio=value;else if(kind==='video-track')store.video=value;else if(kind==='speed')store.speed=Number(value);else if(kind==='aspect')store.aspect=value;persist();if(kind==='audio'){panels.pop();render('control-audio');}else render(key);break;}
            case 'pick-episode':savePlayback();playback.episode=Number(value);playback.season=Number(data.season)||playback.season;playback.position=store.history[historyKey()]||0;playback.playing=true;panels=[];render('control-picker');scheduleHide();break;
            case 'reset-speed':store.speed=1;persist();render(key);break;
            case 'offset':case 'offset-reset':{const offsetKey=panels.at(-1).kind==='subtitle-time'?'subtitleOffset':'danmakuOffset';store[offsetKey]=data.action==='offset-reset'?0:Math.round((store[offsetKey]+Number(value))*10)/10;persist();render(key);break;}
            case 'reset-style':{const styleKey=panels.at(-1).kind==='subtitle-style'?'subtitleStyle':'danmakuStyle';store[styleKey]=defaults()[styleKey];persist();render(key);break;}
            case 'toggle-danmaku-type':store.danmakuConfig[data.setting]=!store.danmakuConfig[data.setting];persist();render(key);break;
            case 'danmaku-language':store.danmakuConfig.language=value;persist();render(key);break;
            case 'danmaku-count':pushOverlay('choice',{title:'同屏弹幕数量',options:['不限','自动','20','50','100','200'],value:store.danmakuConfig.count,action:'danmaku-count'});break;
            case 'block-words':pushOverlay('block-words');break;
            case 'add-blocked-word':{const text=$('#field-blocked-word').value.trim();if(!text){toast('请输入关键词');break;}if(!store.blockedWords.includes(text))store.blockedWords.push(text);persist();render('field-blocked-word');break;}
            case 'remove-blocked-word':store.blockedWords.splice(Number(data.index),1);persist();render();break;
            case 'add-player-subtitle':pushOverlay('file-picker',{extension:'subtitle',action:'player-subtitle'});break;
            case 'add-danmaku-track':pushOverlay('file-picker',{extension:'xml',action:'player-danmaku'});break;
            case 'player-retry':retry();playback.playing=true;scheduleHide();break;
            case 'retry':retry();break;
            case 'reauthorize':if(source().type==='cloud115'||source().type==='baidu')openSource(source().type,source());else toast('请打开来源配置并更新授权');break;
            case 'close-dialog':closeOverlay();break;
            case 'confirm-action':confirmAction();break;
            case 'save-edit':saveEdit();break;
            case 'account-profile':navigate(store.user?'profile':'login');break;
            case 'account-gated':navigate(store.user?data.page:'login');break;
            case 'login':performLogin();break;
            case 'profile-account':toast('账号不可修改');break;
            case 'profile-name':openEdit('修改昵称',store.user?.name||'我的账户','name');break;
            case 'password':pushOverlay('password');break;
            case 'save-password':performPassword();break;
            case 'logout':openConfirm('退出登录','确认退出当前账号？','logout');break;
            case 'cover':pushOverlay('cover');break;
            case 'select-cover':store.cover=Number(data.index);persist();closeOverlay();break;
            case 'toggle-follow':{const id=film(route.params.film).id;store.follows=store.follows.includes(id)?store.follows.filter(x=>x!==id):[...store.follows,id];persist();render(key);break;}
            case 'anime-tab':ui.tab=data.tab;render(key);break;
            case 'anime-episode':pushOverlay('info',{title:'第 '+data.episode+' 集',message:'此页展示番剧分集信息。播放文件请从媒体库或作品详情进入。'});break;
            case 'anime-clear':ui.animeQuery='';render('anime-clear',{fresh:true});break;
            case 'history-play':{const entry=historyParts(data.history);startPlayback(entry.id,entry.episode,entry.src,undefined,entry.season);break;}
            case 'task-detail':pushOverlay('info',{title:'扫描任务',message:'目录读取完成\n已入库：12\n未识别：1\n失败：0'});break;
            case 'match-retry':case 'metadata-refresh':{if(record?.kind==='actions')overlays.pop();toast(data.action==='match-retry'?'正在重新识别…':'正在刷新资料…');simulation(success=>{scene=success?'normal':'error';$('#scene').value=scene;render(key);toast(success?'作品资料已更新':'资料请求失败，原有绑定与进度已保留');},null);break;}
            case 'clear-cache':openConfirm('清除'+({system:'系统',danmaku:'弹幕',subtitle:'字幕',play:'播放',font:'字体',other:'其它文件',tmdb:'TMDB 请求'}[data.cache]||'')+'缓存','确认清理缓存？媒体来源、观看记录和资料绑定会保留。','clear-cache',{cache:data.cache});break;
            case 'scan-tab':ui.scanTab=data.tab;render(key);break;
            case 'extensions':pushOverlay('extensions');break;
            case 'save-extensions':{const text=$('#field-extensions').value.toLowerCase().trim();if(!/^[a-z0-9]+(\s*,\s*[a-z0-9]+)*$/.test(text)){$('#extensions-error').textContent='请输入以英文逗号分隔的扩展名，不要输入点号';break;}store.extensions=[...new Set(text.split(',').map(x=>x.trim()))].join(',');persist();closeOverlay();toast('已保存');break;}
            case 'reset-extensions':store.extensions=defaults().extensions;persist();closeOverlay();toast('已恢复默认并保存');break;
            case 'add-scan-folder':pushOverlay('file-picker',{directory:true,action:ui.scanTab==='scan'?'scan-folder':'filter-folder'});break;
            case 'remove-folder':openConfirm('移除目录','确认从'+(ui.scanTab==='scan'?'扫描':'屏蔽')+'列表移除此目录？','remove-scan-folder',{index:Number(data.index),tab:ui.scanTab});break;
            case 'add-common-folder':pushOverlay('file-picker',{directory:true,action:'common-folder'});break;
            case 'common-folder':pushOverlay('choice',{title:'常用文件夹',options:['打开目录','移除此目录'],action:'common-folder',index:Number(data.index)});break;
            case 'toggle-folder-option':store[data.setting]=!store[data.setting];persist();render(key);break;
            case 'theme-select':store.settings.dark_mode=value;store.settings.theme_system=false;persist();render(key);break;
            case 'cast-password':openEdit('连接密码',store.settings.cast_password,'cast-password',{password:true});break;
            case 'cast-info':toast('本地交互示例：192.168.1.88:23333');break;
            case 'web-open':navigate('web',{url:data.url});break;
            case 'bind-tab':ui.bindTab=data.tab;render(key);break;
            case 'unbind':openConfirm('解除绑定','确认解除当前'+(ui.bindTab==='subtitle'?'字幕':'弹幕')+'绑定？','unbind');break;
            case 'bind-file':pushOverlay('file-picker',{extension:ui.bindTab==='subtitle'?'subtitle':'xml',action:'bind-file'});break;
            case 'bound-file':toast('当前绑定文件将在播放时自动加载');break;
            case 'danmaku-search-action':pushOverlay('danmaku-search',{query:$('#binding-search')?.value||''});break;
            case 'search-danmaku':record.data.query=$('#danmaku-keyword').value;toast('正在搜索…');simulation(()=>{scene='normal';$('#scene').value=scene;render('danmaku-keyword');});break;
            case 'download-danmaku':pushOverlay('danmaku-download',{episode:Number(data.episode)});break;
            case 'download-source':record.data.from=value;render(key);break;
            case 'perform-danmaku-download':record.data.status='正在下载…';render(key);simulation(success=>{if(!success){record.data.status='下载失败，请重试。';render(key);return;}store.bindings[bindingId()+':danmaku']=fileName(film(bindingId())).replace('.mkv','.xml');persist();overlays=overlays.filter(x=>!['danmaku-download','danmaku-search'].includes(x.kind));render();toast('弹幕已下载并绑定');});break;
            case 'subtitle-search-action':if(route.page==='bind'){navigate('subtitle-search',{film:bindingId()});break;}ui.subtitleQuery=$('#subtitle-search').value;toast('正在搜索…');simulation(()=>{scene='normal';$('#scene').value=scene;render('subtitle-search');},null);break;
            case 'subtitle-detail':pushOverlay('subtitle-detail',{index:Number(data.index)});break;
            case 'perform-subtitle-download':record.data.status='正在下载…';render(key);simulation(success=>{if(!success){record.data.status='下载失败，请重试。';render(key);return;}overlays.pop();pushOverlay('subtitle-files');});break;
            case 'select-downloaded-subtitle':store.bindings[bindingId()+':subtitle']=data.name;persist();closeOverlay();toast('字幕已下载并绑定');break;
            case 'subtitle-secret':pushOverlay('subtitle-secret');break;
            case 'save-secret':if(!$('#field-secret').value.trim()){toast('请输入密钥');break;}closeOverlay();toast('密钥已用于本次预览');break;
            case 'secret-website':navigate('web',{url:'https://www.assrt.net/usercp.php?action=token'});break;
            case 'segment':pushOverlay('segment',{query:$('#danmaku-keyword')?.value||fileName()});break;
            case 'segment-clear':$('#field-segment-query').value='';$('#field-segment-query').focus();break;
            case 'segment-select':$('#field-segment-query').value=value;break;
            case 'segment-search':{const query=$('#field-segment-query').value;closeOverlay();const input=$('#danmaku-keyword');if(input)input.value=query;else pushOverlay('danmaku-search',{query});break;}
            case 'picker-parent':record.data.path=(record.data.path||'/storage/emulated/0').split('/').slice(0,-1).join('/')||'/';render('picker-parent');break;
            case 'picker-folder':record.data.path=(record.data.path||'/storage/emulated/0').replace(/\/$/,'')+'/'+data.name;render('picker-parent');break;
            case 'picker-select-file':finishFilePicker(data.name,false);break;
            case 'picker-select-directory':finishFilePicker(record.data.path||'/storage/emulated/0',true);break;
            case 'developer-document':navigate('web',{url:'https://api.dandanplay.net/swagger/index.html'});break;
            case 'save-developer-auth':if(!$('#field-app-id').value.trim()||!$('#field-app-secret').value.trim()){toast('请填写 App ID 与 App Secret');break;}store.developerConfigured=true;persist();closeOverlay();toast('鉴权信息仅用于本次预览');break;
            default:throw new Error('Unhandled review action: '+data.action);
        }
    }

    function handlePreference(key) {
        const item=Object.values(native.preferences).flat().find(pref=>pref.key===key);
        const target={metadata_settings:'tasks',license:'license',about_us:'about',dark_mode:'theme'}[key];
        if(target){navigate(target);return;}
        if(item.type==='ListPreference'){chooseSetting(key,item.title,store.settings[key],listOptions[key]||item.entries||['默认']);return;}
        if(item.type==='EditTextPreference'){openEdit(item.title,store.settings[key]||'','setting',{key,message:item.dialogMessage});return;}
        if(key==='http_log_server_token'){pushOverlay('info',{title:item.title,message:'未设置真实访问令牌 · 本地交互示例'});return;}
        if(key==='http_log_server_reset_token'){openConfirm(item.title,'确认重置访问令牌？','developer-action',{messageKey:key});return;}
        if(key==='http_log_server_clear_logs'){openConfirm(item.title,'确认清理已保存日志？','developer-action',{messageKey:key});return;}
        if(key==='developer_credential_migrate_plaintext'){openConfirm(item.title,'执行凭据迁移检查。','developer-action',{messageKey:key});return;}
        if(key==='bugly_test_report'){openConfirm(item.title,'发送测试报告？此预览只展示本地结果。','developer-action',{messageKey:key});return;}
        pushOverlay('info',{title:item.title,message:item.summary||'当前没有可用信息。'});
    }
    function handleChoice(value) {
        const record=overlays.at(-1), data=record.data;
        if(data.action==='setting'){store.settings[data.key]=value;persist();closeOverlay();return;}
        if(data.action==='file-sort'){ui.fileSort=value;closeOverlay();return;}
        if(data.action==='qr-device'){overlays.at(-2).data.device=value;closeOverlay();return;}
        if(data.action==='danmaku-count'){store.danmakuConfig.count=value;persist();closeOverlay();return;}
        if(data.action==='common-folder'){
            if(value==='打开目录'){ui.folder=store.common[data.index].split('/').filter(Boolean);ui.source='local';navigate('files',{source:'local'});}
            else{store.common.splice(data.index,1);persist();closeOverlay();}
        }
    }
    function confirmAction() {
        const data=overlays.at(-1).data;
        switch(data.action){
            case 'clear-cache':if(data.cache!=='tmdb')store.caches[data.cache]=0;persist();closeOverlay();toast('缓存已清理');break;
            case 'logout':{const account=store.user?.account||'';store.user=null;persist();navigate('login',{account});break;}
            case 'delete-source':store.sources=store.sources.filter(item=>item.id!==data.id);persist();closeOverlay();toast('媒体库已删除');break;
            case 'remove-scan-folder':(data.tab==='scan'?store.scan:store.filter).splice(data.index,1);persist();closeOverlay();break;
            case 'unbind':delete store.bindings[bindingId()+':'+ui.bindTab];persist();closeOverlay();toast('已解除绑定');break;
            case 'source-disconnect':if(sourceDraft){sourceDraft.authorized=false;sourceDraft.access='';sourceDraft.refresh='';store.sources=store.sources.filter(item=>item.id!==sourceDraft.id);delete sourceDraft.id;persist();}closeOverlay();toast('已清除授权');break;
            case 'developer-action':closeOverlay();toast('操作完成（本地示例）');break;
            default:closeOverlay();toast('操作已确认');
        }
    }
    function saveEdit() {
        const data=overlays.at(-1).data, value=$('#field-edit-value').value.trim();
        if(data.action==='file-search'){ui.fileSearch=value;ui.selectedFile=0;closeOverlay();return;}
        if(data.action==='name'){
            if(!value){$('#edit-error').textContent='昵称不能为空';return;}
            store.user=store.user||{account:'demo'};store.user.name=value;
        }
        if(data.action==='cast-password')store.settings.cast_password=value;
        if(data.action==='setting'){
            if(data.key==='backup_domain_address'){
                let address;try{address=new URL(value);}catch{ /* Error text below mirrors the native validation. */ }
                const message=!value?'地址保存失败，地址为空':!address?'地址保存失败，协议错误':!address.hostname?'地址保存失败，域名错误':!address.port?'地址保存失败，端口错误':'';
                if(message){$('#edit-error').textContent=message;return;}
            }
            store.settings[data.key]=value;
        }
        persist();closeOverlay();toast('已保存');
    }
    function performLogin() {
        const accountValue=$('#field-account').value.trim(), passwordValue=$('#field-password').value;
        const error=$('#login-error');
        if(!accountValue){error.textContent='请输入账号';$('#field-account').focus();return;}
        if(!passwordValue){error.textContent='请输入密码';$('#field-password').focus();return;}
        if(!store.developerConfigured){toast(str('login_error_developer_credential_required','请先配置开发者鉴权信息'));pushOverlay('developer-auth');return;}
        error.textContent='正在登录…';
        simulation(success=>{if(!success){error.textContent='登录失败，请检查账号或网络后重试。';return;}store.user={account:accountValue,name:'我的账户'};persist();navigate('account');toast('已进入示例账户');},null);
    }
    function performPassword() {
        const oldValue=$('#field-old-password').value, newValue=$('#field-new-password').value;
        if(!oldValue){$('#password-error').textContent='旧密码不能为空';return;}
        if(!newValue){$('#password-error').textContent='新密码不能为空';return;}
        if(oldValue.length<5||newValue.length<5){$('#password-error').textContent='密码长度应为5-20';return;}
        simulation(success=>{if(success){const account=store.user?.account||'demo';store.user=null;persist();navigate('login',{account});toast('修改密码成功，请重新登录');}else $('#password-error').textContent='修改失败，请重试。';});
    }
    function openFile(index) {
        const entry=visibleFiles()[index];if(!entry)return;
        ui.selectedFile=index;
        if(entry.folder){ui.folder.push(entry.name);ui.selectedFile=0;ui.fileSearch='';render('file-0',{fresh:true});return;}
        if(entry.ext==='ass'||entry.ext==='srt'){store.bindings[(entry.film||'nia')+':subtitle']=entry.name;persist();toast('已选择字幕文件');return;}
        if(entry.ext==='xml'){store.bindings[(entry.film||'nia')+':danmaku']=entry.name;persist();toast('已选择弹幕文件');return;}
        if(entry.film)startPlayback(entry.film,entry.episode,ui.source);
        else pushOverlay('info',{title:'文件信息',message:entry.name+'\n此文件不是可播放视频。'});
    }
    function fileContext(index) {
        ui.selectedFile=index;
        pushOverlay('actions',{title:visibleFiles()[index].name,items:[['播放','file-resume'],['从头播放','file-restart'],['弹幕 / 字幕绑定','file-bind'],['作品资料','file-metadata'],['文件信息','file-info']]});
    }
    function finishFilePicker(name,directory) {
        const data=overlays.at(-1).data;
        if(data.action==='source-root'){sourceDraft.root=name;saveSource();closeOverlay();return;}
        if(data.action==='scan-folder'||data.action==='filter-folder'||data.action==='common-folder'){
            const target=data.action==='scan-folder'?store.scan:data.action==='filter-folder'?store.filter:store.common;
            if(!target.includes(name))target.push(name);persist();closeOverlay();return;
        }
        if(data.action==='player-subtitle'){store.subtitle=name;persist();closeOverlay();toast('外挂字幕已添加');return;}
        if(data.action==='player-danmaku'){store.bindings[playback.film+':danmaku']=name;persist();closeOverlay();toast('弹幕轨道已添加');return;}
        if(data.action==='bind-file'){store.bindings[bindingId()+':'+ui.bindTab]=name;persist();closeOverlay();return;}
        closeOverlay();toast('已选择'+(directory?'目录：':'文件：')+name);
    }
    function sourceContext(id) {
        const item=source(id);if(item.type==='local')return;
        pushOverlay('actions',{title:item.name,items:[['编辑媒体库','source-edit',id],['删除媒体库','source-delete',id]]});
    }
    const coreAction=action;
    function dispatch(button) {
        if(button.disabled)return;
        if(button.dataset.action==='source-edit'){const item=structuredClone(source(button.dataset.value));closeOverlay();openSource(item.type,item);return;}
        if(button.dataset.action==='source-delete'){const id=button.dataset.value;closeOverlay();openConfirm('删除媒体库','确认删除以下媒体库？\n\n'+source(id).name,'delete-source',{id});return;}
        coreAction(button);
    }

    stage.addEventListener('click',event=>{
        const button=event.target.closest('[data-action]');
        if(button&&scope().contains(button)){event.preventDefault();dispatch(button);if(isPlayer())scheduleHide();}
        else if(event.target.classList.contains('player-frame')&&!overlays.length&&!panels.length){playback.controls=!playback.controls;render('control-play');scheduleHide();}
    });
    stage.addEventListener('submit',event=>event.preventDefault());
    stage.addEventListener('contextmenu',event=>{
        const item=event.target.closest('[data-source],[data-file-index]');
        if(item?.dataset.source&&item.dataset.action==='browse-source'){event.preventDefault();sourceContext(item.dataset.source);}
        else if(item?.dataset.fileIndex!==undefined){event.preventDefault();fileContext(Number(item.dataset.fileIndex));}
    });
    stage.addEventListener('focusin',event=>{
        const item=event.target.closest('[data-file-index]');
        if(item&&route.page==='files'&&!overlays.length){ui.selectedFile=Number(item.dataset.fileIndex);const preview=$('#file-preview');if(preview)preview.innerHTML=resolveAssets(previewMarkup());}
    });
    stage.addEventListener('input',event=>{
        const node=event.target;
        if(node.id==='media-search'){ui.search=node.value;$('#search-results').innerHTML=searchResults();}
        if(node.dataset.sourceField&&sourceDraft){sourceDraft[node.dataset.sourceField]=node.value;sourceDraft.error='';const error=$('#source-error');if(error)error.textContent='';clearTimeout(autoSaveTimer);autoSaveTimer=setTimeout(saveSource,400);}
        if(node.id==='field-edit-value'&&overlays.at(-1)?.kind==='edit')overlays.at(-1).data.value=node.value;
        if(node.id==='anime-search'){ui.animeQuery=node.value;const caret=node.selectionStart;render('anime-search',{scroll:false});$('#anime-search')?.setSelectionRange(caret,caret);}
        if(node.id==='subtitle-search')ui.subtitleQuery=node.value;
        if(node.dataset.prefRange){store.settings[node.dataset.prefRange]=Number(node.value);persist();$(`[data-output="${node.dataset.prefRange}"]`).textContent=node.value;}
        if(node.dataset.style){const value=node.type==='color'?node.value:Number(node.value);store[node.dataset.kind][node.dataset.style]=value;persist();const output=$(`[data-style-output="${node.dataset.style}"]`);if(output)output.textContent=node.value;updatePlayerAppearance();}
        if(node.classList.contains('timeline')){playback.position=Number(node.value);savePlayback();updateProgress();}
    });
    function updateProgress() {
        const position=$('#position');if(position)position.textContent=time(playback.position);
        const range=$('.timeline');if(range){range.value=playback.position;range.style.setProperty('--progress',playback.position/film(playback.film).duration*100+'%');}
    }
    function updatePlayerAppearance() {
        const subtitle=$('.player-subtitle');
        if(subtitle){subtitle.style.fontSize=32*store.subtitleStyle.size/100+'px';subtitle.style.color=store.subtitleStyle.color;subtitle.style.opacity=store.subtitleStyle.opacity/100;subtitle.style.bottom=51+store.subtitleStyle.vertical+'px';subtitle.style.textShadow=`${store.subtitleStyle.stroke}px ${store.subtitleStyle.stroke}px 1px ${store.subtitleStyle.strokeColor}`;}
        const danmaku=$('.danmaku-layer');if(danmaku){danmaku.style.opacity=store.danmakuStyle.opacity/100;danmaku.style.fontSize=store.danmakuStyle.size*.3+'px';$$('.danmaku-line').forEach(node=>node.style.animationDuration=22*100/store.danmakuStyle.speed+'s');}
    }
    function moveFocus(direction) {
        const origin=document.activeElement, parent=scope();
        if(!stage.contains(origin)){focusKey(defaultKey());return;}
        if(parent!==stage&&!parent.contains(origin)){focusKey();return;}
        const rect=origin.getBoundingClientRect(), vertical=['ArrowUp','ArrowDown'].includes(direction), positive=['ArrowDown','ArrowRight'].includes(direction);
        const ranked=focusables(parent).filter(node=>node!==origin).map(node=>{
            const r=node.getBoundingClientRect(),dx=r.x+r.width/2-rect.x-rect.width/2,dy=r.y+r.height/2-rect.y-rect.height/2;
            const along=vertical?dy:dx,across=vertical?dx:dy;
            const overlap=vertical?r.left<rect.right-2&&r.right>rect.left+2:r.top<rect.bottom-2&&r.bottom>rect.top+2;
            return {node,valid:positive?along>3:along< -3,score:Math.abs(along)+Math.abs(across)*2+(overlap?0:1200)};
        }).filter(candidate=>candidate.valid).sort((a,b)=>a.score-b.score);
        if(ranked.length){ranked[0].node.focus({preventScroll:true});ranked[0].node.scrollIntoView({block:'nearest',inline:'nearest',behavior:'instant'});}
    }
    let longPressTimer, longPressHandled=false;
    stage.addEventListener('pointerdown',event=>{
        const target=event.target.closest('[data-action="browse-source"],[data-action="file-open"]');
        if(!target||event.button!==0)return;
        longPressHandled=false;longPressTimer=setTimeout(()=>{longPressHandled=true;if(target.dataset.source)sourceContext(target.dataset.source);else fileContext(Number(target.dataset.fileIndex));},650);
    });
    stage.addEventListener('pointerup',()=>clearTimeout(longPressTimer));
    stage.addEventListener('pointercancel',()=>clearTimeout(longPressTimer));
    stage.addEventListener('click',event=>{if(longPressHandled){event.stopImmediatePropagation();event.preventDefault();longPressHandled=false;}},true);
    document.addEventListener('keydown',event=>{
        if(event.key==='F1'){event.preventDefault();toggleCatalog();return;}
        if($('dialog[open]'))return;
        const node=document.activeElement, editing=node?.matches('input:not([type=range]):not([type=color]),textarea');
        if(event.key==='Escape'||(event.key==='Backspace'&&!editing)){event.preventDefault();goBack();return;}
        if(!stage.contains(node))return;
        if(event.key==='Tab'&&(overlays.length||panels.length)){event.preventDefault();const nodes=focusables(),index=nodes.indexOf(node);nodes[(index+(event.shiftKey?-1:1)+nodes.length)%nodes.length]?.focus();return;}
        if((event.key==='ContextMenu'||(event.shiftKey&&event.key==='F10'))&&!editing){event.preventDefault();if(node.dataset.source)sourceContext(node.dataset.source);else if(node.dataset.fileIndex!==undefined)fileContext(Number(node.dataset.fileIndex));return;}
        if((event.key==='m'||event.key==='M')&&!editing){event.preventDefault();if(isPlayer()){openPanel('settings');return;}if(route.page==='files'){pushOverlay('actions',{title:'目录工具',items:[['扫描当前目录（含子目录）','scan-directory'],['缓存目录字体','cache-fonts'],['加入常用文件夹','add-current-common']]});return;}if(route.page==='library'){pushOverlay('source-picker');return;}navigate('settings');return;}
        if(isPlayer()&&!overlays.length&&!panels.length){
            if(!playback.controls){
                if(event.key==='ArrowLeft'||event.key==='ArrowRight'){event.preventDefault();seek(event.key==='ArrowLeft'?-10:10);return;}
                if(['Enter','ArrowDown','ArrowUp'].includes(event.key)){event.preventDefault();playback.controls=true;render('control-play');scheduleHide();return;}
            }
            if(event.key===' '){event.preventDefault();playback.playing=!playback.playing;render('control-play');scheduleHide();return;}
        }
        if(event.key==='Enter'&&editing){event.preventDefault();if(node.id==='media-search'){focusKey('search-'+films.find(item=>item.title.includes(ui.search))?.id);return;}if(route.page==='login'){performLogin();return;}if(node.id==='subtitle-search'){dispatch($('[data-action="subtitle-search-action"]'));return;}if(node.id==='danmaku-keyword'){dispatch($('[data-action="search-danmaku"]'));return;}moveFocus('ArrowDown');return;}
        if(event.key==='Enter'&&node?.matches('[role=button]:not(button)')){event.preventDefault();dispatch(node);return;}
        if(event.key==='Enter'&&event.repeat){if(node.dataset.source){event.preventDefault();sourceContext(node.dataset.source);}else if(node.dataset.fileIndex!==undefined){event.preventDefault();fileContext(Number(node.dataset.fileIndex));}return;}
        if(!event.key.startsWith('Arrow'))return;
        if(editing&&['ArrowLeft','ArrowRight'].includes(event.key))return;
        if(node?.matches('input[type=range],input[type=color]')&&['ArrowLeft','ArrowRight'].includes(event.key))return;
        if(node?.classList.contains('readable')&&['ArrowUp','ArrowDown'].includes(event.key)){
            const dir=event.key==='ArrowDown'?1:-1;const scrollable=node.scrollHeight>node.clientHeight?node:node.closest('.scroll');
            if(scrollable&&((dir>0&&scrollable.scrollTop<scrollable.scrollHeight-scrollable.clientHeight-2)||(dir<0&&scrollable.scrollTop>0))){event.preventDefault();scrollable.scrollTop+=dir*70;return;}
        }
        event.preventDefault();moveFocus(event.key);if(isPlayer())scheduleHide();
    });
    function renderCatalog() {
        const query=$('#catalog-search').value.trim().toLowerCase();
        let group='';$('#catalog-pages').innerHTML=pageRecords.filter(item=>(item.title+item.id+item.group+item.source).toLowerCase().includes(query)).map(item=>{
            const heading=group!==item.group?`<p class="catalog-group">${item.group}</p>`:'';group=item.group;
            return heading+`<button class="catalog-item" data-route="${item.id}">${item.title}<small>${item.source}</small></button>`;
        }).join('');
        $('#coverage-count').textContent=pageRecords.length+' 个页面 / 面板入口';
    }
    function toggleCatalog() { const dialog=$('#catalog');if(dialog.open){dialog.close();focusKey(defaultKey());}else{renderCatalog();dialog.showModal();$('#catalog-button').setAttribute('aria-expanded','true');$('#catalog-search').focus();} }
    $('#catalog-button').onclick=toggleCatalog;
    $('#catalog-close').onclick=toggleCatalog;
    $('#catalog-search').oninput=renderCatalog;
    $('#catalog-pages').onclick=event=>{const button=event.target.closest('[data-route]');if(button){$('#catalog').close();navigate(button.dataset.route);}};
    $('#catalog').addEventListener('close',()=>$('#catalog-button').setAttribute('aria-expanded','false'));
    $('#reset-button').onclick=()=>{clearTimeout(autoSaveTimer);sourceDraft=null;route={page:'home',params:{}};playback={film:'nia',episode:3,season:1,source:'cloud115',position:608,playing:false,controls:true,feedback:'',seeking:false};store=defaults();Object.assign(ui,structuredClone(initialUi));persist();$('#catalog').close();routeFrames.clear();history.replaceState({review:true,serial:currentEntry,depth:0},'',serializeRoute());navigate('home',{},true);toast('已恢复本地示例数据');};
    $('#scene').innerHTML=Object.entries(scenes).map(([key,label])=>`<option value="${key}">${label}</option>`).join('');
    $('#scene').onchange=event=>setScene(event.target.value);
    $('#font-size').onchange=event=>{font=Number(event.target.value);history.replaceState(history.state,'',serializeRoute());render(currentKey());};
    function fit() {
        const capture=document.body.classList.contains('capture');
        const width=innerWidth-(capture?0:48),height=innerHeight-(capture?0:108);
        const scale=Math.min(width/1440,height/810);
        const viewport=$('#viewport');viewport.style.width=1440*scale+'px';viewport.style.height=810*scale+'px';
        const fullscreen=document.fullscreenElement;
        stage.style.transform=`scale(${fullscreen?Math.min(innerWidth/1440,innerHeight/810):scale})`;
    }
    $('#fullscreen-button').onclick=async()=>{if(document.fullscreenElement)await document.exitFullscreen();else await $('#viewport').requestFullscreen();fit();focusKey(defaultKey());};
    addEventListener('resize',fit);document.addEventListener('fullscreenchange',fit);
    document.body.classList.toggle('capture',new URLSearchParams(location.search).get('capture')==='1');
    readHash();initRoute();history.replaceState({review:true,serial:0,depth:0},'',serializeRoute());render();fit();
    setInterval(()=>{
        if(!isPlayer()||!playback.playing||['loading','error','expired'].includes(scene))return;
        playback.position=Math.min(film(playback.film).duration,playback.position+store.speed);
        if(playback.position>=film(playback.film).duration){if(store.settings.auto_play_next&&(playback.episode<seasonCount(film(playback.film))||playback.multiSeason&&playback.season===1))changeEpisode(1);else{playback.playing=false;playback.controls=true;render('control-play');}}
        updateProgress();if(Math.floor(playback.position)%5===0)savePlayback();
    },1000);
    setInterval(()=>$$('time.clock',stage).forEach(node=>node.textContent=clock()),30000);
    addEventListener('pagehide',()=>{savePlayback();if(sourceDraft)saveSource();});
    // Read-only inspection plus ordinary navigation for repeatable browser verification.
    window.uiReview={
        pages:pageRecords,
        navigate,
        snapshot:()=>({route:structuredClone(route),scene,font,focus:currentKey(),dialogs:overlays.map(record=>record.kind),panels:panels.map(panel=>panel.kind),playback:{...playback},settings:{...store.settings},sources:structuredClone(store.sources),history:{...store.history},subtitle:store.subtitle,audio:store.audio,danmaku:store.danmaku,subtitleOffset:store.subtitleOffset,danmakuOffset:store.danmakuOffset,bindings:{...store.bindings},blockedWords:[...store.blockedWords],folder:[...ui.folder],user:store.user?{...store.user}:null,scan:[...store.scan],common:[...store.common],caches:{...store.caches},tasks:structuredClone(store.tasks)}),
        setScene,
        back:goBack
    };
})();
