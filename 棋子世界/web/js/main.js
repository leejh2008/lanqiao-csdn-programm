import { renderHome } from './home.js';
import { mountGame } from './game.js';

const root = document.getElementById('app');
let cleanup = null;
let renderedHome = false;

// 邀请链接使用 ?room=CODE（查询参数在隧道提示页跳转后不会丢失），这里转成内部路由
(function normalizeRoomQuery() {
  try {
    const params = new URLSearchParams(location.search);
    const room = (params.get('room') || '').trim().toUpperCase();
    if (/^[A-Z0-9]{4,8}$/.test(room)) {
      history.replaceState(null, '', '/#/room/' + room);
    } else if (location.search) {
      history.replaceState(null, '', '/');
    }
  } catch (e) {}
})();

function navigate(hash) {
  if (location.hash === hash) {
    render();
    return;
  }
  location.hash = hash;
}

function render() {
  if (cleanup) {
    try { cleanup(); } catch (e) {}
    cleanup = null;
  }
  const hash = location.hash || '#/';
  const m = hash.match(/^#\/room\/([A-Za-z0-9]+)/);
  if (m) {
    renderedHome = false;
    const c = mountGame(root, m[1].toUpperCase(), navigate);
    cleanup = typeof c === 'function' ? c : null;
    window.scrollTo(0, 0);
  } else {
    if (renderedHome) return;
    renderedHome = true;
    renderHome(root, navigate);
    cleanup = null;
    window.scrollTo(0, 0);
  }
}

window.addEventListener('hashchange', render);
render();
