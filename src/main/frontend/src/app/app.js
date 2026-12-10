import { renderInsightsDrawer } from '../features/assistant/insights-drawer.js';
import { renderMagicModal } from '../features/assistant/quick-add.js';
import { renderAuthScreen } from '../features/auth/auth-screen.js';
import { renderEventModal } from '../features/calendar/event-modal.js';
import { renderDetailPopover } from '../features/calendar/event-popover.js';
import { animateTimeGridDensity, renderTimeGridView, updateLiveNowLineInDom } from '../features/calendar/time-grid.js';
import {
    renderMonthView,
    renderScheduleAgendaView,
    renderSearchResultsView,
    renderTasksBoardView,
    renderYearView,
} from '../features/calendar/views.js';
import { removeItem, upsertItem } from '../features/calendar/items.js';
import { api } from '../shared/api/client.js';
import { expandItemsInRange, getLiveClockState, parseTimeToMinutes } from '../shared/calendar-engine.js';
import { icon } from '../shared/ui/icons.js';
import { animateThemeSwitch, animateWorkspaceSwitch, mountSlidingPill } from '../shared/ui/motion.js';
import { showSnackbar } from '../shared/ui/snackbar.js';
import { els, focusRoom, isCompactViewport, motionState, state, store } from './context.js';
import { renderHeader } from './header.js';
import { applyTheme, switchCalendarView } from './navigation.js';
import { renderSidebar } from './sidebar.js';
import { registerView } from './view.js';

/**
 * Khung ứng dụng (ARCH-11): vẽ vùng làm việc, lớp phủ, ngăn Trợ lý; phím tắt; đồng hồ và nhắc hẹn; tải dữ liệu,
 * đăng nhập và khởi động. Sidebar, header ở module riêng; tính năng ở `features/`, phần dùng chung ở `shared/`.
 */
const firedReminders = new Set();

/* ---------- RENDER WORKSPACE ---------- */
function renderWorkspace() {
    const commonHandlers = {
        onSelectDate: (d) => {
            if (d !== state.selectedDate) {
                motionState.pendingNavDir = d > state.selectedDate ? 1 : -1;
            }
            state.selectedDate = d;
            renderAll();
        },
        onSelectDateAndDayView: (d) => {
            motionState.pendingNavDir = 0;
            state.selectedDate = d;
            state.viewMode = 'day';
            state.appMode = 'calendar';
            renderAll();
        },
        onSelectOccurrence: (occ) => {
            state.activePopover = occ;
            renderOverlays();
        },
        onQuickCreateSlot: (dateStr, startTime, endTime) => {
            state.modalInit = { kind: 'event', startDate: dateStr, endDate: dateStr, startTime, endTime };
            renderOverlays();
        },
        onMoveOrResizeItem: async (itemId, newStartDate, newStartTime, newEndTime, originDate = null) => {
            await api.moveOrResizeItem(itemId, newStartDate, newStartTime, newEndTime, originDate);
            store.set({ items: await api.listItems() });
            state.lastLandedSlot = {
                itemId,
                dateStr: newStartDate,
                startTime: newStartTime,
                endTime: newEndTime,
            };
            showSnackbar(`Đã cập nhật lịch sang ${newStartTime} – ${newEndTime}`);
            renderAll();
            state.lastLandedSlot = null;
        },
        onToggleTaskComplete: async (itemId, occDate) => {
            const updated = await api.toggleTaskComplete(itemId, occDate);
            store.set({ items: upsertItem(state.items, updated) });
            renderAll();
        },
        onQuickAddTask: async (title) => {
            const created = await api.createItem({
                kind: 'task',
                title,
                calendarId: 'cal-tasks',
                allDay: false,
                startDate: state.selectedDate,
                endDate: state.selectedDate,
                startTime: '10:00',
                endTime: '11:00',
                recurrence: 'none',
                location: '',
                videoLink: '',
                guests: [],
                reminders: [15],
                availability: 'busy',
                visibility: 'default',
                description: '',
                completed: false,
            });
            store.set({ items: upsertItem(state.items, created) });
            showSnackbar('Đã thêm việc cần làm');
            renderAll();
        },
        onEditItem: (it) => {
            state.modalInit = { editingItem: it, startDate: it.startDate };
            renderOverlays();
        },
        onDeleteItem: handleDeleteItem,
        onToggleEarlyHours: () => {
            store.set({ showEarlyHours: !state.showEarlyHours });
            renderWorkspace();
        },
        onChangeGridDensity: (density) => {
            if (density === state.gridDensity) return;
            store.set({ gridDensity: density });
            if (!animateTimeGridDensity(els.workspace, state, density)) {
                renderWorkspace();
            }
        },
    };

    let activeViewKey = state.viewMode;
    if (state.isSearchOpen && state.searchQuery.trim()) {
        activeViewKey = 'search';
        renderSearchResultsView(els.workspace, state, commonHandlers);
    } else if (state.appMode === 'tasks') {
        activeViewKey = 'tasks';
        renderTasksBoardView(els.workspace, state, commonHandlers);
    } else if (state.viewMode === 'day' || state.viewMode === 'week') {
        renderTimeGridView(els.workspace, state, commonHandlers);
    } else if (state.viewMode === 'month') {
        renderMonthView(els.workspace, state, commonHandlers);
    } else if (state.viewMode === 'year') {
        renderYearView(els.workspace, state, commonHandlers);
    } else {
        renderScheduleAgendaView(els.workspace, state, commonHandlers);
    }

    const viewSignature = `${activeViewKey}__${state.selectedDate}`;
    if (motionState.initialized && viewSignature !== motionState.prevViewSignature) {
        animateWorkspaceSwitch(els.workspace, {
            direction: motionState.pendingNavDir,
            viewKey: activeViewKey,
        });
    }
    motionState.prevViewSignature = viewSignature;
    motionState.pendingNavDir = 0;
}

