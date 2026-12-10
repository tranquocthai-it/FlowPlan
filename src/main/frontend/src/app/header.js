import { getUserInitials } from '../features/auth/auth-screen.js';
import { api } from '../shared/api/client.js';
import { esc, formatHeaderPeriodTitle } from '../shared/calendar-engine.js';
import { savePreferences } from '../shared/preferences.js';
import { icon } from '../shared/ui/icons.js';
import {
    animateGhostExit,
    animateHeaderTitle,
    animateThemeSwitch,
    animateUserMenuCloseChevron,
    animateUserMenuEnter,
    capturePillState,
    mountSlidingPill,
    tweenFromTo,
} from '../shared/ui/motion.js';
import { showSnackbar } from '../shared/ui/snackbar.js';
import { els, focusRoom, isCompactViewport, motionState, state, store } from './context.js';
import { applyTheme, shiftPeriod, switchCalendarView } from './navigation.js';
import { view } from './view.js';

/** Thanh trên: điều hướng kỳ, chọn chế độ xem, tìm kiếm, chủ đề, menu tài khoản. */
/* ---------- RENDER HEADER ---------- */
export function renderHeader() {
    capturePillState('header-views', els.header.querySelector('.view-switcher'));

    if (motionState.wasUserMenuOpen && (!state.isUserMenuOpen || state.isSearchOpen)) {
        const prevUserMenu = els.header.querySelector('.user-dropdown-menu');
        if (prevUserMenu) {
            animateGhostExit(
                prevUserMenu,
                {
                    opacity: 0,
                    y: -8,
                    scale: 0.94,
                    zIndex: 95,
                    transformOrigin: window.innerWidth <= 640 ? 'top center' : 'top right',
                },
                0.17,
            );
        }
    }

    if (state.isSearchOpen) {
        const searchJustOpened = !motionState.wasSearchOpen;
        motionState.wasSearchOpen = true;
        motionState.wasUserMenuOpen = false;

        els.header.innerHTML = `
            <div class="search-bar-wrap">
                <span style="color:var(--sky-600);display:inline-flex">${icon('search', 16)}</span>
                <input type="text" data-testid="gcal-search-input" value="${esc(state.searchQuery)}"
                       placeholder="Tìm kiếm sự kiện theo tiêu đề, địa điểm, khách mời..." />
                <button type="button" id="btn-close-search" style="color:var(--text-muted);display:inline-flex">${icon('x', 16)}</button>
            </div>
        `;
        if (searchJustOpened && motionState.initialized) {
            tweenFromTo(
                els.header.querySelector('.search-bar-wrap'),
                { opacity: 0.2, scaleX: 0.96 },
                { opacity: 1, scaleX: 1 },
                { duration: 0.2, ease: 'expo.out' },
            );
        }
        const input = els.header.querySelector('[data-testid="gcal-search-input"]');
        input.focus();
        input.setSelectionRange(input.value.length, input.value.length);
        input.addEventListener('input', () => {
            state.searchQuery = input.value;
            view.workspace();
        });
        els.header.querySelector('#btn-close-search').addEventListener('click', () => {
            state.isSearchOpen = false;
            state.searchQuery = '';
            view.all();
        });
        return;
    }

    motionState.wasSearchOpen = false;

    const views = [
        { id: 'day', label: 'Ngày' },
        { id: 'week', label: 'Tuần' },
        { id: 'month', label: 'Tháng' },
        { id: 'year', label: 'Năm' },
        { id: 'schedule', label: 'Lịch biểu' },
    ];

    const periodTitleText = formatHeaderPeriodTitle(state.viewMode, state.selectedDate);

    els.header.innerHTML = `
        <div class="header-left">
            <button type="button" class="icon-btn" id="btn-toggle-sidebar" title="Đóng/mở thanh bên">${icon('panelLeft', 16)}</button>
            <div class="nav-cluster">
                <button type="button" id="btn-prev-period" title="Kỳ trước" style="display:inline-flex;align-items:center">${icon('chevronLeft', 14)}</button>
                <button type="button" id="btn-today">Hôm nay</button>
                <button type="button" id="btn-next-period" title="Kỳ sau" style="display:inline-flex;align-items:center">${icon('chevronRight', 14)}</button>
            </div>
            <div class="period-title">${esc(periodTitleText)}</div>
        </div>

        <div class="header-right">
            <div class="view-switcher">
                ${views
                    .map(
                        (v) => `
                    <button type="button" data-testid="view-opt-${v.id}" data-view="${v.id}"
                            class="${state.appMode === 'calendar' && state.viewMode === v.id ? 'active' : ''}">${v.label}</button>
                `,
                    )
                    .join('')}
            </div>

            <div class="header-actions">
                <button type="button" class="icon-btn ${state.appMode === 'tasks' ? 'active' : ''}" data-testid="switch-tasks-app" title="Bảng Việc cần làm">${icon('checkSquare', 16)}</button>
                <button type="button" class="icon-btn ${state.isInsightsOpen ? 'active' : ''}" data-testid="btn-toggle-insights" title="Trợ lý Quỹ Thời Gian (Time DNA)">${icon('pieChart', 16)}</button>
                <button type="button" class="icon-btn" id="btn-header-focus" title="Phòng Tập Trung Sâu 3D">${icon('headphones', 16)}</button>
                <button type="button" class="icon-btn" data-testid="btn-open-search" title="Tìm kiếm (/)">${icon('search', 16)}</button>
                <button type="button" class="icon-btn" id="btn-toggle-theme" title="Chuyển chế độ Sáng/Tối">${state.isDark ? icon('sun', 16) : icon('moon', 16)}</button>
                ${
                    state.currentUser
                        ? `
                    <div class="user-menu-anchor">
                        <button type="button" class="user-avatar-btn ${state.isUserMenuOpen ? 'is-open' : ''}" id="btn-user-menu" data-testid="btn-user-menu" aria-expanded="${state.isUserMenuOpen}" title="Tài khoản: ${esc(state.currentUser.fullName)}">
                            <span class="user-avatar-circle">${esc(getUserInitials(state.currentUser.fullName))}</span>
                            <span class="user-avatar-name">${esc(state.currentUser.fullName)}</span>
                            <span class="user-avatar-chevron">${icon('chevronDown', 13)}</span>
                        </button>
                        ${
                            state.isUserMenuOpen
                                ? `
                            <div class="user-dropdown-menu" data-testid="user-dropdown-menu">
                                <div class="user-dropdown-head">
                                    <div class="user-dropdown-avatar-wrap">
                                        <span class="user-avatar-circle">${esc(getUserInitials(state.currentUser.fullName))}</span>
                                        <span class="user-status-dot" aria-hidden="true"></span>
                                    </div>
                                    <div class="user-dropdown-meta">
                                        <div class="user-dropdown-fullname">${esc(state.currentUser.fullName)}</div>
                                        <div class="user-dropdown-email">${esc(state.currentUser.email)}</div>
                                    </div>
                                </div>
                                <div class="user-session-badge">
                                    <span class="user-session-label">
                                        ${icon('shieldCheck', 14)}
                                        <span>Lưu phiên tự động</span>
                                    </span>
                                    <span class="user-session-ttl">30 ngày</span>
                                </div>
                                <label class="user-tz-row" for="user-timezone-select">
                                    <span class="user-session-label">${icon('clock', 14)}<span>Múi giờ</span></span>
                                    <select id="user-timezone-select" class="user-tz-select" data-testid="user-timezone-select">
                                        ${timeZoneOptions(currentTimeZone()).join('')}
                                    </select>
                                </label>
                                <div class="user-dropdown-divider" aria-hidden="true"></div>
                                <button type="button" class="user-logout-all-btn" id="btn-logout-all" data-testid="btn-logout-all" title="Thu hồi phiên đăng nhập trên mọi thiết bị, kể cả máy này">
                                    ${icon('shieldCheck', 14)}
                                    <span>Đăng xuất mọi nơi</span>
                                </button>
                                <button type="button" class="user-logout-btn" id="btn-logout-account" data-testid="btn-logout-account">
                                    <span class="user-logout-main">
                                        ${icon('logOut', 15)}
                                        <span>Đăng xuất / Đổi tài khoản</span>
                                    </span>
                                    <span class="user-logout-arrow">${icon('chevronRight', 14)}</span>
                                </button>
                            </div>
                        `
                                : ''
                        }
                    </div>
                `
                        : ''
                }
            </div>
        </div>
    `;

    // Gắn con trượt FLIP mượt cho thanh 5 nút Ngày / Tuần / Tháng / Năm / Lịch biểu
    mountSlidingPill('header-views', els.header.querySelector('.view-switcher'));

    if (motionState.initialized) {
        const userBtn = els.header.querySelector('#btn-user-menu');
        const userMenu = els.header.querySelector('.user-dropdown-menu');
        if (!motionState.wasUserMenuOpen && state.isUserMenuOpen && userMenu) {
            animateUserMenuEnter(userMenu, userBtn);
        } else if (motionState.wasUserMenuOpen && !state.isUserMenuOpen && userBtn) {
            animateUserMenuCloseChevron(userBtn);
        }
    }
    motionState.wasUserMenuOpen = state.isUserMenuOpen;

    if (motionState.initialized && periodTitleText !== motionState.prevHeaderTitle) {
        animateHeaderTitle(els.header.querySelector('.period-title'), motionState.pendingNavDir);
    }
    motionState.prevHeaderTitle = periodTitleText;

    els.header.querySelector('#btn-toggle-sidebar').addEventListener('click', () => {
        state.isSidebarOpen = !state.isSidebarOpen;
        if (state.isSidebarOpen && isCompactViewport()) {
            state.isInsightsOpen = false;
            view.insights();
        }
        if (!isCompactViewport()) {
            savePreferences({ isSidebarOpen: state.isSidebarOpen });
        }
        view.sidebar();
        renderHeader();
        view.syncDrawerScrim();
    });
    els.header.querySelector('#btn-prev-period').addEventListener('click', () => shiftPeriod(-1));
    els.header.querySelector('#btn-next-period').addEventListener('click', () => shiftPeriod(1));
    els.header.querySelector('#btn-today').addEventListener('click', () => {
        if (state.selectedDate !== state.todayStr) {
            motionState.pendingNavDir = state.todayStr >= state.selectedDate ? 1 : -1;
        }
        if (state.miniMonthDate.slice(0, 7) !== state.todayStr.slice(0, 7)) {
            motionState.pendingMiniMonthDir = state.todayStr >= state.miniMonthDate ? 1 : -1;
        }
        motionState.pendingMiniPickedDate = state.todayStr;
        state.selectedDate = state.todayStr;
        state.miniMonthDate = state.todayStr;
        view.all();
    });

    els.header.querySelectorAll('[data-view]').forEach((btn) => {
        btn.addEventListener('click', () => switchCalendarView(btn.dataset.view));
    });

    els.header.querySelector('[data-testid="switch-tasks-app"]').addEventListener('click', () => {
        state.appMode = state.appMode === 'tasks' ? 'calendar' : 'tasks';
        view.all();
    });

    els.header.querySelector('[data-testid="btn-toggle-insights"]').addEventListener('click', () => {
        state.isInsightsOpen = !state.isInsightsOpen;
        if (state.isInsightsOpen && isCompactViewport()) {
            state.isSidebarOpen = false;
            view.sidebar();
        }
        renderHeader();
        view.insights();
        view.syncDrawerScrim();
    });

    els.header
        .querySelector('#btn-header-focus')
        .addEventListener('click', (e) => focusRoom.open(null, e.currentTarget));

    els.header.querySelector('[data-testid="btn-open-search"]').addEventListener('click', () => {
        state.isSearchOpen = true;
        state.isUserMenuOpen = false;
        renderHeader();
    });

    els.header.querySelector('#btn-toggle-theme').addEventListener('click', (e) => {
        const triggerBtn = e.currentTarget;
        store.set({ isDark: !state.isDark });
        animateThemeSwitch(triggerBtn, () => {
            applyTheme();
            renderHeader();
        });
    });

    els.header.querySelector('#btn-user-menu')?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (state.isCreateMenuOpen) {
            state.isCreateMenuOpen = false;
            view.sidebar();
        }
        state.isUserMenuOpen = !state.isUserMenuOpen;
        renderHeader();
    });

    els.header.querySelector('.user-dropdown-menu')?.addEventListener('click', (e) => {
        e.stopPropagation();
    });

    els.header.querySelector('#user-timezone-select')?.addEventListener('change', async (e) => {
        const timeZone = e.target.value;
        try {
            store.set({ currentUser: await api.updateProfile({ timeZone }) });
            showSnackbar(`Đã đổi múi giờ sang ${timeZone}`);
        } catch (err) {
            e.target.value = currentTimeZone();
            showSnackbar(err.message || 'Không đổi được múi giờ');
        }
    });

    els.header.querySelector('#btn-logout-all')?.addEventListener('click', async () => {
        motionState.wasUserMenuOpen = false;
        try {
            await api.logoutEverywhere();
        } catch (err) {
            showSnackbar(err.message || 'Không đăng xuất được');
            return;
        }
        view.showLoginScreen();
        showSnackbar('Đã đăng xuất trên mọi thiết bị');
    });

    els.header.querySelector('#btn-logout-account')?.addEventListener('click', async () => {
        motionState.wasUserMenuOpen = false;
        await api.logoutAccount();
        view.showLoginScreen();
        showSnackbar('Đã đăng xuất khỏi tài khoản');
    });
}

/** Múi giờ của tài khoản; chưa đặt thì theo trình duyệt (ARCH-08). */
function currentTimeZone() {
    return state.currentUser?.timeZone || Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
}

/** Danh sách múi giờ IANA cho ô chọn, luôn có múi giờ đang dùng (ARCH-11). */
function timeZoneOptions(selected) {
    let zones;
    try {
        zones = Intl.supportedValuesOf('timeZone');
    } catch {
        zones = [
            'Asia/Ho_Chi_Minh',
            'Asia/Bangkok',
            'Asia/Tokyo',
            'Europe/London',
            'Europe/Paris',
            'America/New_York',
            'UTC',
        ];
    }
    if (!zones.includes(selected)) zones = [selected, ...zones];
    return zones.map((z) => `<option value="${esc(z)}" ${z === selected ? 'selected' : ''}>${esc(z)}</option>`);
}
