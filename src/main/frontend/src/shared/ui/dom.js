/**
 * Style động không qua thuộc tính style="..." (TECH-03).
 *
 * CSP của trang không cho 'unsafe-inline' ở style-src, nên trình duyệt bỏ qua style="..." trong HTML sinh từ JS.
 * Giá trị chỉ biết lúc chạy (màu bộ lịch, vị trí thẻ sự kiện) ghi tạm vào thuộc tính data-*, rồi được đặt qua CSSOM
 * (el.style.setProperty), là cách CSP cho phép. Style cố định thì viết thành class trong styles/.
 */

const MARKER = 'data-dyn';
const PREFIX = 'data-s-';

const escapeAttr = (value) =>
    String(value).replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

/**
 * Sinh thuộc tính cho một phần tử trong template: `<div ${dyn({ background: color, top: '12px' })}>`.
 * Mỗi thuộc tính CSS một giá trị, nên giá trị lạ không chèn được khai báo khác.
 * @param {Record<string, string | number | null | undefined>} styles
 */
export function dyn(styles) {
    const parts = [MARKER];
    for (const [prop, value] of Object.entries(styles)) {
        if (value === null || value === undefined || value === '') continue;
        parts.push(`${PREFIX}${prop.toLowerCase()}="${escapeAttr(value)}"`);
    }
    return parts.join(' ');
}

/** Đặt style đã ghi bằng {@link dyn} cho root và mọi phần tử con, rồi gỡ thuộc tính tạm. */
export function applyDynamicStyles(root) {
    if (!root) return;
    const targets = root.matches?.(`[${MARKER}]`) ? [root] : [];
    targets.push(...root.querySelectorAll(`[${MARKER}]`));
    for (const el of targets) {
        for (const attr of [...el.attributes]) {
            if (!attr.name.startsWith(PREFIX)) continue;
            el.style.setProperty(attr.name.slice(PREFIX.length), attr.value);
            el.removeAttribute(attr.name);
        }
        el.removeAttribute(MARKER);
    }
}

/** Gán HTML cho phần tử rồi áp style động ngay (trước khi code sau đo kích thước). */
export function setHtml(el, html) {
    el.innerHTML = html;
    applyDynamicStyles(el);
}

/** Như insertAdjacentHTML, kèm áp style động cho phần vừa chèn. */
export function insertHtml(el, position, html) {
    el.insertAdjacentHTML(position, html);
    applyDynamicStyles(position === 'beforebegin' || position === 'afterend' ? el.parentElement : el);
}
