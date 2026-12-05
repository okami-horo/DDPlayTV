/* Design prototype for the confirmed Cinema A shelf. Directory and playback outcomes are in-memory fixtures. */
(() => {
  const query = new URLSearchParams(location.search);
  if (query.get('feature') !== 'episode-scan') return;

  const states = {
    normal: '常规扫描',
    single: '单季',
    nochange: '扫描无变化',
    partial: '部分来源未能核对',
    offline: '所有来源未能核对',
    pending: '文件待识别',
    error: '播放时文件打不开',
    missing: '上次观看整集缺失',
    versions: '同集有替代版本',
    rename: '115 同目录改名',
    'path-rename': '家庭 NAS 路径改名',
    initial: '首次读取',
    empty: '没有可扫描目录',
    long: '超长标题'
  };

  const cloud = '115';
  const nas = '家庭 NAS';
  const label = '乱世千金倪亚·利斯顿';
  const number = n => String(n).padStart(2, '0');

  function version(season, episode, source = cloud, progress = 0, id = 'original') {
    const extension = source === cloud ? 'mp4' : 'mkv';
    return {
      id,
      source,
      file: label + ' - S' + number(season) + 'E' + number(episode) + '.' + extension,
      progress,
      available: true
    };
  }

  function episode(season, n, source = cloud) {
    return {season, n, versions: [version(season, n, source)]};
  }

  window.createSeriesEpisodeScanPreview = () => {
    let scenario;
    let seasons;
    let items;
    let original;
    let task;
    let timer;
    let notify;
    const episodes = season => items?.get(season) ?? [];
    const recent = () => episodes(1)[2];

    function reset(state) {
      clearTimeout(timer);
      scenario = state;
      task = null;
      seasons = state === 'single' ? [1] : [1, 2, 0];
      items = new Map(seasons.map(season => [
        season,
        ['empty', 'initial'].includes(state) ? [] : Array.from(
          {length: {0: 2, 1: 12, 2: 6}[season]},
          (_, i) => episode(season, i + 1, season === 0 ? nas : cloud)
        )
      ]));
      original = recent()?.versions[0];
      if (!original) return;
      original.progress = 42;
      if (state === 'path-rename') {
        original.source = nas;
        original.file = label + ' - S01E03.旧版.mkv';
      } else if (state !== 'missing') {
        recent().versions.push(version(1, 3, nas, 18, 'nas'));
      }
      if (['missing', 'versions'].includes(state)) original.available = false;
      if (['normal', 'single', 'long', 'partial', 'error'].includes(state)) {
        episodes(1)[4].versions[0].available = false;
      }
    }

    function setAvailability(file, available) {
      if (file.available === available) return;
      file.available = available;
      task.changes[available ? 'restored' : 'missing']++;
    }

    function addEpisode(season, n) {
      if (episodes(season).some(item => item.n === n)) return;
      episodes(season).push(episode(season, n));
      task.changes.added++;
    }

    function updateFirstSeason() {
      if (scenario === 'missing') {
        setAvailability(original, true);
      } else if (scenario === 'rename') {
        if (original.file !== '清晰版.mkv') {
          original.file = '清晰版.mkv';
          task.changes.renamed++;
        }
      } else if (scenario === 'pending') {
        setAvailability(episodes(1)[3].versions[0], false);
        task.changes.pending = 2;
      } else if (['normal', 'single', 'long', 'partial', 'error', 'versions'].includes(scenario)) {
        setAvailability(original, false);
        setAvailability(episodes(1)[3].versions[0], false);
        setAvailability(episodes(1)[4].versions[0], true);
        addEpisode(1, 13);
      }
    }

    function updateNas() {
      if (scenario !== 'path-rename' || !original.available) return;
      setAvailability(original, false);
      const next = version(1, 3, nas, 0, 'new-path');
      next.file = label + ' - S01E03.新版.mkv';
      recent().versions.push(next);
      task.changes.newVersions++;
    }

    function start(onChange) {
      if (task?.state === 'running' || !original) return;
      notify = onChange;
      const first = {source: cloud, apply: updateFirstSeason};
      const third = {source: nas, apply: updateNas};
      const steps = scenario === 'path-rename' ? [third, first] : [first, third];
      if (seasons.includes(2)) steps.splice(1, 0, {
        source: cloud,
        apply: () => {
          if (['normal', 'long', 'partial', 'error'].includes(scenario)) addEpisode(2, 7);
        }
      });
      task = {
        state: 'running',
        checked: 0,
        total: steps.length,
        failures: new Set(),
        changes: {added: 0, newVersions: 0, restored: 0, missing: 0, pending: 0, renamed: 0}
      };
      function advance() {
        const step = steps.shift();
        if (scenario === 'offline' || (scenario === 'partial' && step.source === nas)) {
          task.failures.add(step.source);
        } else {
          step.apply();
          task.checked++;
        }
        if (steps.length) timer = setTimeout(advance, 850);
        else task.state = 'done';
        notify();
      }
      timer = setTimeout(advance, 850);
      notify();
    }

    function stop() {
      if (task?.state !== 'running') return;
      clearTimeout(timer);
      task.state = 'stopped';
      notify();
    }

    function feedback() {
      if (!task) return {text: '', warning: false};
      const checked = '已核对 ' + task.checked + '/' + task.total + ' 个目录';
      if (task.state === 'running') return {text: checked, warning: false};
      if (task.state === 'stopped') return {text: '已停止 · ' + checked, warning: false};
      if (!task.checked) return {text: '未能核对目录 · 检查来源连接或登录后重试', warning: true};
      const {added, newVersions, restored, missing, pending, renamed} = task.changes;
      const results = [
        added && '新增 ' + added + ' 集',
        newVersions && '新增 ' + newVersions + ' 个版本',
        restored && restored + ' 个版本恢复',
        missing && missing + ' 个版本缺失',
        renamed && '更新 ' + renamed + ' 个文件名',
        pending && pending + ' 个文件待识别',
        task.failures.size && [...task.failures].join('、') + ' 未能核对'
      ].filter(Boolean);
      return {
        text: results.length ? results.join(' · ') : '已核对 ' + task.checked + ' 个目录，剧集无变化',
        warning: task.failures.size > 0
      };
    }

    const playable = item => item.versions.some(file => file.available);
    function countLabel(season) {
      const total = episodes(season);
      const ready = total.filter(playable).length;
      const missing = total.length - ready;
      return ready + ' 集可播' + (missing ? ' · ' + missing + ' 集缺失' : '');
    }

    return {
      states, reset, episodes, recent, playable, countLabel, start, stop, feedback,
      get original() { return original; },
      get seasons() { return original ? seasons : []; },
      get running() { return task?.state === 'running'; },
      get task() { return task; },
      failsPlayback: (item, file) => scenario === 'error' && item === recent() && file === original
    };
  };
})();
