export const instructions = '红方先行，每步都要将军。选中红子，再点标记处走棋。';

const names = {
  K: '帅', A: '仕', B: '相', N: '马', R: '车', C: '炮', P: '兵',
  k: '将', a: '士', b: '象', n: '馬', r: '車', c: '砲', p: '卒',
};
const red = (piece) => /[A-Z]/.test(piece);
const from = (move) => Math.floor(move / 100);
const to = (move) => move % 100;
const pause = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

function drawBoard() {
  const board = document.createElement('div');
  board.className = 'xiangqi';
  const lines = ['M30 0L50 20M50 0L30 20M30 70L50 90M50 70L30 90', 'M0 40V50M80 40V50'];
  for (let y = 0; y <= 90; y += 10) lines.push('M0 ' + y + 'H80');
  for (let x = 0; x <= 80; x += 10) lines.push('M' + x + ' 0V40M' + x + ' 50V90');
  for (const y of [20, 30, 60, 70]) {
    for (const x of (y === 20 || y === 70 ? [10, 70] : [0, 20, 40, 60, 80])) {
      for (const dx of [-1, 1]) {
        if (x + dx < 0 || x + dx > 80) continue;
        for (const dy of [-1, 1]) {
          lines.push(`M${x + dx * 2.5} ${y + dy}h${-dx * 1.5}v${dy * 1.5}`);
        }
      }
    }
  }
  board.innerHTML = `<svg aria-hidden="true" viewBox="-5 -5 90 100">
    <rect x="-1" y="-1" width="82" height="92" stroke-width=".45"/>
    <path d="${lines.join(' ')}" stroke-width=".22"/>
    <text x="20" y="47.4">楚 河</text><text x="60" y="47.4">汉 界</text>
  </svg>`;
  return board;
}

export function mountGame({ container, puzzle, setStatus, playTurn, submit, fail }) {
  const [initial, limit, options] = puzzle.tiles.split(':');
  const board = drawBoard();
  const history = [];
  let position = [...initial];
  let checks = JSON.parse(options);
  let revision = 0;
  let selected = -1;
  let suggested = -1;
  let last = -1;
  let busy = false;
  let lost = false;
  let hints = puzzle.hints;
  let undos = limit === '3' ? 2 : 0;
  const undo = document.createElement('button');
  undo.type = 'button';
  undo.className = 'xq-undo';
  undo.hidden = !undos;
  undo.onclick = () => act('undo').catch(fail);
  const cells = position.map((_, index) => {
    const cell = document.createElement('button');
    cell.type = 'button';
    cell.onclick = () => select(index);
    board.append(cell);
    return cell;
  });
  container.replaceChildren(board, undo);

  function render() {
    cells.forEach((cell, i) => {
      const piece = position[i];
      const target = checks.includes(selected * 100 + i);
      cell.textContent = names[piece] || '';
      cell.className = [
        red(piece) && 'red', selected === i && 'chosen', target && 'target',
        suggested === i && 'suggested', last === i && 'last',
      ].filter(Boolean).join(' ');
      const label = names[piece] ? (red(piece) ? '红' : '黑') + names[piece] : '空位';
      cell.setAttribute('aria-label', `${Math.floor(i / 9) + 1}行${i % 9 + 1}列 ${label}${target ? ' 可将军' : ''}`);
    });
    undo.disabled = !history.length || !undos || busy;
    undo.textContent = `悔棋（剩 ${undos} 次）`;
  }

  function status() {
    setStatus(`红方走棋 · 剩余 ${limit - history.length} 步`);
  }

  function select(i) {
    if (busy || lost) return;
    suggested = -1;
    if (red(position[i])) {
      selected = selected === i ? -1 : i;
      if (selected >= 0 && !checks.some((move) => from(move) === selected)) {
        setStatus('这枚棋子无法将军，请换一枚红子。');
      } else status();
    } else if (checks.includes(selected * 100 + i)) {
      act(selected * 100 + i).catch(fail);
      return;
    } else {
      selected = -1;
      setStatus('请选择红子，走到能将军的位置。');
    }
    render();
  }

  function movePiece(move) {
    position[to(move)] = position[from(move)];
    position[from(move)] = '.';
    last = to(move);
  }

  async function act(action) {
    if (busy || (lost && action === 'hint')) return;
    if (action === 'hint' && !hints) {
      setStatus('本题提示已用完。');
      return;
    }
    busy = true;
    selected = suggested = -1;
    const request = playTurn(revision + ':' + action);
    if (typeof action === 'number') {
      history.push({ position: [...position], last });
      movePiece(action);
      checks = [];
      setStatus('将军！');
      render();
    }
    const [result] = await Promise.all([request, pause(typeof action === 'number' ? 360 : 0)]);
    revision++;
    checks = result.line;
    lost = result.outcome === 'LOST';
    if (action === 'reset') {
      position = [...initial];
      history.length = 0;
      last = -1;
    } else if (action === 'undo') {
      ({ position, last } = history.pop());
      undos--;
    } else if (action === 'hint') {
      hints = false;
      selected = from(result.reply);
      suggested = to(result.reply);
    } else if (result.reply >= 0) movePiece(result.reply);
    if (result.outcome === 'WON') {
      render();
      setStatus('绝杀！残局破解成功。');
      await pause(680);
      return submit('finish');
    }
    busy = false;
    render();
    if (lost) setStatus('此招无法在限步内连将取胜，' + (undos ? '可悔棋或重来。' : '请重来。'));
    else if (action === 'hint') setStatus('将选中的红子走到金圈处。');
    else status();
  }

  render();
  status();
  return {
    resetLabel: '重新挑战',
    reset: () => act('reset').catch(fail),
    hint: () => act('hint').catch(fail),
  };
}
