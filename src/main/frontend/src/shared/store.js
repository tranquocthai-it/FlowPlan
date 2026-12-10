/**
 * Store nhỏ cho trạng thái giao diện (ARCH-11, ADR 0006). Một đối tượng `state` duy nhất; `set` gộp thay đổi và báo
 * cho người nghe các khóa vừa đổi. Phần render đọc thẳng `store.state`.
 *
 * @template {Record<string, unknown>} T
 * @param {T} initial
 */
export function createStore(initial) {
    const state = initial;
    /** @type {Set<(state: T, changed: string[]) => void>} */
    const listeners = new Set();

    /** @param {Partial<T>} patch */
    function set(patch) {
        const changed = Object.keys(patch).filter((key) => !Object.is(state[key], patch[key]));
        if (changed.length === 0) return;
        for (const key of changed) {
            state[key] = patch[key];
        }
        for (const listener of [...listeners]) {
            listener(state, changed);
        }
    }

    return {
        state,
        set,
        /** @param {(state: T) => Partial<T>} fn */
        update(fn) {
            set(fn(state));
        },
        /** @param {(state: T, changed: string[]) => void} listener */
        subscribe(listener) {
            listeners.add(listener);
            return () => listeners.delete(listener);
        },
    };
}
