import { describe, expect, it } from 'vitest';
import { placeFloating } from './floating';

const screen = { width: 1280, height: 800 };
const button = (top: number, left = 100) => ({ top, left, width: 200, height: 44 });
const list = { width: 200, height: 250 };

describe('placeFloating', () => {
  it('đủ chỗ thì mở xuống dưới, sát nút', () => {
    expect(placeFloating(button(100), list, screen)).toMatchObject({
      side: 'below',
      top: 148,
      left: 100,
    });
  });

  it('sát đáy thì mở lên trên và chạm đúng mép trên của nút', () => {
    const p = placeFloating(button(700), list, screen);
    expect(p.side).toBe('above');
    expect(p.top + list.height + 4).toBe(700);
  });

  it('thiếu chỗ bên dưới nhưng bên trên còn chật hơn thì vẫn mở xuống và thu thấp lại', () => {
    const p = placeFloating(button(60), list, { width: 1280, height: 300 });
    expect(p).toMatchObject({ side: 'below', maxHeight: 300 - 8 - 108 });
  });

  it('cả hai phía đều chật thì chọn phía rộng hơn, không tràn khỏi màn hình', () => {
    const p = placeFloating(button(200), { width: 200, height: 600 }, { width: 360, height: 400 });
    expect(p.side).toBe('above');
    expect(p.maxHeight).toBe(188);
    expect(p.top).toBe(8);
  });

  it('nút nằm ngoài màn hình thì chiều cao không bao giờ âm', () => {
    expect(placeFloating(button(900), list, screen).maxHeight).toBeGreaterThanOrEqual(0);
    expect(placeFloating(button(-300), list, { width: 360, height: 0 }).maxHeight).toBe(0);
  });

  it('sát mép phải thì lùi vào trong', () => {
    const p = placeFloating(button(100, 1200), { width: 300, height: 100 }, screen);
    expect(p.left + 300).toBe(1272);
  });

  it('căn phải: mép phải của bảng trùng mép phải của nút, không vượt mép trái', () => {
    const wide = { width: 320, height: 100 };
    expect(placeFloating(button(100, 900), wide, screen, { align: 'end' }).left).toBe(780);
    expect(placeFloating(button(100, 10), wide, screen, { align: 'end' }).left).toBe(8);
  });

  it('rộng bằng nút khi được yêu cầu; bảng rộng hơn màn hình thì co lại', () => {
    expect(
      placeFloating(button(100), { width: 90, height: 100 }, screen, { matchWidth: true }).width,
    ).toBe(200);
    expect(placeFloating(button(100), list, screen).width).toBeNull();
    expect(
      placeFloating(button(100, 8), { width: 500, height: 100 }, { width: 360, height: 800 }),
    ).toMatchObject({ width: 344, left: 8 });
  });

  it('tôn trọng chiều cao tối đa', () => {
    expect(
      placeFloating(button(100), { width: 200, height: 900 }, screen, { maxHeight: 250 }).maxHeight,
    ).toBe(250);
  });
});
