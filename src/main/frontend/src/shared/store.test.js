import { describe, expect, it, vi } from 'vitest';
import { createStore } from './store.js';

describe('createStore (ARCH-11)', () => {
    it('giữ một đối tượng state duy nhất, set() gộp thay đổi vào đó', () => {
        const store = createStore({ items: [], selectedDate: '2026-12-01' });
        const ref = store.state;

        store.set({ selectedDate: '2026-12-02' });

        expect(store.state).toBe(ref);
        expect(store.state).toEqual({ items: [], selectedDate: '2026-12-02' });
    });

    it('báo cho người nghe các khóa vừa đổi; huỷ đăng ký thì không báo nữa', () => {
        const store = createStore({ a: 1, b: 2 });
        const listener = vi.fn();
        const unsubscribe = store.subscribe(listener);

        store.set({ a: 3 });
        expect(listener).toHaveBeenCalledWith(store.state, ['a']);

        unsubscribe();
        store.set({ b: 4 });
        expect(listener).toHaveBeenCalledTimes(1);
    });

    it('không báo khi giá trị không đổi', () => {
        const store = createStore({ a: 1 });
        const listener = vi.fn();
        store.subscribe(listener);

        store.set({ a: 1 });

        expect(listener).not.toHaveBeenCalled();
    });

    it('update() nhận hàm tính thay đổi từ state hiện tại', () => {
        const store = createStore({ count: 1 });
        store.update((s) => ({ count: s.count + 1 }));
        expect(store.state.count).toBe(2);
    });
});
