// 轻量 UI 辅助：toast 与弹窗
export function escapeHtml(s) {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

export function toast(text, type) {
  const root = document.getElementById('toast-root');
  if (!root) return;
  const el = document.createElement('div');
  el.className = 'toast' + (type === 'err' ? ' err' : '');
  el.textContent = text;
  root.appendChild(el);
  setTimeout(() => {
    el.classList.add('out');
    setTimeout(() => el.remove(), 320);
  }, 2600);
}

let modalEl = null;

export function openModal(html, opts) {
  closeModal();
  const root = document.getElementById('modal-root');
  const mask = document.createElement('div');
  mask.className = 'modal-mask';
  mask.innerHTML = html;
  root.appendChild(mask);
  modalEl = mask;
  if (!opts || opts.dismissable !== false) {
    mask.addEventListener('click', (e) => {
      if (e.target === mask) closeModal();
    });
  }
  const closeBtn = mask.querySelector('.modal-close');
  if (closeBtn) closeBtn.addEventListener('click', closeModal);
  return mask;
}

export function closeModal() {
  if (modalEl) {
    modalEl.remove();
    modalEl = null;
  }
}

export function confirmDialog(opts) {
  const mask = openModal(`
    <div class="modal-card narrow">
      <button class="modal-close" aria-label="关闭">×</button>
      <div class="modal-eyebrow">${escapeHtml(opts.eyebrow || '请确认')}</div>
      <h3 class="modal-title">${escapeHtml(opts.title || '')}</h3>
      <p class="modal-desc">${escapeHtml(opts.desc || '')}</p>
      <div class="modal-actions">
        <button class="btn btn-outline" data-act="cancel">${escapeHtml(opts.cancelText || '取消')}</button>
        <button class="btn btn-primary" data-act="ok">${escapeHtml(opts.okText || '确定')}</button>
      </div>
    </div>`);
  mask.querySelector('[data-act="cancel"]').addEventListener('click', closeModal);
  mask.querySelector('[data-act="ok"]').addEventListener('click', () => {
    closeModal();
    if (opts.onOk) opts.onOk();
  });
}

export async function copyText(text) {
  try {
    if (navigator.clipboard && window.isSecureContext) {
      await navigator.clipboard.writeText(text);
      return true;
    }
  } catch (e) {}
  try {
    const ta = document.createElement('textarea');
    ta.value = text;
    ta.style.position = 'fixed';
    ta.style.opacity = '0';
    document.body.appendChild(ta);
    ta.select();
    const ok = document.execCommand('copy');
    ta.remove();
    return ok;
  } catch (e) { return false; }
}
