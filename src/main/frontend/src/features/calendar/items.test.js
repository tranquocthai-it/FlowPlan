import { describe, expect, it } from 'vitest';
import { removeItem, upsertItem } from './items.js';

const a = { id: 'evt-a', title: 'A', version: 0 };
const b = { id: 'evt-b', title: 'B', version: 0 };

describe('danh sách sự kiện (ARCH-11)', () => {
    it('upsertItem thay đúng bản có cùng id, giữ thứ tự, không sửa mảng cũ', () => {
        const before = [a, b];
        const after = upsertItem(before, { ...b, title: 'B2', version: 1 });

        expect(after.map((i) => i.title)).toEqual(['A', 'B2']);
        expect(before[1].title).toBe('B');
    });

    it('upsertItem đưa sự kiện mới lên đầu', () => {
        expect(upsertItem([a], b).map((i) => i.id)).toEqual(['evt-b', 'evt-a']);
    });

    it('removeItem bỏ sự kiện theo id', () => {
        expect(removeItem([a, b], 'evt-a')).toEqual([b]);
    });
});
