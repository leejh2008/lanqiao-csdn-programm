// 接口与实时通道封装
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/**
 * 请求封装：
 * - 带超时（默认 12 秒），避免隧道丢包导致请求一直悬挂；
 * - GET 失败自动重试 3 次（短退避），减少网络抖动导致的误报；
 * - 网络层失败返回 { ok:false, net:true }，业务错误原样返回。
 */
export async function api(path, body, method, opts) {
  const m = method || 'POST';
  const timeoutMs = (opts && opts.timeoutMs) || 12000;
  const tries = (m === 'GET' && !(opts && opts.noRetry)) ? 3 : 1;
  for (let i = 0; i < tries; i++) {
    if (i > 0) await sleep(320 * i);
    const ctrl = typeof AbortController !== 'undefined' ? new AbortController() : null;
    const timer = ctrl ? setTimeout(() => { try { ctrl.abort(); } catch (e) {} }, timeoutMs) : null;
    try {
      const opt = { method: m, headers: { 'Content-Type': 'application/json' }, cache: 'no-store' };
      if (ctrl) opt.signal = ctrl.signal;
      if (body !== undefined) opt.body = JSON.stringify(body);
      const res = await fetch(path, opt);
      let data = null;
      try { data = await res.json(); } catch (e) { data = null; }
      if (timer) clearTimeout(timer);
      if (!data) {
        if (res.status >= 500 && i + 1 < tries) continue;
        return { ok: false, net: res.status >= 500, error: '服务暂时不可用，请稍后重试' };
      }
      return data;
    } catch (e) {
      if (timer) clearTimeout(timer);
      if (i + 1 >= tries) return { ok: false, net: true, error: '网络有点波动，请稍后重试' };
    }
  }
  return { ok: false, net: true, error: '网络有点波动，请稍后重试' };
}

/**
 * 实时状态通道：优先 SSE（本地与多数线路毫秒级推送）；
 * 若 2.6 秒内收不到任何事件（例如部分隧道会缓冲流式响应），
 * 自动切换为长轮询 /api/rooms/{code}/poll，保证双端棋盘与计时器一致。
 * 网络抖动做 3.5 秒防抖，避免偶发失败就提示"连接已断开"。
 */
export function openStream(code, token, onSnapshot, onStatus) {
  let closed = false;
  let es = null;
  let sseTimer = null;
  let sseWorking = false;
  let polling = false;
  let lastVersion = 0;

  let onlineState = true;
  let offlineTimer = null;
  function report(ok) {
    if (closed) return;
    if (ok) {
      if (offlineTimer) { clearTimeout(offlineTimer); offlineTimer = null; }
      if (!onlineState) {
        onlineState = true;
        if (onStatus) onStatus(true);
      }
      return;
    }
    if (offlineTimer || !onlineState) return;
    offlineTimer = setTimeout(() => {
      offlineTimer = null;
      if (!closed && onlineState) {
        onlineState = false;
        if (onStatus) onStatus(false);
      }
    }, 3500);
  }

  function startPolling() {
    if (closed || polling) return;
    polling = true;
    let failures = 0;
    async function loop() {
      if (closed) return;
      let ctrl = null;
      let timer = null;
      try {
        const url = '/api/rooms/' + encodeURIComponent(code) + '/poll?token=' + encodeURIComponent(token)
          + '&since=' + lastVersion + '&timeout=12000';
        ctrl = typeof AbortController !== 'undefined' ? new AbortController() : null;
        if (ctrl) timer = setTimeout(() => { try { ctrl.abort(); } catch (e) {} }, 24000);
        const res = await fetch(url, { cache: 'no-store', signal: ctrl ? ctrl.signal : undefined });
        if (timer) clearTimeout(timer);
        if (closed) return;
        const data = await res.json();
        if (!data || data.ok === false) {
          if (data && data.ok === false && data.error) {
            // 身份失效之类的业务错误：不重试
            report(true);
            return;
          }
          report(false);
          await sleep(1200);
          return loop();
        }
        report(true);
        failures = 0;
        if (typeof data.version === 'number' && data.version !== lastVersion) {
          lastVersion = data.version;
          onSnapshot(data);
        }
        return loop();
      } catch (e) {
        if (timer) clearTimeout(timer);
        if (closed) return;
        report(false);
        failures++;
        await sleep(Math.min(3000, 600 + failures * 400));
        return loop();
      }
    }
    loop();
  }

  function fallbackToPolling() {
    clearTimeout(sseTimer);
    if (es) { try { es.close(); } catch (e) {} es = null; }
    startPolling();
  }

  function startSse() {
    if (closed) return;
    try {
      es = new EventSource('/api/rooms/' + encodeURIComponent(code) + '/events?token=' + encodeURIComponent(token));
    } catch (e) {
      startPolling();
      return;
    }
    sseWorking = false;
    sseTimer = setTimeout(() => {
      if (closed || sseWorking) return;
      fallbackToPolling();
    }, 2600);
    es.onopen = () => {};
    es.onmessage = (e) => {
      if (closed) return;
      sseWorking = true;
      clearTimeout(sseTimer);
      report(true);
      try {
        const data = JSON.parse(e.data);
        if (typeof data.version === 'number') lastVersion = data.version;
        onSnapshot(data);
      } catch (err) {}
    };
    es.onerror = () => {
      if (closed) return;
      fallbackToPolling();
    };
  }

  startSse();
  return {
    close() {
      closed = true;
      clearTimeout(sseTimer);
      if (offlineTimer) clearTimeout(offlineTimer);
      if (es) { try { es.close(); } catch (e) {} es = null; }
    },
  };
}

export function saveSession(code, session) {
  try { localStorage.setItem('qz_room_' + code, JSON.stringify(session)); } catch (e) {}
}

export function loadSession(code) {
  try {
    const raw = localStorage.getItem('qz_room_' + code);
    return raw ? JSON.parse(raw) : null;
  } catch (e) { return null; }
}

export function clearSession(code) {
  try { localStorage.removeItem('qz_room_' + code); } catch (e) {}
}
