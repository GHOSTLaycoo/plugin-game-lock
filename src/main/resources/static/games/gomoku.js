export const instructions = '你执黑先手，率先连成五子即可阅读全文。';

const pause = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

export function mountGame({ container, puzzle, setStatus, playTurn, fail, submit }) {
  const side = Number(puzzle.tiles);
  const center = Math.floor((side * side) / 2);
  const board = document.createElement('div');
  board.className = 'gomoku';
  board.setAttribute('role', 'group');
  board.setAttribute('aria-label', '15 路五子棋盘，方向键移动，回车落子');
  board.style.setProperty('--side', side);
  let busy = false;
  let finished = false;
  let turn = 0;
  let cursor = center;
  let latest;

  function describe(index, value) {
    const row = Math.floor(index / side) + 1;
    const col = (index % side) + 1;
    cells[index].setAttribute('aria-label', row + ' 行 ' + col + ' 列，' + value);
  }

  // 整个棋盘只占一个 Tab 焦点，可用方向键在交叉点之间移动。
  function focusAt(index) {
    cells[cursor].tabIndex = -1;
    cursor = index;
    cells[cursor].tabIndex = 0;
    cells[cursor].focus({ preventScroll: true });
  }

  // 标准 15 路棋盘的四个星位在第 4、12 线，天元在中央。
  const star = (n) => n === 3 || n === side - 4;
  const cells = Array.from({ length: side * side }, (_, index) => {
    const cell = document.createElement('button');
    cell.type = 'button';
    cell.tabIndex = index === center ? 0 : -1;
    if (index === center || (star(index % side) && star(Math.floor(index / side)))) {
      cell.className = 'star';
    }
    cell.onclick = () => {
      if (busy || finished || cell.dataset.stone) return;
      focusAt(index);
      play(index).catch(fail);
    };
    cell.onkeydown = (event) => {
      const delta = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -side, ArrowDown: side }[event.key];
      if (!delta) return;
      event.preventDefault();
      const next = index + delta;
      if (next < 0 || next >= cells.length) return;
      if (Math.abs((next % side) - (index % side)) > 1) return;
      focusAt(next);
    };
    return cell;
  });

  function clear() {
    turn = 0;
    finished = false;
    latest = null;
    cells[cursor].tabIndex = -1;
    cursor = center;
    cells[cursor].tabIndex = 0;
    cells.forEach((cell, index) => {
      cell.classList.remove('latest', 'winning');
      delete cell.dataset.stone;
      cell.removeAttribute('aria-disabled');
      describe(index, '空位');
    });
    setStatus('轮到你了，点击交叉点落子');
  }

  function place(index, stone) {
    latest?.classList.remove('latest');
    latest = cells[index];
    latest.dataset.stone = stone;
    latest.classList.add('latest');
    latest.setAttribute('aria-disabled', 'true');
    describe(index, stone === 'black' ? '黑子' : '白子');
  }

  async function play(index) {
    busy = true;
    place(index, 'black');
    setStatus('白棋思考中…');
    // 思考动画和网络请求并行，快速响应时也能看清黑白落子的先后顺序。
    const [result] = await Promise.all([playTurn(turn + ':' + index), pause(260)]);
    turn++;
    if (result.reply >= 0) place(result.reply, 'white');
    result.line.forEach((cell) => cells[cell].classList.add('winning'));
    finished = result.outcome !== 'PLAYING';
    if (result.outcome === 'WON') {
      setStatus('黑棋五子连珠，挑战成功！');
      await pause(680);
      await submit('finish');
      return;
    }
    if (result.outcome === 'LOST') setStatus('白棋连成五子，再来一局吧！');
    else if (result.outcome === 'DRAW') setStatus('棋盘已满，本局平局。');
    else setStatus('轮到你了 · 你执黑棋');
    busy = false;
  }

  async function reset() {
    if (busy || !turn) return;
    busy = true;
    await playTurn('reset');
    clear();
    busy = false;
  }

  // 网线与交叉点共用坐标系，缩放时避免重复背景的像素舍入误差。
  const ns = 'http://www.w3.org/2000/svg';
  const lines = document.createElementNS(ns, 'svg');
  lines.setAttribute('aria-hidden', 'true');
  lines.setAttribute('viewBox', [-0.5, -0.5, side, side].join(' '));
  const path = document.createElementNS(ns, 'path');
  const span = side - 1;
  path.setAttribute(
    'd',
    Array.from({ length: side }, (_, i) => 'M0 ' + i + 'H' + span + 'M' + i + ' 0V' + span).join(
      ' ',
    ),
  );
  path.setAttribute('vector-effect', 'non-scaling-stroke');
  lines.append(path);
  board.append(lines, ...cells);
  container.replaceChildren(board);
  clear();
  return { reset: () => reset().catch(fail), resetLabel: '再来一局' };
}
