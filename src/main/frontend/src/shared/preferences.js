/**
 * Lưu trữ tùy chọn giao diện người dùng (UI Preferences) trên localStorage.
 * Dữ liệu nghiệp vụ (Sự kiện, Việc cần làm, Bộ lịch) do Java Servlet Backend quản lý hoàn toàn.
 */

const STORAGE_KEY = 'flowplan_ui_preferences_v1';

const DEFAULTS = {
    isDark: false,
    isSidebarOpen: true,
    gridDensity: 'comfortable', // compact | comfortable | spacious
    showEarlyHours: false,
    focusSoundId: 'rain',
    focusVolume: 0.6,
    focusVideoEnabled: true,
};

export function loadPreferences() {
    try {
        const raw = window.localStorage.getItem(STORAGE_KEY);
        if (!raw) return { ...DEFAULTS };
        return { ...DEFAULTS, ...JSON.parse(raw) };
    } catch {
        return { ...DEFAULTS };
    }
}

export function savePreferences(patch) {
    const next = { ...loadPreferences(), ...patch };
    try {
        window.localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
    } catch {
        // Bỏ qua lỗi hạn mức bộ nhớ trình duyệt
    }
    return next;
}
