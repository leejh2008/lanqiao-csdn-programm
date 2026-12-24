// 邀请对局 / 公网入口弹窗：默认不暴露网址，统一由「邀请对局」按钮打开
import { api } from './net.js';
import { openModal, toast, escapeHtml, copyText, closeModal } from './ui.js';
import { GAMES, GAME_ORDER } from './games.js';

export function openInviteDialog(opts) {
  opts = opts || {};
  const code = opts.code || '';
  const hasCode = !!code;
  const modal = openModal(`
    <div class="modal-card invite-dialog">
      <button class="modal-close" aria-label="关闭">×</button>
      <div class="modal-eyebrow">${hasCode ? '邀请对局' : '分享入口'}</div>
      <h3 class="modal-title">${hasCode ? '邀请好友加入对局' : '邀请好友对弈'}</h3>
      <p class="modal-desc">${hasCode
        ? '把链接发给好友，对方打开后输入昵称即可入座；也可以把房间码告诉对方，让其在首页输入房间码加入。'
        : '好友打开链接即可进入《棋子世界》，选择棋种与模式开始对局。'}</p>
      <div class="invite-field">
        <div class="invite-field-label">${hasCode ? '邀请链接' : '邀请链接'}</div>
        <div class="invite-copy-row">
          <input id="invite-link" class="text-input mono" readonly value="正在准备…">
          <button class="btn btn-primary" id="invite-copy" disabled>复制</button>
        </div>
      </div>
      ${hasCode ? `
      <div class="invite-code-row">
        <div class="invite-code-box"><span class="invite-field-label">房间码</span><b class="invite-code">${escapeHtml(code)}</b></div>
        <button class="mini-btn" id="invite-code-copy">复制房间码</button>
      </div>` : `
      <div class="invite-quick">
        <div class="invite-field-label">选一种棋，立即开局</div>
        <div class="invite-quick-grid">
          ${GAME_ORDER.map((id) => `<button type="button" class="quick-game" data-pick="${id}">${escapeHtml(GAMES[id].name)}</button>`).join('')}
        </div>
      </div>`}
      <div class="invite-status" id="invite-status">正在准备邀请链接…</div>
    </div>`, { dismissable: true });

  let stopped = false;
  const linkInput = modal.querySelector('#invite-link');
  const statusEl = modal.querySelector('#invite-status');
  const copyBtn = modal.querySelector('#invite-copy');

  copyBtn.addEventListener('click', async () => {
    const link = linkInput.dataset.link || '';
    if (!link) { toast('邀请链接还在准备中，请稍候', 'err'); return; }
    const ok = await copyText(link);
    toast(ok ? (hasCode ? '邀请链接已复制' : '邀请链接已复制') : '复制失败，请手动选择复制', ok ? 'ok' : 'err');
  });
  linkInput.addEventListener('focus', () => linkInput.select());
  const codeCopy = modal.querySelector('#invite-code-copy');
  if (codeCopy) {
    codeCopy.addEventListener('click', async () => {
      const ok = await copyText(code);
      toast(ok ? '房间码已复制' : '复制失败，请手动复制', ok ? 'ok' : 'err');
    });
  }
  modal.querySelectorAll('[data-pick]').forEach((b) => {
    b.addEventListener('click', () => {
      const id = b.getAttribute('data-pick');
      closeModal();
      if (opts.onPick) opts.onPick(id);
    });
  });

  function setLink(base) {
    const link = hasCode ? (base + '/?room=' + encodeURIComponent(code)) : base;
    linkInput.value = link;
    linkInput.dataset.link = link;
    copyBtn.disabled = false;
  }

  async function refresh() {
    if (stopped || !document.body.contains(modal)) return;
    const h = await api('/api/health', undefined, 'GET');
    if (stopped || !document.body.contains(modal)) return;
    const lan = (h && h.lanUrl) ? h.lanUrl : '';
    const t = h && h.ok ? h.tunnel : null;

    // 未启用自动隧道：本机/局域网访问时退回局域网地址，部署到公网域名时直接用当前域名
    if (h && h.ok && !t) {
      const host = location.hostname;
      const isLocal = host === 'localhost' || host === '127.0.0.1' || host === '0.0.0.0' || host === '::1'
        || /^10\./.test(host) || /^192\.168\./.test(host) || /^172\.(1[6-9]|2\d|3[01])\./.test(host);
      setLink(isLocal ? (lan || location.origin) : location.origin);
      statusEl.className = 'invite-status ok';
      statusEl.innerHTML = '<span class="dot"></span>' + (isLocal ? '当前仅同一网络下可访问。' : '好友在任何网络下均可打开。');
      return;
    }
    if (t && t.status === 'running' && t.url) {
      setLink(t.url);
      let note = '好友在任何网络下均可打开。';
      if (t.note && /Enter site/i.test(t.note)) {
        note = '首次打开会看到提示页，点一次 Enter site 即可进入；链接约 60 分钟后会失效。';
      } else if (t.provider === 'cloudflared') {
        note = '好友在任何网络下均可直接打开。';
      } else if (t.note) {
        note = t.note;
      }
      let extra = '';
      if (lan) extra = `同一 WiFi 下也可使用：${lan}${hasCode ? '/?room=' + encodeURIComponent(code) : ''}`;
      statusEl.className = 'invite-status ok';
      statusEl.innerHTML = `<span class="dot"></span>${escapeHtml(note)}${extra ? `<br><span class="invite-lan">${escapeHtml(extra)}</span>` : ''}`;
      return;
    }
    // 建立中：先给出局域网地址兜底
    if (lan) {
      setLink(lan);
    } else {
      copyBtn.disabled = true;
      linkInput.value = '正在准备邀请链接…';
    }
    statusEl.className = 'invite-status';
    if (t && t.status === 'starting') {
      statusEl.textContent = lan
        ? '邀请链接正在准备（约 10–20 秒），已先给出同一 WiFi 可用的地址…'
        : '邀请链接正在准备，通常需要 10–20 秒…';
      setTimeout(refresh, 1800);
      return;
    }
    // 失败
    if (lan) setLink(lan);
    statusEl.textContent = '邀请链接暂不可用，请稍后重试。';
  }
  refresh();
}
