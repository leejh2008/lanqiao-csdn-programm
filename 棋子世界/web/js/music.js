// 背景音乐（WebAudio 实时合成古筝风轻音乐，无需音频文件）与提示铃声

let ctx = null;
let unlocked = false;
let bellGain = null;

function ensureCtx() {
  if (ctx) return ctx;
  const AC = window.AudioContext || window.webkitAudioContext;
  if (!AC) return null;
  try { ctx = new AC(); } catch (e) { ctx = null; }
  return ctx;
}

function unlock() {
  const c = ensureCtx();
  if (!c) return;
  if (c.state === 'suspended') { try { c.resume(); } catch (e) {} }
  unlocked = c.state === 'running' || c.state === 'suspended';
}

// 首次触摸 / 点击时解锁音频（浏览器自动播放策略）
if (typeof document !== 'undefined') {
  const onFirst = () => { unlock(); };
  document.addEventListener('pointerdown', onFirst, { once: true });
  document.addEventListener('keydown', onFirst, { once: true });
}

/** 提示铃声：两声清脆的“叮—铃”，不受音乐开关影响 */
export function playBell() {
  const c = ensureCtx();
  if (!c) return;
  if (c.state === 'suspended') { try { c.resume(); } catch (e) {} }
  try {
    if (!bellGain) {
      bellGain = c.createGain();
      bellGain.gain.value = 0.9;
      bellGain.connect(c.destination);
    }
    const t0 = c.currentTime + 0.02;
    const notes = [[988, 0], [1319, 0.19]];
    for (const [freq, dt] of notes) {
      const t = t0 + dt;
      const o1 = c.createOscillator();
      const o2 = c.createOscillator();
      const g = c.createGain();
      o1.type = 'sine'; o1.frequency.value = freq;
      o2.type = 'sine'; o2.frequency.value = freq * 2.01;
      const g2 = c.createGain(); g2.gain.value = 0.22;
      o1.connect(g); o2.connect(g2); g2.connect(g);
      g.connect(bellGain);
      g.gain.setValueAtTime(0.0001, t);
      g.gain.exponentialRampToValueAtTime(0.34, t + 0.012);
      g.gain.exponentialRampToValueAtTime(0.0001, t + 0.85);
      o1.start(t); o2.start(t);
      o1.stop(t + 0.95); o2.stop(t + 0.95);
    }
  } catch (e) {}
}

// ================= 背景音乐 =================
const BEAT = 0.62;
const SCALE = {
  D3: 146.83, A2: 110.0,
  D4: 293.66, E4: 329.63, 'F#4': 369.99, A4: 440.0, B4: 493.88,
  D5: 587.33, E5: 659.25, 'F#5': 739.99, A5: 880.0,
};
// 五声音阶（D 宫）循环旋律：每个元素 [音名, 拍数]
const MELODY = [
  ['D5', 0.5], ['B4', 0.5], ['A4', 1], ['F#4', 0.5], ['A4', 0.5], ['B4', 1],
  ['D5', 0.5], ['E5', 0.5], ['D5', 0.5], ['B4', 0.5], ['A4', 2],
  ['F#4', 0.5], ['A4', 0.5], ['B4', 0.5], ['D5', 0.5], ['E5', 1], ['D5', 0.5], ['B4', 0.5], ['A4', 2.5],
];