/* ---------- RENDER OVERLAYS & INSIGHTS ---------- */
function renderOverlays() {
    renderDetailPopover(els.popoverRoot, state, {
        onClosePopover: () => {
            state.activePopover = null;
            renderOverlays();
        },
        onEditFromPopover: (occ) => {
            state.activePopover = null;
            state.modalInit = { editingItem: occ.item, startDate: occ.occurrenceStartDate };
            renderOverlays();
        },
        onDuplicateFromPopover: async (occ) => {
            const clone = await api.duplicateItem(occ.item.id, occ.occurrenceStartDate, occ.occurrenceEndDate);
            store.set({ items: upsertItem(state.items, clone) });
            state.activePopover = null;
            showSnackbar('Đã nhân bản sự kiện');
            renderAll();
        },
        onDeleteItem: handleDeleteItem,
        onDeleteSingleOccurrence: async (occ) => {
            const target = state.items.find((i) => i.id === occ.item.id);
            if (!target) return;
            const day = occ.occurrenceStartDate;
            const updated = await api.excludeOccurrence(target.id, day);
            store.set({ items: upsertItem(state.items, updated) });
            state.activePopover = null;
            renderAll();
            showSnackbar(`Đã xóa buổi ngày ${occ.occurrenceStartDate}`, async () => {
                const restored = await api.restoreOccurrence(target.id, day);
                store.set({ items: upsertItem(state.items, restored) });
                renderAll();
            });
        },
        onFocusFromPopover: (occ, triggerEl) => {
            const originRect = triggerEl?.getBoundingClientRect?.() || null;
            state.activePopover = null;
            renderOverlays();
            focusRoom.open(occ.item, originRect);
        },
    });

    renderEventModal(els.modalRoot, state, {
        onCloseModal: () => {
            state.modalInit = null;
            renderOverlays();
        },
        onSaveModal: async (payload, isEdit) => {
            const saved = isEdit ? await api.updateItem(payload.id, payload) : await api.createItem(payload);
            store.set({ items: upsertItem(state.items, saved) });
            state.modalInit = null;
            showSnackbar(isEdit ? 'Đã lưu thay đổi sự kiện' : 'Đã lưu sự kiện');
            renderAll();
        },
        onDeleteItem: handleDeleteItem,
    });

    renderMagicModal(els.magicRoot, state, {
        onCloseMagic: () => {
            state.isMagicOpen = false;
            renderOverlays();
        },
        onCreateMagicItem: async (payload) => {
            const created = await api.createItem(payload);
            store.set({ items: upsertItem(state.items, created) });
            state.selectedDate = created.startDate;
            state.appMode = 'calendar';
            state.isMagicOpen = false;
            showSnackbar(`Đã xếp nhanh "${created.title}"`);
            renderAll();
        },
    });
}

