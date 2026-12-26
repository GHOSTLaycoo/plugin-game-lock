// 公共层负责预览、加载、提交和刷新。每个游戏独立控制棋盘、提示和走法格式。
const MESSAGE_MS = 1200;
const FADE_MS = 300;
const TEMPLATE = /* HTML */ `
  <div class="stage">
    <div class="preview" aria-hidden="true" inert></div>
    <section>
      <small>
        <svg aria-hidden="true" viewBox="0 0 24 24">
          <rect x="5" y="10" width="14" height="11" rx="3" />
          <path d="M8 10V7a4 4 0 0 1 8 0v3M12 15v2" />
        </svg>
        全文已锁定
      </small>
      <h3>全文已锁定</h3>
      <p>完成挑战即可阅读全文。</p>
      <div class="board"></div>
      <p class="status" role="status">正在加载…</p>
      <footer hidden>
        <button type="button">
          <svg aria-hidden="true" viewBox="0 0 24 24">
            <path d="M3 4v6h6M4 9a9 9 0 1 1 0 7" />
          </svg>
          重置
        </button>
        <button type="button">
          <svg aria-hidden="true" viewBox="0 0 24 24">
            <path d="M9 17c0-4-4-4-4-9a7 7 0 0 1 14 0c0 5-4 5-4 9ZM10 21h4" />
          </svg>
          提示一步
        </button>
      </footer>
      <button hidden id="retry">重新加载</button>
    </section>
  </div>
`;

// 让按需加载的玩法和样式与入口脚本使用同一插件版本。
function asset(path) {
  const url = new URL(path, import.meta.url);
  url.search = new URL(import.meta.url).search;
  return url.href;
}

// 服务端只发排版轮廓。替代文字与原文无关，移除模糊滤镜也无法取得正文。
function drawPreview(container, layout) {
  const blocks = (layout || '').split(',').filter((part) => /^[hpqlcm]\d{1,3}$/.test(part));
  const fallback = ['p112', 'p68', 'h16', 'p98', 'q54', 'p126', 'p80', 'p108'];
  const shapes =
    '清风穿过林间看见远处山海天空泛起柔和的光此刻静静听着雨声沿着小路向前走，浮云掠过窗外。';
  let offset = 0;
  for (const part of [...blocks, ...fallback, ...fallback]) {
    const row = document.createElement('div');
    row.className = part[0];
    const size = Math.min(360, Number(part.slice(1)));
    let text = '';
    for (let i = 0; i < size; i++) {
      offset = (offset + 17) % shapes.length;
      text += shapes[offset];
    }
    row.textContent = text;
    container.append(row);
  }
}

async function request(key, path, headers) {
  const response = await fetch(`/game-lock/v2/${key}/${path}`, { headers, cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`游戏锁请求失败 (${response.status})`);
  }
  return response.json();
}

function mount(host) {
  if (host.shadowRoot) return;
  const key = encodeURIComponent(host.dataset.fullLock);
  const root = host.attachShadow({ mode: 'open' });
  root.innerHTML = TEMPLATE;
  const $ = (selector) => root.querySelector(selector);
  const stage = $('.stage');
  const container = $('.board');
  const status = $('.status');
  const actions = $('footer');
  const reset = $('footer button');
  const hint = $('footer button:last-child');
  const retry = $('#retry');
  // Shadow DOM 的外部样式不阻塞首次绘制。样式就绪后再生成预览，避免占位文字闪现。
  const stylesheet = document.createElement('link');
  stylesheet.rel = 'stylesheet';
  stylesheet.href = asset('./game-lock.css');
  stylesheet.onload = () => drawPreview($('.preview'), host.dataset.layout);
  root.prepend(stylesheet);

  function fail() {
    container.replaceChildren();
    container.inert = false;
    actions.hidden = true;
    status.textContent = '挑战已过期或加载失败，请重试。';
    retry.hidden = false;
  }

  async function unlock(id, moves) {
    // 屏蔽重复点击，避免同一局并发提交。
    if (container.inert) return;
    container.inert = true;
    actions.hidden = true;
    status.textContent = '正在验证…';
    const result = await request(key, 'verify', {
      'X-Game-Id': id,
      'X-Game-Moves': moves,
    });
    stage.style.minHeight = stage.offsetHeight + 'px';
    $('h3').textContent = result.message;
    $('small').textContent = '✦ 已解锁 ✦';
    $('p').hidden = true;
    container.remove();
    status.textContent = '正在打开全文…';
    // 凭据由服务端写入 HttpOnly Cookie，刷新后由主题渲染原文。
    setTimeout(() => stage.classList.add('done'), MESSAGE_MS);
    setTimeout(() => location.reload(), MESSAGE_MS + FADE_MS);
  }

  async function start() {
    retry.hidden = true;
    status.textContent = '正在加载…';
    const puzzle = await request(key, 'challenge');
    // 文件名只接受注册表支持的简单标识，禁止路径分隔符。
    if (!/^[a-z][a-z0-9-]*$/.test(puzzle.game)) throw new Error('无效的游戏标识');
    const { mountGame, instructions } = await import(asset('./games/' + puzzle.game + '.js'));
    $('h3').textContent = puzzle.name;
    $('p').textContent = instructions;
    const controls = mountGame({
      container,
      puzzle,
      setStatus: (message) => {
        status.textContent = message;
      },
      playTurn: (move) =>
        request(key, 'turn', {
          'X-Game-Id': puzzle.id,
          'X-Game-Moves': move,
        }),
      fail,
      submit: (moves) => unlock(puzzle.id, moves).catch(fail),
    });
    reset.lastChild.textContent = controls.resetLabel ?? '重置';
    reset.onclick = controls.reset ?? null;
    reset.hidden = !controls.reset;
    hint.onclick = controls.hint ?? null;
    hint.hidden = !puzzle.hints || !controls.hint;
    actions.hidden = reset.hidden && hint.hidden;
  }

  retry.onclick = () => start().catch(fail);
  start().catch(fail);
}

document.querySelectorAll('[data-full-lock]').forEach(mount);