function createLoop() {
  const c = ensureCtx();
  if (!c) return null;
  // 输出链：dry → master → destination，另带一条轻回声
  const master = c.createGain();
  master.gain.value = 0.0001;
  master.connect(c.destination);

  const delay = c.createDelay(1.0);
  delay.delayTime.value = 0.34;
  const fb = c.createGain(); fb.gain.value = 0.26;
  const wet = c.createGain(); wet.gain.value = 0.22;
  delay.connect(fb); fb.connect(delay); delay.connect(wet); wet.connect(master);

  function pluck(freq, when, dur, vol) {
    const g = c.createGain();
    const lp = c.createBiquadFilter();
    lp.type = 'lowpass';
    lp.frequency.value = Math.min(3600, freq * 5.2);
    lp.Q.value = 0.6;
    const o1 = c.createOscillator(); o1.type = 'triangle'; o1.frequency.value = freq;
    const o2 = c.createOscillator(); o2.type = 'sine'; o2.frequency.value = freq * 2.004;
    const g2 = c.createGain(); g2.gain.value = 0.26;
    o1.connect(g); o2.connect(g2); g2.connect(g);
    g.connect(lp); lp.connect(master); lp.connect(delay);
    const t = when;
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(vol, t + 0.012);
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    o1.start(t); o2.start(t);
    o1.stop(t + dur + 0.06); o2.stop(t + dur + 0.06);
  }

  function bass(freq, when, dur, vol) {
    const o = c.createOscillator(); o.type = 'sine'; o.frequency.value = freq;
    const g = c.createGain();
    o.connect(g); g.connect(master);
    g.gain.setValueAtTime(0.0001, when);
    g.gain.exponentialRampToValueAtTime(vol, when + 0.09);
    g.gain.exponentialRampToValueAtTime(0.0001, when + dur);
    o.start(when); o.stop(when + dur + 0.05);
  }

  let timer = null;
  let nextTime = 0;
  let idx = 0;
  let beatPos = 0;
  let running = false;

  function schedule() {
    if (!running) return;
    const now = c.currentTime;
    while (nextTime < now + 0.32) {
      const item = MELODY[idx];
      const name = item[0], beats = item[1];
      const when = nextTime;
      if (name && SCALE[name]) pluck(SCALE[name], when, Math.max(1.15, beats * BEAT * 1.7), 0.5);
      const b = Math.round(beatPos);
      if (b % 8 === 0) bass(SCALE.D3, when, 3.4, 0.075);
      else if (b % 8 === 4) bass(SCALE.A2, when, 3.4, 0.075);
      nextTime += beats * BEAT;
      beatPos += beats;
      idx = (idx + 1) % MELODY.length;
    }
  }

  return {
    start(vol) {
      if (running) return;
      if (c.state === 'suspended') { try { c.resume(); } catch (e) {} }
      running = true;
      nextTime = c.currentTime + 0.12;
      idx = 0;
      beatPos = 0;
      master.gain.cancelScheduledValues(c.currentTime);
      master.gain.setValueAtTime(0.0001, c.currentTime);
      master.gain.exponentialRampToValueAtTime(0.9, c.currentTime + 0.25);
      schedule();
      timer = setInterval(schedule, 90);
    },
    stop() {
      if (!running) return;
      running = false;
      if (timer) { clearInterval(timer); timer = null; }
      try {
        master.gain.cancelScheduledValues(c.currentTime);
        master.gain.setValueAtTime(master.gain.value || 0.9, c.currentTime);
        master.gain.exponentialRampToValueAtTime(0.0001, c.currentTime + 0.35);
      } catch (e) {}
    },
    setVolume(v) {
      if (!running) return;
      try {
        master.gain.cancelScheduledValues(c.currentTime);
        master.gain.setTargetAtTime(Math.max(0.0001, v), c.currentTime, 0.08);
      } catch (e) {}
    },
  };
}