function renderInsights() {
    renderInsightsDrawer(els.insightsDrawer, state, {
        onCloseInsights: () => {
            state.isInsightsOpen = false;
            renderHeader();
            renderInsights();
            syncDrawerScrim();
        },
        onChangeInsightsTab: (tab) => {
            state.insightsTab = tab;
            renderInsights();
        },
        onChangeSlotFilter: (dur, period) => {
            state.slotDuration = dur;
            state.slotPeriod = period;
            renderInsights();
        },
        onBookFreeSlot: (dateStr, startTime, endTime) => {
            if (isCompactViewport()) {
                state.isInsightsOpen = false;
                renderHeader();
                renderInsights();
                syncDrawerScrim();
            }
            state.selectedDate = dateStr;
            state.modalInit = { kind: 'event', startDate: dateStr, endDate: dateStr, startTime, endTime };
            renderOverlays();
        },
        onAutoResolveConflict: async (itemId, dateStr, startTime, endTime) => {
            const updated = await api.resolveConflict(itemId, dateStr, startTime, endTime);
            store.set({ items: upsertItem(state.items, updated) });
            state.lastLandedSlot = {
                itemId: updated.id,
                dateStr,
                startTime,
                endTime,
            };
            showSnackbar(`Đã cập nhật lịch sang ${startTime} – ${endTime}`);
            renderAll();
            state.lastLandedSlot = null;
        },
    });
}

async function handleDeleteItem(itemId) {
    const deleted = state.items.find((i) => i.id === itemId);
    state.activePopover = null;
    await api.deleteItem(itemId);
    store.set({ items: removeItem(state.items, itemId) });
    renderAll();

    if (deleted) {
        showSnackbar('Đã xóa sự kiện', async () => {
            const restored = await api.createItem(deleted);
            store.set({ items: upsertItem(state.items, restored) });
            renderAll();
        });
    }
}

function syncDrawerScrim() {
    if (!els.drawerScrim) return;
    const active = isCompactViewport() && (state.isSidebarOpen || state.isInsightsOpen);
    els.drawerScrim.classList.toggle('is-visible', active);
}

if (els.drawerScrim) {
    els.drawerScrim.addEventListener('click', () => {
        state.isSidebarOpen = false;
        state.isInsightsOpen = false;
        renderSidebar();
        renderHeader();
        renderInsights();
        syncDrawerScrim();
    });
}

if (els.mobileFab) {
    els.mobileFab.innerHTML = icon('plus', 22);
    els.mobileFab.addEventListener('click', () => {
        state.modalInit = { kind: 'event', startDate: state.selectedDate, startTime: '09:00', endTime: '10:00' };
        renderOverlays();
    });
}

let resizeRaf = 0;
window.addEventListener('resize', () => {
    cancelAnimationFrame(resizeRaf);
    resizeRaf = requestAnimationFrame(() => {
        syncDrawerScrim();
        mountSlidingPill('header-views', els.header.querySelector('.view-switcher'));
        mountSlidingPill(
            'grid-density',
            els.workspace.querySelector('.density-group'),
            'button.active',
            'pill-compact',
        );
    });
});

