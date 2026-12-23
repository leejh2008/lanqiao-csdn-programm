// 接口与 SSE 封装
export async function api(path, body, method) {
  const opt = { method: method || 'POST', headers: { 'Content-Type': 'application/json' } };
  if (body !== undefined) opt.body = JSON.stringify(body);
  try {
    const res = await fetch(path, opt);
    let data = null;
    try { data = await res.json(); } catch (e) { data = null; }
    if (!data) return { ok: false, error: '服务器返回异常（' + res.status + '）' };
    return data;
  } catch (e) {
    return { ok: false, error: '网络连接失败，请检查服务是否在运行' };
  }
}

export function openSse(code, token, onSnapshot, onStatus) {
  let es = null;
  let closed = false;
  let retryTimer = null;

  function connect() {
    if (closed) return;
    try {
      es = new EventSource('/api/rooms/' + encodeURIComponent(code) + '/events?token=' + encodeURIComponent(token));
    } catch (e) {
      if (onStatus) onStatus(false);
      retryTimer = setTimeout(connect, 1500);
      return;
    }
    es.onopen = () => { if (onStatus) onStatus(true); };
    es.onmessage = (e) => {
      try { onSnapshot(JSON.parse(e.data)); } catch (err) {}
    };
    es.onerror = () => {
      if (onStatus) onStatus(false);
      if (es && es.readyState === 2 && !closed) {
        es.close();
        retryTimer = setTimeout(connect, 1500);
      }
    };
  }

  connect();
  return {
    close() {
      closed = true;
      clearTimeout(retryTimer);
      if (es) es.close();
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
