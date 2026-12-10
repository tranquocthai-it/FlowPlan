import { FocusRoomController } from '../features/focus/focus-room.js';
import { getLiveClockState } from '../shared/calendar-engine.js';
import { loadPreferences, savePreferences } from '../shared/preferences.js';
import { createStore } from '../shared/store.js';

/**
 * Ngữ cảnh dùng chung của khung ứng dụng (ARCH-11): store trạng thái, trạng thái hiệu ứng, các phần tử gốc trong
 * `index.html` và Phòng Tập Trung.
 */
export const prefs = loadPreferences();
const initialClock = getLiveClockState();
export const isCompactViewport = () => typeof window !== 'undefined' && window.innerWidth <= 1024;

export const store = createStore({
    todayStr: initialClock.dateStr,
    selectedDate: initialClock.dateStr,
    miniMonthDate: initialClock.dateStr,
    viewMode: 'week', // day | week | month | year | schedule
    appMode: 'calendar', // calendar | tasks
    isSidebarOpen: isCompactViewport() ? false : prefs.isSidebarOpen,
    isDark: prefs.isDark,
    gridDensity: prefs.gridDensity,
    showEarlyHours: !window.__FLOWPLAN_TEST_NOW__ && initialClock.hours < 6 ? true : prefs.showEarlyHours,
    isCreateMenuOpen: false,
    isAddCalendarOpen: false,
    newCalColor: '#0EA5E9',
    managingCalId: null,
    isSearchOpen: false,
    searchQuery: '',
    isInsightsOpen: false,
    insightsTab: 'dna', // dna | slots
    slotDuration: 60,
    slotPeriod: 'all',
    isMagicOpen: false,
    activePopover: null,
    modalInit: null,
    lastLandedSlot: null, // { dateStr, startTime, endTime } sau khi kéo dời/giãn thẻ
    authRequired: false,
    currentUser: null,
    isUserMenuOpen: false,
    calendars: [],
    items: [],
});

/** Trạng thái toàn cục của giao diện; dữ liệu từ server (sự kiện, bộ lịch, người dùng) đổi qua `store.set`. */
export const state = store.state;

// Lưu cài đặt hiển thị khi đổi qua store (ARCH-11). Ô bên trái giữ cách lưu riêng vì màn hình nhỏ tự đóng nó.
store.subscribe((s, changed) => {
    const keys = changed.filter((k) => k === 'isDark' || k === 'gridDensity' || k === 'showEarlyHours');
    if (keys.length) savePreferences(Object.fromEntries(keys.map((k) => [k, s[k]])));
});

export const motionState = {
    initialized: false,
    prevViewSignature: '',
    prevHeaderTitle: '',
    pendingNavDir: 0,
    pendingMiniMonthDir: 0,
    pendingMiniPickedDate: null,
    wasSidebarOpen: prefs.isSidebarOpen,
    wasCreateMenuOpen: false,
    wasUserMenuOpen: false,
    wasSearchOpen: false,
};

export const els = {
    appShell: document.getElementById('app'),
    drawerScrim: document.getElementById('drawer-scrim'),
    mobileFab: document.getElementById('btn-mobile-fab'),
    sidebar: document.getElementById('sidebar'),
    sidebarInner: document.getElementById('sidebar-inner') || document.getElementById('sidebar'),
    header: document.getElementById('header'),
    workspace: document.getElementById('workspace'),
    insightsDrawer: document.getElementById('insights-drawer'),
    popoverRoot: document.getElementById('popover-root'),
    modalRoot: document.getElementById('modal-root'),
    magicRoot: document.getElementById('magic-root'),
    focusRoot: document.getElementById('focus-root'),
    snackbarRoot: document.getElementById('snackbar-root'),
    authRoot: document.getElementById('auth-root'),
};

export const focusRoom = new FocusRoomController(els.focusRoot, () => {});