function renderAll() {
    renderSidebar();
    renderHeader();
    renderWorkspace();
    renderOverlays();
    renderInsights();
    syncDrawerScrim();
    motionState.initialized = true;
}

/* ---------- PHÍM TẮT TOÀN CỤC ---------- */
window.addEventListener('keydown', (e) => {
    if (state.authRequired && !state.currentUser) return;
    const tag = (e.target?.tagName || '').toLowerCase();
    const isTyping = tag === 'input' || tag === 'textarea' || tag === 'select';

    if (e.key === 'Escape') {
        state.modalInit = null;
        state.activePopover = null;
        state.isMagicOpen = false;
        state.isCreateMenuOpen = false;
        state.isUserMenuOpen = false;
        if (state.isSearchOpen) {
            state.isSearchOpen = false;
            state.searchQuery = '';
        }
        if (focusRoom.isOpen) focusRoom.close();
        renderAll();
        return;
    }

    if (isTyping || e.ctrlKey || e.metaKey || e.altKey) return;

    const k = e.key.toLowerCase();
    if (k === 'q') {
        e.preventDefault();
        state.isMagicOpen = true;
        renderOverlays();
    } else if (e.key === '/') {
        e.preventDefault();
        state.isSearchOpen = true;
        renderHeader();
    } else if (k === 't') {
        state.selectedDate = state.todayStr;
        motionState.pendingMiniPickedDate = state.todayStr;
        renderAll();
    } else if (k === 'd') {
        switchCalendarView('day');
    } else if (k === 'w') {
        switchCalendarView('week');
    } else if (k === 'm') {
        switchCalendarView('month');
    } else if (k === 'y') {
        switchCalendarView('year');
    } else if (k === 'a') {
        switchCalendarView('schedule');
    } else if (k === 'c') {
        e.preventDefault();
        state.modalInit = { kind: 'event', startDate: state.selectedDate, startTime: '09:00', endTime: '10:00' };
        renderOverlays();
    }
});

document.addEventListener('click', () => {
    if (state.isCreateMenuOpen) {
        state.isCreateMenuOpen = false;
        renderSidebar();
    }
    if (state.isUserMenuOpen) {
        state.isUserMenuOpen = false;
        renderHeader();
    }
});

/* ---------- ĐỒNG HỒ THỜI GIAN THỰC & NHẮC HẸN TỰ ĐỘNG ---------- */
function checkUpcomingReminders(clock) {
    if (window.__FLOWPLAN_TEST_NOW__ || (state.authRequired && !state.currentUser)) return;
    const todayOccs = expandItemsInRange(state.items, state.calendars, clock.dateStr, clock.dateStr);
    const nowMin = Math.floor(clock.totalMinutes);

    for (const occ of todayOccs) {
        if (occ.isCompleted || occ.item.allDay) continue;
        const startMins = parseTimeToMinutes(occ.item.startTime, -1);
        if (startMins < 0) continue;
        const reminders = Array.isArray(occ.item.reminders) ? occ.item.reminders : [];
        for (const rem of reminders) {
            const triggerAt = startMins - Number(rem);
            const diff = nowMin - triggerAt;
            if (diff >= 0 && diff <= 1) {
                const key = `${occ.occurrenceKey}__${rem}`;
                if (firedReminders.has(key)) continue;
                firedReminders.add(key);
                const msg =
                    rem === 0
                        ? `Đến giờ: "${occ.item.title}" (${occ.item.startTime} – ${occ.item.endTime})`
                        : `Sắp diễn ra sau ${rem}p: "${occ.item.title}" (${occ.item.startTime} – ${occ.item.endTime})`;
                showSnackbar(msg);
                if ('Notification' in window && Notification.permission === 'granted') {
                    new Notification('FlowPlan Studio — Nhắc lịch', { body: msg });
                }
            }
        }
    }
}

