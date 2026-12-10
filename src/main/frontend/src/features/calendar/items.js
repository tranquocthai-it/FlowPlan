/**
 * Hàm thuần cập nhật danh sách sự kiện / bộ lịch sau khi server trả về (ARCH-11). Không sửa mảng cũ, để store
 * nhận ra thay đổi.
 */

/**
 * Thay bản có cùng `id`, chưa có thì đưa lên đầu.
 * @template {{ id: string }} T
 * @param {T[]} list
 * @param {T} saved
 * @returns {T[]}
 */
export function upsertItem(list, saved) {
    return list.some((it) => it.id === saved.id)
        ? list.map((it) => (it.id === saved.id ? saved : it))
        : [saved, ...list];
}

/**
 * @template {{ id: string }} T
 * @param {T[]} list
 * @param {string} id
 * @returns {T[]}
 */
export function removeItem(list, id) {
    return list.filter((it) => it.id !== id);
}
