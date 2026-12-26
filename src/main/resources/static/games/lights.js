import { CELL_COUNT, SIDE, MAX_MOVE_LENGTH, createGrid } from '../grid.js';

export const instructions = '点击一格会切换它和上下左右的灯。\n全部点亮即可阅读全文。';
const ALL_ON = (1 << CELL_COUNT) - 1;

// 与后端 LightsGame.tap 使用相同的行优先编号，最低位对应左上角。
function tap(board, tile) {
  for (let i = 0; i < CELL_COUNT; i++) {
    const rowDistance = Math.abs(Math.floor(i / SIDE) - Math.floor(tile / SIDE));
    const columnDistance = Math.abs((i % SIDE) - (tile % SIDE));
    if (rowDistance + columnDistance <= 1) {
      board ^= 1 << i;
    }
  }
  return board;
}

// 同一格点两次会抵消，点击顺序也不影响结果，只需枚举九格的子集。
function findLightHint(board) {
  for (let mask = 1; mask <= ALL_ON; mask++) {
    let candidate = board;
    for (let i = 0; i < CELL_COUNT; i++) {
      if (mask & (1 << i)) {
        candidate = tap(candidate, i);
      }
    }
    if (candidate === ALL_ON) {
      // 提示解法中编号最小的一格。
      return Math.log2(mask & -mask);
    }
  }
  return -1;
}

export function mountGame({ container, puzzle, setStatus, submit }) {
  const { grid, cells } = createGrid(container, play);
  grid.classList.add('lights');
  let board;
  let moves;

  function play(index) {
    board = tap(board, index);
    moves += index;
    render();
    if (board === ALL_ON) {
      submit(moves);
    } else if (moves.length >= MAX_MOVE_LENGTH) {
      reset();
    }
  }

  function render() {
    cells.forEach((cell, index) => {
      const lit = Boolean(board & (1 << index));
      cell.classList.remove('hint');
      cell.setAttribute('aria-pressed', String(lit));
      cell.setAttribute('aria-label', `第${index + 1}格`);
      cell.textContent = lit ? '✦' : '○';
    });
    setStatus(`已走 ${moves.length} 步`);
  }

  function hint() {
    const tile = findLightHint(board);
    if (tile >= 0) {
      cells[tile].classList.add('hint');
      setStatus(`试试第 ${tile + 1} 格`);
    }
  }

  function reset() {
    board = Number(puzzle.tiles);
    moves = '';
    render();
  }

  reset();
  return { reset, hint };
}