function startLiveClockTicker() {
    setInterval(() => {
        const clock = getLiveClockState();
        if (clock.dateStr !== state.todayStr) {
            const wasFollowingToday = state.selectedDate === state.todayStr;
            state.todayStr = clock.dateStr;
            if (wasFollowingToday) {
                state.selectedDate = clock.dateStr;
                state.miniMonthDate = clock.dateStr;
            }
            renderAll();
        } else if (state.appMode === 'calendar' && (state.viewMode === 'day' || state.viewMode === 'week')) {
            updateLiveNowLineInDom(els.workspace, state);
        }
        checkUpcomingReminders(clock);
    }, 15000);
}

/* ---------- KHỞI TẠO ỨNG DỤNG & XÁC THỰC PHIÊN 1 LẦN ---------- */
let tickerStarted = false;

async function loadWorkspaceDataAndRender() {
    if (els.authRoot) els.authRoot.innerHTML = '';
    if (els.appShell) els.appShell.style.display = '';
    const [calendars, items] = await Promise.all([api.listCalendars(), api.listItems()]);
    store.set({ calendars: calendars || [] });
    store.set({ items: items || [] });
    renderAll();
    if (!tickerStarted) {
        tickerStarted = true;
        startLiveClockTicker();
    }
    checkUpcomingReminders(getLiveClockState());
}

function showLoginScreen() {
    store.set({ currentUser: null });
    state.isUserMenuOpen = false;
    state.activePopover = null;
    state.modalInit = null;
    state.isMagicOpen = false;
    state.isInsightsOpen = false;
    store.set({ calendars: [] });
    store.set({ items: [] });
    if (focusRoom.isOpen) focusRoom.close();
    if (els.appShell) els.appShell.style.display = 'none';
    if (!els.authRoot) return;

    renderAuthScreen(els.authRoot, {
        isDark: state.isDark,
        defaultBaseDate: state.todayStr,
        onToggleTheme: (triggerBtn) => {
            store.set({ isDark: !state.isDark });
            animateThemeSwitch(triggerBtn, () => applyTheme());
            return state.isDark;
        },
        onAuthSuccess: async (user, isRegister) => {
            store.set({ currentUser: user });
            await loadWorkspaceDataAndRender();
            showSnackbar(
                isRegister
                    ? `Chào mừng ${user.fullName}! Đã khởi tạo lịch cá nhân của bạn`
                    : `Xin chào trở lại, ${user.fullName}!`,
            );
        },
    });
}

// ARCH-09 / ARCH-11: server từ chối bản sửa dựa trên version cũ (409). Tải lại dữ liệu mới để lần sửa sau dựa trên
// bản đang lưu; hộp thoại đang mở vẫn giữ nguyên để người dùng đọc thông báo lỗi.
window.addEventListener('flowplan:conflict', async () => {
    try {
        const [calendars, items] = await Promise.all([api.listCalendars(), api.listItems()]);
        store.set({ calendars: calendars });
        store.set({ items: items });
        renderSidebar();
        renderWorkspace();
    } catch {
        // Lỗi mạng: lần thao tác sau sẽ báo lại
    }
});

window.addEventListener('flowplan:unauthorized', () => {
    if (state.authRequired) {
        showLoginScreen();
    }
});

async function bootstrap() {
    registerView({
        all: renderAll,
        header: renderHeader,
        sidebar: renderSidebar,
        workspace: renderWorkspace,
        overlays: renderOverlays,
        insights: renderInsights,
        syncDrawerScrim,
        showLoginScreen,
    });
    applyTheme();
    try {
        const authInfo = await api.getMe();
        state.authRequired = Boolean(authInfo?.authRequired);
        store.set({ currentUser: authInfo?.user || null });
    } catch {
        state.authRequired = false;
        store.set({ currentUser: null });
    }

    if (state.authRequired && !state.currentUser) {
        showLoginScreen();
    } else {
        await loadWorkspaceDataAndRender();
    }

    requestAnimationFrame(() => {
        document.documentElement.classList.add('ui-ready');
    });
}

export { bootstrap };