/** 在页面里挂一个右下角小窗：开关 + 音量。默认开启、音量 20%，返回 { destroy } */
export function mountMusic(root) {
  if (!root) return { destroy() {} };
  // 默认音量 20%；默认开启，只有用户在小窗里明确关掉过才保持关闭
  let volume = 20;
  let wanted = true;
  try {
    const saved = parseInt(localStorage.getItem('qz_music_vol') || '', 10);
    if (saved >= 0 && saved <= 100) volume = saved;
    wanted = localStorage.getItem('qz_music_on') !== '0';
  } catch (e) {}
  let playing = false;
  let loop = null;

  const dock = document.createElement('div');
  dock.className = 'music-dock';
  dock.innerHTML = `
    <button type="button" class="music-fab" id="music-fab" aria-label="背景音乐" aria-expanded="false">
      <span class="music-note">♫</span><span class="music-label">音乐</span>
    </button>
    <div class="music-panel hidden" id="music-panel">
      <div class="music-title">背景音乐</div>
      <div class="music-row">
        <button type="button" class="music-toggle" id="music-toggle" aria-pressed="false" aria-label="开关背景音乐"><i></i></button>
        <span class="music-state" id="music-state">已关闭</span>
      </div>
      <div class="music-row">
        <span class="music-vol-label">音量</span>
        <input type="range" id="music-vol" min="0" max="100" step="5" value="${volume}" aria-label="音乐音量">
      </div>
      <div class="music-tip">轻柔古筝循环播放，仅本机可听到</div>
    </div>`;
  root.appendChild(dock);

  const fab = dock.querySelector('#music-fab');
  const panel = dock.querySelector('#music-panel');
  const toggle = dock.querySelector('#music-toggle');
  const stateEl = dock.querySelector('#music-state');
  const volEl = dock.querySelector('#music-vol');

  function render() {
    toggle.setAttribute('aria-pressed', playing ? 'true' : 'false');
    toggle.classList.toggle('on', playing);
    stateEl.textContent = playing
      ? '播放中 · ' + volume + '%'
      : (wanted ? '点击页面后自动播放' : '已关闭');
    fab.classList.toggle('playing', playing);
    fab.classList.toggle('auto', wanted && !playing);
  }

  function startMusic() {
    if (!loop) loop = createLoop();
    if (!loop) return false;
    unlock();
    loop.start((volume / 100) * 0.55);
    playing = true;
    wanted = true;
    try { localStorage.setItem('qz_music_on', '1'); } catch (e) {}
    render();
    return true;
  }

  fab.addEventListener('click', () => {
    const willOpen = panel.classList.contains('hidden');
    panel.classList.toggle('hidden', !willOpen);
    fab.setAttribute('aria-expanded', willOpen ? 'true' : 'false');
    if (willOpen) unlock();
  });
  toggle.addEventListener('click', () => {
    unlock();
    if (playing) {
      if (loop) loop.stop();
      playing = false;
      wanted = false;
      try { localStorage.setItem('qz_music_on', '0'); } catch (e) {}
      render();
    } else {
      startMusic();
    }
  });
  volEl.addEventListener('input', () => {
    volume = parseInt(volEl.value, 10) || 0;
    try { localStorage.setItem('qz_music_vol', String(volume)); } catch (e) {}
    if (loop && playing) loop.setVolume(Math.max(0.0001, (volume / 100) * 0.55));
    render();
  });
  // 点小窗以外的地方收起面板
  function onDocClick(e) {
    if (!dock.contains(e.target) && !panel.classList.contains('hidden')) {
      panel.classList.add('hidden');
      fab.setAttribute('aria-expanded', 'false');
    }
  }
  document.addEventListener('click', onDocClick);
  render();

  // 默认开启：浏览器允许时立即播放；否则在第一次点击 / 触摸 / 按键解锁音频后自动开始
  (function tryAuto() {
    if (!wanted) return;
    const c = ensureCtx();
    if (!c) return;
    const go = () => { if (!playing && wanted) startMusic(); };
    if (c.state === 'running') { go(); return; }
    try {
      c.resume().then(() => { if (c.state === 'running') go(); }).catch(() => {});
    } catch (e) {}
  })();

  return {
    destroy() {
      if (loop && playing) loop.stop();
      playing = false;
      document.removeEventListener('click', onDocClick);
      if (dock.parentNode) dock.parentNode.removeChild(dock);
    },
  };
}
