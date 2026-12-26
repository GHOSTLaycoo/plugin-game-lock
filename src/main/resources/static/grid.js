// 只有现有两款 3×3 游戏共用这些限制。其他玩法可以自行创建界面和操作格式。
export const SIDE = 3;
export const CELL_COUNT = SIDE * SIDE;
export const MAX_MOVE_LENGTH = 200;

export function createGrid(container, onPlay) {
  const grid = document.createElement('div');
  grid.className = 'grid';
  const cells = Array.from({ length: CELL_COUNT }, (_, index) => {
    const cell = document.createElement('button');
    cell.type = 'button';
    cell.onclick = () => onPlay(index);
    return cell;
  });
  grid.append(...cells);
  container.replaceChildren(grid);
  return { grid, cells };
}
