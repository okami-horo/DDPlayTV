// Browser-only behavior and coverage checks; this never drives an Android device.
const fs = require('node:fs');
const path = require('node:path');
const {createRequire} = require('node:module');
const runtimeRoot = process.env.DDPLAY_RUNTIME_MODULES || path.join(process.env.USERPROFILE, '.cache/codex-runtimes/codex-primary-runtime/dependencies/node/node_modules');
const runtimeRequire = createRequire(path.join(runtimeRoot, 'package.json'));
const {chromium} = runtimeRequire('playwright');
const output = path.resolve(__dirname, '../previews/current-ui-review');
const base = process.env.DDPLAY_REVIEW_URL || 'http://127.0.0.1:4193/current-app/';
const results = [], errors = [], requests = [], coverage = [];
const assert = (value, message) => { if (!value) throw new Error(message); };

async function main() {
    fs.mkdirSync(output, {recursive:true});
    const browser = await chromium.launch({channel:'msedge',headless:true});
    const context = await browser.newContext({viewport:{width:1440,height:810},deviceScaleFactor:1});
    const page = await context.newPage();
    page.on('pageerror', error => errors.push(error.stack||error.name+': '+error.message));
    page.on('requestfailed', request => requests.push({url:request.url(),error:request.failure()?.errorText}));
    const snapshot = () => page.evaluate(() => uiReview.snapshot());
    const click = key => page.locator(`[data-key="${key}"]`).last().click();
    async function go(id, params = {}) {
        await page.evaluate(({id,params}) => uiReview.navigate(id,params,true),{id,params});
    }
    async function record(name, image = false) {
        const data = await snapshot(); results.push({name,...data});
        if(image){await page.locator('#toast').waitFor({state:'hidden'});await page.waitForTimeout(160);await page.screenshot({path:path.join(output,name+'.png')});}
        console.log('PASS '+name);
        return data;
    }
    try {
        await page.goto(new URL('/',base).href);
        await page.waitForFunction(() => window.uiReview);
        assert(page.url().includes('/current-app/'),'Root URL did not redirect to the runnable entry');
        await page.goto(base+'?capture=1');
        await page.waitForFunction(() => window.uiReview);
        const pages = await page.evaluate(() => uiReview.pages);
        const implementation=fs.readFileSync(path.join(__dirname,'app.js'),'utf8');
        const actions=new Set([...implementation.matchAll(/case '([^']+)'/g)].map(match=>match[1]).concat(['source-edit','source-delete']));
        for(const entry of pages){
            await go(entry.id);
            const check=await page.evaluate(()=>({
                text:document.getElementById('stage').innerText,
                focus:document.getElementById('stage').contains(document.activeElement),
                actions:[...document.querySelectorAll('#stage [data-action]')].map(node=>node.dataset.action),
                broken:[...document.querySelectorAll('#stage img')].filter(node=>node.complete&&!node.naturalWidth).map(node=>node.src),
                dialogs:[...document.querySelectorAll('#stage .dialog-box')].map(node=>{const r=node.getBoundingClientRect();return {left:r.left,top:r.top,right:r.right,bottom:r.bottom};})
            }));
            assert(check.text.trim(),entry.id+': empty render');
            assert(!/@(?:string|array|color|dimen)\//.test(check.text),entry.id+': unresolved Android resource reference');
            assert(fs.existsSync(path.resolve(__dirname,'../../../..',entry.source)),entry.id+': native source mapping does not exist');
            assert(check.focus,entry.id+': missing default focus');
            assert(!check.broken.length,entry.id+': broken images '+check.broken.join(','));
            assert(check.actions.every(action=>actions.has(action)),entry.id+': unhandled action '+check.actions.filter(action=>!actions.has(action)));
            assert(check.dialogs.every(rect=>rect.left>=-1&&rect.top>=-1&&rect.right<=1441&&rect.bottom<=811),entry.id+': dialog outside stage');
            await page.waitForTimeout(130);
            await page.screenshot({path:path.join(output,'route-'+entry.id+'.png')});
            coverage.push({...entry,render:'passed',focus:'passed',actions:[...new Set(check.actions)]});
        }
        console.log('PASS page inventory: '+pages.length);
        for(const id of ['home','library','detail','files','player','settings','tasks','follow','bind','subtitle-search']){
            for(const scene of ['normal','empty','loading','error','expired']){
                await go(id);await page.evaluate(scene=>uiReview.setScene(scene),scene);
                assert(await page.locator('#stage').innerText(),id+': '+scene+' empty');
            }
        }
        await record('ordinary-empty-loading-error-expired');

        // Real DPAD events: shell -> source directory -> subfolder -> playback -> BACK restoration.
        await go('home');
        await page.keyboard.press('ArrowRight');await page.keyboard.press('Enter');
        assert((await snapshot()).route.page==='library','DPAD failed to open library');
        await page.keyboard.press('ArrowDown');await page.keyboard.press('Enter');
        assert((await snapshot()).route.page==='files','DPAD failed to enter source');
        await page.keyboard.press('Enter');await page.keyboard.press('Enter');await page.keyboard.press('Enter');
        assert((await snapshot()).route.page==='player','DPAD failed to play episode');
        await page.keyboard.press('Escape');assert(!(await snapshot()).playback.controls,'BACK should hide controls first');
        await page.keyboard.press('Escape');await page.waitForTimeout(100);
        assert((await snapshot()).route.page==='files','BACK did not return to source');
        assert((await snapshot()).focus?.startsWith('file-'),'File focus was not restored');
        await record('dpad-primary-path',true);

        // Latest seven-action control geometry, fixed labels and modal focus.
        await go('player');
        const geometry=await page.evaluate(()=>[...document.querySelectorAll('.player-control')].map(node=>({key:node.dataset.key,width:node.getBoundingClientRect().width,height:node.getBoundingClientRect().height})));
        assert(geometry.length===7,'Seven player controls were not retained');
        assert(geometry.every(rect=>rect.width===58&&rect.height===58),'Player circles differ from native 58px geometry');
        await click('control-subtitle');await click('track-0');
        assert((await snapshot()).subtitle==='关','Subtitle Off selection was not applied');
        assert((await snapshot()).focus==='control-subtitle','Subtitle return focus lost');
        await click('control-subtitle');await page.keyboard.press('Tab');
        assert(await page.locator('.quick-menu').evaluate(node=>node.contains(document.activeElement)),'Tab escaped subtitle menu');
        await page.keyboard.press('Escape');await click('control-audio');await click('track-1');
        assert((await snapshot()).audio==='中文 · 立体声','Audio selection failed');
        const on=(await snapshot()).danmaku;await click('control-danmaku');assert((await snapshot()).danmaku!==on,'Danmaku switch failed');
        await record('player-track-danmaku',true);
        await page.keyboard.press('m');await click('panel-subtitle-time');await click('offset-0.5');
        assert((await snapshot()).subtitleOffset===.5,'Subtitle offset failed');
        await page.keyboard.press('Escape');assert((await snapshot()).panels.at(-1)==='settings','Nested BACK did not restore settings');
        await page.keyboard.press('Escape');await page.keyboard.press('Escape');await page.keyboard.press('ArrowRight');
        assert((await snapshot()).playback.position>=618,'Hidden-controls right seek was not 10 seconds');
        await record('player-nested-back-seek');

        // Movie identity, cross-season queue, separate progress keys and return focus.
        await go('movie',{film:'space'});assert((await snapshot()).route.params.film==='space','Movie route replaced the selected work');
        assert((await page.locator('.sc-title').innerText()).includes('星际漫游'),'Movie detail shows a different work');
        await go('detail',{film:'nia'});await page.evaluate(()=>uiReview.setScene('seasons'));await click('season-1');
        await click('episode-12');await click('version-0');await click('control-next');
        assert((await snapshot()).playback.season===2&&(await snapshot()).playback.episode===1,'Next did not advance across seasons');
        await click('control-picker');await click('pick-s2-3');
        assert((await snapshot()).playback.season===2&&(await snapshot()).playback.episode===3,'Season-two episode was not selected');
        await page.locator('.timeline').evaluate(node=>{node.value=387;node.dispatchEvent(new Event('input',{bubbles:true}));});
        assert(Object.entries((await snapshot()).history).some(([key,value])=>key.includes(':s2e3:')&&value===387),'Season-two progress overwrote season one');
        await page.keyboard.press('Escape');await page.keyboard.press('Escape');await page.waitForTimeout(100);
        assert((await snapshot()).route.page==='detail'&&!(await snapshot()).dialogs.length,'Playback BACK reopened the dismissed version chooser');
        assert((await snapshot()).focus==='episode-12','Episode shelf focus was not restored');
        await record('movie-season-queue-history-return');
        await go('panel-video-track');await click('track-1');assert(await page.locator('[data-key="track-1"]').getAttribute('aria-pressed')==='true','Video track selection was not retained');
        await go('panel-subtitle-style');await page.locator('#slider-size').evaluate(node=>{node.value=150;node.dispatchEvent(new Event('input',{bubbles:true}));});
        await page.keyboard.press('Escape');assert(await page.locator('.player-subtitle').evaluate(node=>getComputedStyle(node).fontSize)==='48px','Subtitle style disappeared after panel BACK');
        await record('video-track-subtitle-style');

        // Persistent settings and conditional Media3/mpv rows.
        await go('settings');await click('pref-player_type');await click('choice-1');
        assert((await snapshot()).settings.player_type==='mpv Player','Kernel preference failed');
        await click('advanced');
        assert(await page.locator('[data-key="pref-mpv_audio_output"]').count(),'mpv-specific rows missing');
        assert(!await page.locator('[data-key="pref-exo_local_proxy_mode"]').count(),'Media3 rows remain visible for mpv');
        await page.reload();await page.waitForFunction(()=>window.uiReview);
        assert((await snapshot()).settings.player_type==='mpv Player','Preference did not survive reload');
        await record('persistent-kernel-settings',true);

        // Source validation, anonymous-mode visibility, autosave and edit/delete.
        await go('library');await click('add-source');await click('type-webdav');await click('source-test');
        assert(await page.locator('#source-error').innerText(),'Empty source was not rejected');
        await page.locator('#field-url').fill('https://nas.example.test/dav/');
        await page.locator('#field-name').fill('测试 WebDAV');await click('login-mode-anonymous');
        assert(!await page.locator('#field-account').count(),'Anonymous source retains account field');
        await page.waitForTimeout(450);await click('source-test');await page.waitForTimeout(500);
        assert((await snapshot()).sources.some(item=>item.name==='测试 WebDAV'),'Valid source was not autosaved');
        await page.keyboard.press('Escape');
        const added=(await snapshot()).sources.find(item=>item.name==='测试 WebDAV');
        await page.locator(`[data-key="source-${added.id}"]`).click({button:'right'});await page.locator('[data-action="source-delete"]').click();await click('cancel');
        assert((await snapshot()).sources.some(item=>item.id===added.id),'Cancel removed the source');
        await page.locator(`[data-key="source-${added.id}"]`).click({button:'right'});await page.locator('[data-action="source-delete"]').click();await click('confirm');
        assert(!(await snapshot()).sources.some(item=>item.id===added.id),'Confirmed source was not removed');
        await record('source-validation-autosave-cancel-delete');

        await go('source-webdav');
        const form=await page.evaluate(()=>({width:document.querySelector('.source-dialog').getBoundingClientRect().width,fields:['url','name','account','password'].map(key=>{const r=document.getElementById('field-'+key).getBoundingClientRect();return {x:r.x,y:r.y,width:r.width};})}));
        assert(form.width===660,'Source dialog differs from the native 440dp width');
        assert(form.fields.every(field=>field.x===form.fields[0].x&&field.width===600),'WebDAV fields must be full-width vertical rows');
        assert(form.fields.every((field,i)=>!i||field.y>form.fields[i-1].y),'WebDAV field order differs from native');
        await record('native-source-form-geometry');

        // QR expiration, retry, selected device, automatic save and disconnect.
        await go('library');await click('add-source');await click('type-cloud115');
        await page.locator('#field-name').fill('扫码测试来源');await click('authorize');await click('qr-device');await click('choice-4');
        assert((await page.locator('[data-key="qr-device"]').innerText()).includes('Windows'),'QR device selection failed');
        await page.evaluate(()=>uiReview.setScene('expired'));await click('qr-confirm');
        assert(!(await snapshot()).sources.some(item=>item.name==='扫码测试来源'),'Expired QR code authorized a source');
        await click('qr-refresh');await page.waitForTimeout(500);
        assert((await page.locator('#qr-status').innerText()).includes('请扫码确认'),'QR retry status did not update');
        await click('qr-confirm');assert((await snapshot()).sources.some(item=>item.name==='扫码测试来源'&&item.authorized),'QR confirmation was not saved');
        await click('disconnect');await click('cancel');assert((await snapshot()).sources.some(item=>item.name==='扫码测试来源'),'Disconnect cancellation removed source');
        await click('disconnect');await click('confirm');assert(!(await snapshot()).sources.some(item=>item.name==='扫码测试来源'),'Disconnect did not clear authorization');
        await record('qr-expiration-retry-save-disconnect');

        // Search, no results, navigation stack and focus restoration.
        await go('home');await click('nav-search');await page.locator('#media-search').fill('不存在的名称');
        assert((await page.locator('#search-results').innerText()).includes('没有找到'),'Search empty result missing');
        await page.locator('#media-search').fill('乱世');await click('search-nia');
        assert((await snapshot()).route.page==='detail','Search did not enter detail');
        await page.keyboard.press('Escape');await page.waitForTimeout(100);
        assert((await snapshot()).dialogs.at(-1)==='search','BACK lost the search dialog');
        assert(await page.locator('#media-search').inputValue()==='乱世','BACK lost the search keyword');
        assert((await snapshot()).focus==='search-nia','BACK did not restore the selected search result');
        await page.goForward();await page.waitForTimeout(100);assert((await snapshot()).route.page==='detail','Browser forward did not restore detail');
        await page.goBack();await page.waitForTimeout(100);assert((await snapshot()).dialogs.at(-1)==='search','Browser back lost search state');
        await record('search-detail-return');

        // Native detail management chooses a physical file before recognition.
        await go('detail');await click('manage');
        assert((await page.locator('[data-dialog="versions"]').innerText()).includes('选择要管理的文件'),'Detail management skipped file choice');
        await click('version-0');assert((await snapshot()).route.page==='match','Managed file did not open recognition');
        await page.evaluate(()=>uiReview.setScene('error'));await click('match-retry');await page.waitForTimeout(500);
        assert((await snapshot()).scene==='error','Recognition failure did not retain error state');
        await page.evaluate(()=>uiReview.setScene('normal'));await click('match-retry');await page.waitForTimeout(500);
        assert((await snapshot()).scene==='normal','Recognition retry failed');
        await record('metadata-file-choice-and-retry');

        // Account gate, unchanged typed values, native password rules and forced re-login.
        await go('login');await click('login');assert(await page.locator('#login-error').innerText(),'Empty account was accepted');
        await page.locator('#field-account').fill('demo');await page.locator('#field-password').fill('12345');await click('login');
        assert((await snapshot()).dialogs.at(-1)==='developer-auth','Missing developer credentials did not gate login');
        await page.locator('#field-app-id').fill('review-app');await page.locator('#field-app-secret').fill('review-secret');await click('developer-save');
        assert(await page.locator('#field-account').inputValue()==='demo'&&await page.locator('#field-password').inputValue()==='12345','Developer gate lost the login form');
        await click('login');await page.waitForTimeout(500);assert((await snapshot()).user?.account==='demo','Demo login failed');
        await click('account-profile');await click('profile-name');await page.locator('#field-edit-value').fill('交互检查');await click('save');
        assert((await snapshot()).user.name==='交互检查','Nickname did not update');
        await page.locator('[data-action="password"]').click();await click('password-save');
        assert(await page.locator('#password-error').innerText()==='旧密码不能为空','Old-password validation differs from native');
        await page.locator('#field-old-password').fill('12345');await click('password-save');
        assert(await page.locator('#password-error').innerText()==='新密码不能为空','New-password validation differs from native');
        await page.locator('#field-new-password').fill('1234');await click('password-save');
        assert(await page.locator('#password-error').innerText()==='密码长度应为5-20','Password length validation differs from native');
        await page.locator('#field-new-password').fill('12345');await click('password-save');await page.waitForTimeout(500);
        assert((await snapshot()).route.page==='login'&&!(await snapshot()).user,'Password update did not require login again');
        assert(!JSON.stringify(await page.evaluate(()=>localStorage)).includes('review-secret'),'A secret was persisted in browser storage');
        await record('account-gate-profile-password');
        await go('account');await click('account-cover');assert(await page.locator('.cover-grid>button').count()===20,'Native avatar inventory differs');
        await click('cover-17');await page.reload();await page.waitForFunction(()=>window.uiReview);
        assert(await page.locator('[data-key="account-cover"] svg').count()===1,'Selected native avatar did not survive reload');
        await go('follow');await page.locator('#anime-search').fill('不存在');await click('anime-clear');
        assert(await page.locator('#anime-search').inputValue()==='','Anime clear did not clear the query');
        assert(await page.locator('.anime-card').count()===2,'Anime clear removed follows instead of the query');
        await record('native-avatar-anime-search-clear');

        // Directory selection, confirmation cancellation and immediate preferences.
        await go('scan');const folderCount=(await snapshot()).scan.length;await click('add-folder');await click('pick-folder-Download');await click('picker-select-directory');
        assert((await snapshot()).scan.length===folderCount+1,'Selected scan directory was not added');
        await go('cache');const oldCache=(await snapshot()).caches.play;await page.locator('[data-cache="play"]').click();await click('cancel');
        assert((await snapshot()).caches.play===oldCache,'Cancelled cache clear changed data');
        await page.locator('[data-cache="play"]').click();await click('confirm');assert((await snapshot()).caches.play===0,'Cache clear failed');
        await go('theme');assert(!await page.locator('[data-action="theme-select"]').count(),'Manual theme rows should be hidden while following system');await click('pref-theme_system');
        await page.locator('[data-action="theme-select"][data-value="浅色"]').click();assert((await snapshot()).settings.dark_mode==='浅色','Light theme selection failed');
        await page.reload();await page.waitForFunction(()=>window.uiReview);assert((await snapshot()).settings.dark_mode==='浅色','Theme did not survive reload');
        await page.locator('[data-action="theme-select"][data-value="深色"]').click();
        await record('directory-cache-theme');

        // Subtitle/danmaku binding, downloads, confirmation and cancelled jobs.
        await go('bind');await click('bind-file');await click('pick-file-S01E03.xml');
        assert((await snapshot()).bindings['nia:danmaku']==='S01E03.xml','Local danmaku binding failed');
        await click('unbind');await click('cancel');assert((await snapshot()).bindings['nia:danmaku'],'Cancel removed binding');
        await click('unbind');await click('confirm');assert(!(await snapshot()).bindings['nia:danmaku'],'Unbind confirmation failed');
        await click('binding-search-button');
        await click('danmaku-result-0');await click('download-confirm');await page.keyboard.press('Escape');await page.waitForTimeout(500);
        assert(!(await snapshot()).bindings['nia:danmaku'],'Cancelled download changed binding');
        await go('subtitle-detail');await click('subtitle-download');await page.waitForTimeout(500);await click('subtitle-file-简体中文.ass');
        assert((await snapshot()).bindings['nia:subtitle']==='简体中文.ass','Subtitle download/file selection failed');
        await record('bindings-download-cancellation');
        await go('bind',{film:'space'});await click('bind-file');await click('pick-file-S01E03.xml');
        assert((await snapshot()).bindings['space:danmaku']==='S01E03.xml','Binding was applied to a different work');
        await record('binding-work-identity');

        // All deep routes can render at large font and have an in-scope focused target.
        await page.locator('#font-size').selectOption('1.3',{force:true});
        for(const entry of pages){await go(entry.id);assert(await page.locator('#stage').evaluate(node=>node.contains(document.activeElement)),entry.id+': large-font focus lost');}
        await record('all-routes-font130');
        await page.locator('#font-size').selectOption('1',{force:true});
        await page.keyboard.press('F1');await page.locator('#reset-button').click();
        assert((await snapshot()).settings.player_type==='Media3 Player'&&(await snapshot()).scan.length===1,'Reset did not restore demo defaults');
        for(const id of ['home','library','detail','movie','files','player','panel-settings','panel-subtitle','panel-danmaku-config','settings','source-webdav','add-source','account','profile','login','cover','follow','scan','theme','license']){await go(id);await record('final-'+id,true);}

        // Direct-file distribution has no server dependency.
        const offline=await context.newPage();offline.on('pageerror',error=>errors.push(error.stack||error.name+': '+error.message));
        await offline.goto(require('node:url').pathToFileURL(path.join(__dirname,'index.html')).href+'?capture=1#settings');
        await offline.waitForFunction(()=>window.uiReview);assert(await offline.locator('#stage').innerText(),'Direct HTML did not render');await offline.close();
        const standaloneContext=await browser.newContext({viewport:{width:1440,height:810},offline:true});
        const standalone=await standaloneContext.newPage(),standaloneRequests=[];
        standalone.on('pageerror',error=>errors.push(error.stack||error.name+': '+error.message));
        standalone.on('request',request=>standaloneRequests.push(request.url()));
        standalone.on('requestfailed',request=>requests.push({url:request.url(),error:request.failure()?.errorText}));
        const standaloneUrl=require('node:url').pathToFileURL(path.join(__dirname,'dist/DDPlayTV.html')).href;
        await standalone.goto(standaloneUrl+'?capture=1');await standalone.waitForFunction(()=>window.uiReview);
        for(const entry of pages){
            await standalone.evaluate(id=>uiReview.navigate(id,{},true),entry.id);
            const check=await standalone.evaluate(async()=>{
                await Promise.all([...document.querySelectorAll('#stage img')].map(node=>node.decode().catch(()=>{})));
                return {focus:document.getElementById('stage').contains(document.activeElement),broken:[...document.querySelectorAll('#stage img')].filter(node=>!node.naturalWidth).map(node=>node.src),relative:[...document.querySelectorAll('#stage [style]')].some(node=>node.getAttribute('style').includes('../'))};
            });
            assert(check.focus&&!check.broken.length&&!check.relative,entry.id+': standalone assets/focus failed');
        }
        await standalone.evaluate(()=>uiReview.navigate('home',{},true));
        await standalone.keyboard.press('ArrowRight');await standalone.keyboard.press('Enter');
        await standalone.keyboard.press('ArrowDown');await standalone.keyboard.press('Enter');
        assert((await standalone.evaluate(()=>uiReview.snapshot())).route.page==='files','Standalone DPAD source navigation failed');
        await standalone.keyboard.press('Escape');
        assert((await standalone.evaluate(()=>uiReview.snapshot())).route.page==='library','Standalone BACK failed');
        await standalone.keyboard.press('F1');await standalone.locator('#standalone-help-button').click();
        assert(await standalone.locator('#standalone-help').evaluate(node=>node.open),'Standalone help did not open');
        await standalone.keyboard.press('Escape');assert(!await standalone.locator('#standalone-help').evaluate(node=>node.open),'Standalone help BACK failed');
        assert(standaloneRequests.every(url=>url.startsWith('blob:')||url.startsWith('data:')||url.split('?')[0]===standaloneUrl),'Standalone requested an external dependency');
        await standaloneContext.close();await record('standalone-all-routes-assets-dpad-help');
        assert(!errors.length,'Browser exceptions: '+errors.join('\n'));
        assert(!requests.length,'Failed requests: '+JSON.stringify(requests));
        const sourceHashes=Object.fromEntries(['index.html','app.css','app.js','native-data.js','build-standalone.cjs','verify.cjs','README.md','dist/DDPlayTV.html'].map(file=>[file,require('node:crypto').createHash('sha256').update(fs.readFileSync(path.join(__dirname,file))).digest('hex')]));
        const result={verifiedAt:new Date().toISOString(),pages:pages.length,sourceHashes,coverage,checks:results,errors,requests,limits:['Browser fixtures only','No live service or Android/physical-TV verification','Pixel equivalence is not established for every native state']};
        fs.writeFileSync(path.join(output,'verification.json'),JSON.stringify(result,null,2));
        const designFor=id=>['detail','movie'].includes(id)?'详情 A':id==='files'?'文件 C':id==='player'||id.startsWith('panel-')?'播放器 B / 当前原生侧栏':id==='home'?'首页 Cinema':'当前 Android 源码 / 深层页面设计';
        const matrix=['# 页面与状态覆盖矩阵','','此表由 verify.cjs 生成。最近浏览器验证：'+result.verifiedAt+'。共 '+pages.length+' 个入口。','','每行“通过”仅表示网页常规渲染、默认焦点、资源与动作映射通过，且独立离线 HTML 也可打开该入口。视觉参照列是还原依据，不代表逐页原生像素对照通过。原生完整状态对照和本次实体 TV 验收均未执行。','','## 页面入口','','| ID | 页面 / 面板 | 原生来源 | 视觉参照 | 网页 / 离线入口 | 原生全状态对照 |','| --- | --- | --- | --- | --- | --- |',...coverage.map(entry=>'| `'+entry.id+'` | '+entry.title+' | [`'+entry.source+'`](../../../../'+entry.source+') | '+designFor(entry.id)+' | 通过 | 待核对 |'),'','## 状态与交互','','| 覆盖组 | 实现与浏览器验证 | 原生 / TV 验证 |','| --- | --- | --- |','| 首页、媒体库、详情、文件、播放器、设置、任务、追番、绑定、字幕搜索 | 常规 / 空 / 加载 / 失败 / 过期场景可渲染；并非每页独立实现所有状态 | 本次未执行 |','| 主导航和文件播放 | 真实键盘方向键 / Enter / BACK；目录层级和焦点恢复 | 本次未执行 |','| 播放器 | 七项控件与 58px 圆形、字幕 Off、音视频轨、弹幕、面板嵌套返回、Tab 范围、10 秒跳转 | 真实解码与字幕渲染未执行 |','| 详情和搜索 | 电影身份、多季 / 跨季、分季分文件进度、版本与管理文件选择、查询 / 焦点恢复、浏览器前进后退 | 本次未执行 |','| 来源 | 表单校验、匿名、自动保存、660px 弹窗、二维码过期 / 刷新 / 设备选择、保存 / 断开 / 删除确认 | 服务模拟 |','| 账户 | 鉴权前置、输入保持、昵称、密码规则与重新登录、20 个头像、追番清空仅清搜索词 | 服务模拟 |','| 设置 | Media3 / mpv 条件项与刷新保存、主题、扫描目录、缓存取消 / 确认 | 浏览器存储 |','| 绑定与下载 | 弹幕 / 字幕选择、目标作品身份、解绑确认、取消下载不绑定、字幕文件选择 | 文件与下载模拟 |','| 大字号 | 74 个入口 130% 下可渲染并有默认焦点；不代表全部滚动状态视觉一致 | Android 非线性字体缩放未比对 |','| 独立 HTML | 断网下 74 个入口、所有内嵌图片、DPAD 与 BACK、帮助打开 / 关闭；无外部依赖请求 | 不涉及 Android |','','详细观察、源文件哈希和限制见 [verification.json](../previews/current-ui-review/verification.json)。本地截图 `../previews/current-ui-review/route-<ID>.png`，最终关键画面 `final-*.png`。','','## 验证边界','','74 个目录入口不等同于覆盖所有参数组合和每个原生运行状态。本任务未给原生 UI 或真实服务新增验收结论。所选稿的关键画面已供人工视觉检查；未逐页逐像素比较的部分继续保留为待核对。',''].join('\n');
        fs.writeFileSync(path.join(__dirname,'COVERAGE.md'),matrix);
        console.log('BROWSER VERIFICATION SUCCESSFUL: '+pages.length+' routes, '+results.length+' behavioral/capture observations, no browser errors');
    } finally {
        await browser.close();
        if(errors.length)fs.writeFileSync(path.join(output,'browser-errors.json'),JSON.stringify(errors,null,2));
        else if(fs.existsSync(path.join(output,'browser-errors.json')))fs.unlinkSync(path.join(output,'browser-errors.json'));
    }
}
main().catch(error=>{console.error(error.stack);process.exitCode=1;});
