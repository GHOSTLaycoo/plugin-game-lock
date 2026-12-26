import { MAX_MOVE_LENGTH, createGrid } from '../grid.js';

export const instructions = '点击两格交换位置。\n按从左到右、从上到下排成 1 到 9。';
const SORTED_DIGITS = '123456789';

export function mountGame({ container, puzzle, setStatus, submit }) {
  const { cells } = createGrid(container, play);
  let board;
  let moves;
  let selected;

  function play(index) {
    // 两个不同的下标才算一次交换，再次点选同一格则取消选中。
    if (selected < 0) {
      selected = index;
      render();
      return;
    }
    if (selected !== index) {
      [board[selected], board[index]] = [board[index], board[selected]];
      moves += `${selected}${index}`;
    }
    selected = -1;
    render();
    if (board.join('') === SORTED_DIGITS) {
      submit(moves);
    } else if (moves.length >= MAX_MOVE_LENGTH) {
      reset();
    }
  }

  function render() {
    cells.forEach((cell, index) => {
      cell.classList.remove('hint');
      cell.setAttribute('aria-pressed', String(selected === index));
      cell.setAttribute('aria-label', `数字${board[index]}`);
      cell.textContent = board[index];
    });
    setStatus(`已走 ${moves.length / 2} 步`);
  }

  function hint() {
    selected = -1;
    render();
    const target = board.findIndex((digit, index) => digit !== SORTED_DIGITS[index]);
    if (target === -1) return;
    const source = board.indexOf(SORTED_DIGITS[target]);
    cells[target].classList.add('hint');
    cells[source].classList.add('hint');
    setStatus('交换这两格');
  }

  function reset() {
    board = puzzle.tiles.split('');
    moves = '';
    selected = -1;
    render();
  }

  reset();
  return { reset, hint };
}
