/**
 * Các hàm vẽ lại của khung ứng dụng, do `app.js` đăng ký lúc khởi động (ARCH-11). Sidebar, header và các phần khác
 * gọi qua đây thay vì import ngược `app.js`, để không có vòng phụ thuộc giữa các module.
 */
const noop = () => {};

export const view = {
    all: noop,
    header: noop,
    sidebar: noop,
    workspace: noop,
    overlays: noop,
    insights: noop,
    syncDrawerScrim: noop,
    showLoginScreen: noop,
};

/** @param {Partial<typeof view>} renderers */
export function registerView(renderers) {
    Object.assign(view, renderers);
}
