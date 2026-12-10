import { api } from './api.js?v=20261210-3';
import { getUserInitials, renderAuthScreen } from './auth.js?v=20261210-3';
import {
    WEEKDAY_SHORT,
    addDays,
    addMonths,
    esc,
    expandItemsInRange,
    formatDateStr,
    formatHeaderPeriodTitle,
    getLiveClockState,
    getStartOfWeek,
    parseDateStr,
    parseTimeToMinutes,
} from './calendar-engine.js?v=20261207-1';
import { FocusRoomController } from './focus-room.js?v=20261207-1';
import { icon } from './icons.js?v=20261207-25';
import {
    renderDetailPopover,
    renderEventModal,
    renderInsightsDrawer,
    renderMagicModal,
} from './modals.js?v=20261210-3';
import {
    animateDropdownMenu,
    animateGhostExit,
    animateHeaderTitle,
    animateMiniCalendar,
    animateSnackbarEnter,
    animateThemeSwitch,
    animateUserMenuCloseChevron,
    animateUserMenuEnter,
    animateWorkspaceSwitch,
    capturePillState,
    mountSlidingPill,
    tweenFromTo,
} from './motion.js?v=20261207-22';
import { loadPreferences, savePreferences } from './preferences.js?v=20261207-1';
import { animateTimeGridDensity, renderTimeGridView, updateLiveNowLineInDom } from './time-grid.js?v=20261207-24';
import {
    renderMonthView,
    renderScheduleAgendaView,
    renderSearchResultsView,
    renderTasksBoardView,
    renderYearView,
} from './views.js?v=20261207-8';

const prefs = loadPreferences();
const initialClock = getLiveClockState();
const isCompactViewport = () => typeof window !== 'undefined' && window.innerWidth <= 1024;

const VIEW_ORDER = ['day', 'week', 'month', 'year', 'schedule'];
const CAL_SWATCHES = ['#0EA5E9', '#0D9488', '#7C3AED', '#F97316', '#E11D48', '#10B981', '#6366F1'];
const firedReminders = new Set();

const state = {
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
};

const motionState = {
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

const els = {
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

let snackTimer = null;
let lastCalListScrollTop = 0;
let pendingCalScrollToEnd = false;
const focusRoom = new FocusRoomController(els.focusRoot, () => {});

function showSnackbar(message, undoCallback = null) {
    if (snackTimer) clearTimeout(snackTimer);

    const lower = message.toLowerCase();
    let variant = 'success';
    let iconName = 'checkCircle';
    if (undoCallback || lower.includes('xóa')) {
        variant = 'trash';
        iconName = 'trash';
    } else if (lower.includes('xếp nhanh')) {
        variant = 'magic';
        iconName = 'sparkles';
    } else if (lower.includes('nhân bản')) {
        variant = 'info';
        iconName = 'copy';
    } else if (lower.includes('cập nhật lịch')) {
        variant = 'schedule';
        iconName = 'clock';
    }

    const formattedMsg = esc(message).replace(
        /\b(\d{2}:\d{2}\s*[–-]\s*\d{2}:\d{2})\b/g,
        '<span class="snackbar-time-chip tabular-nums">$1</span>',
    );

    const dismissToast = () => {
        if (snackTimer) {
            clearTimeout(snackTimer);
            snackTimer = null;
        }
        const cur = els.snackbarRoot.querySelector('.snackbar');
        if (cur) animateGhostExit(cur, { opacity: 0, y: 10, scale: 0.96, zIndex: 92 }, 0.16);
        els.snackbarRoot.innerHTML = '';
    };

    els.snackbarRoot.innerHTML = `
        <div class="snackbar-anchor">
            <div class="snackbar" data-testid="gcal-snackbar" data-variant="${variant}">
                <span class="snackbar-badge">${icon(iconName, 16)}</span>
                <span class="snackbar-message">${formattedMsg}</span>
                ${undoCallback ? `<button type="button" class="snackbar-undo-btn" id="btn-snackbar-undo">Hoàn tác</button>` : ''}
                <button type="button" class="snackbar-close-btn" id="btn-snackbar-close" aria-label="Đóng thông báo">${icon('x', 14)}</button>
                <span class="snackbar-progress" aria-hidden="true"></span>
            </div>
        </div>
    `;

    const snackEl = els.snackbarRoot.querySelector('.snackbar');
    animateSnackbarEnter(snackEl);

    if (undoCallback) {
        els.snackbarRoot.querySelector('#btn-snackbar-undo').addEventListener('click', async () => {
            if (snackTimer) clearTimeout(snackTimer);
            await undoCallback();
            els.snackbarRoot.innerHTML = '';
        });
    }
    els.snackbarRoot.querySelector('#btn-snackbar-close').addEventListener('click', dismissToast);

    snackTimer = setTimeout(dismissToast, 3800);
}

function applyTheme() {
    document.documentElement.classList.toggle('dark', state.isDark);
}

function switchCalendarView(nextView) {
    const prevIdx = VIEW_ORDER.indexOf(state.viewMode);
    const nextIdx = VIEW_ORDER.indexOf(nextView);
    if (state.appMode === 'calendar' && prevIdx !== -1 && nextIdx !== -1 && prevIdx !== nextIdx) {
        motionState.pendingNavDir = nextIdx > prevIdx ? 1 : -1;
    } else {
        motionState.pendingNavDir = 0;
    }
    state.appMode = 'calendar';
    state.viewMode = nextView;
    renderAll();
}

function shiftPeriod(dir) {
    const prevMiniMonth = state.miniMonthDate.slice(0, 7);
    motionState.pendingNavDir = dir;
    if (state.viewMode === 'day') state.selectedDate = addDays(state.selectedDate, dir);
    else if (state.viewMode === 'week') state.selectedDate = addDays(state.selectedDate, dir * 7);
    else if (state.viewMode === 'month' || state.viewMode === 'schedule')
        state.selectedDate = addMonths(state.selectedDate, dir);
    else if (state.viewMode === 'year') state.selectedDate = addMonths(state.selectedDate, dir * 12);
    state.miniMonthDate = state.selectedDate;
    if (state.miniMonthDate.slice(0, 7) !== prevMiniMonth) {
        motionState.pendingMiniMonthDir = dir;
    }
    renderAll();
}

function getPhotoStorageKeys() {
    const scope = state.currentUser?.id || 'guest';
    return {
        photoKey: `flowplan_personal_photo_${scope}`,
        captionKey: `flowplan_photo_caption_${scope}`,
    };
}

function getPersonalPhotoState() {
    const { photoKey, captionKey } = getPhotoStorageKeys();
    const photo = state.currentUser?.personalPhoto || localStorage.getItem(photoKey) || '';
    const caption = state.currentUser?.photoCaption ?? localStorage.getItem(captionKey) ?? '';
    return { photo, caption };
}

async function savePersonalPhotoState(nextPhoto, nextCaption) {
    const { photoKey, captionKey } = getPhotoStorageKeys();
    try {
        if (nextPhoto !== undefined) {
            if (nextPhoto) localStorage.setItem(photoKey, nextPhoto);
            else localStorage.removeItem(photoKey);
            if (state.currentUser) state.currentUser.personalPhoto = nextPhoto || null;
        }
        if (nextCaption !== undefined) {
            if (nextCaption) localStorage.setItem(captionKey, nextCaption);
            else localStorage.removeItem(captionKey);
            if (state.currentUser) state.currentUser.photoCaption = nextCaption || null;
        }
    } catch {
        // Bỏ qua nếu bộ nhớ cục bộ đầy
    }

    if (state.currentUser) {
        const patch = {};
        if (nextPhoto !== undefined) patch.personalPhoto = nextPhoto || '';
        if (nextCaption !== undefined) patch.photoCaption = nextCaption || '';
        try {
            const res = await api.updateProfile(patch);
            if (res) state.currentUser = res;
        } catch {
            // Vẫn giữ bản lưu cục bộ nếu đang chạy chế độ khách
        }
    }
}

function compressImageFile(file) {
    return new Promise((resolve, reject) => {
        if (!file || !file.type.startsWith('image/')) {
            reject(new Error('Vui lòng chọn tệp hình ảnh hợp lệ.'));
            return;
        }
        const reader = new FileReader();
        reader.onerror = () => reject(new Error('Không thể đọc tệp ảnh.'));
        reader.onload = () => {
            const img = new Image();
            img.onerror = () => reject(new Error('Định dạng ảnh không hỗ trợ.'));
            img.onload = () => {
                const maxSide = 680;
                let w = img.naturalWidth || img.width;
                let h = img.naturalHeight || img.height;
                if (w > maxSide || h > maxSide) {
                    const ratio = Math.min(maxSide / w, maxSide / h);
                    w = Math.max(1, Math.round(w * ratio));
                    h = Math.max(1, Math.round(h * ratio));
                }
                const canvas = document.createElement('canvas');
                canvas.width = w;
                canvas.height = h;
                const ctx = canvas.getContext('2d');
                ctx.drawImage(img, 0, 0, w, h);
                let dataUrl = canvas.toDataURL('image/webp', 0.85);
                if (!dataUrl.startsWith('data:image/webp')) {
                    dataUrl = canvas.toDataURL('image/jpeg', 0.85);
                }
                resolve(dataUrl);
            };
            img.src = String(reader.result);
        };
        reader.readAsDataURL(file);
    });
}

function renderSidebarPhotoWidget() {
    const slot = els.sidebarInner?.querySelector('#sidebar-photo-slot');
    if (!slot) return;

    const { photo, caption } = getPersonalPhotoState();

    if (!photo) {
        slot.innerHTML = `
            <div class="photo-frame-card is-empty" id="btn-pick-personal-photo" data-testid="sidebar-photo-frame" role="button" tabindex="0" title="Tải ảnh cá nhân lên góc làm việc">
                <span class="photo-empty-icon">${icon('image', 18)}</span>
                <span class="photo-empty-title">Thêm ảnh góc riêng</span>
                <span class="photo-empty-sub">Chạm hoặc kéo thả ảnh vào đây</span>
                <input type="file" id="input-personal-photo" accept="image/*" class="hidden" />
            </div>
        `;
    } else {
        slot.innerHTML = `
            <div class="photo-frame-card is-filled" data-testid="sidebar-photo-frame">
                <img src="${esc(photo)}" alt="Ảnh góc cá nhân" class="photo-frame-img" />
                <div class="photo-frame-actions">
                    <button type="button" class="photo-icon-btn" id="btn-change-personal-photo" title="Đổi ảnh khác">
                        ${icon('camera', 13)}
                    </button>
                    <button type="button" class="photo-icon-btn danger" id="btn-remove-personal-photo" title="Gỡ ảnh">
                        ${icon('x', 13)}
                    </button>
                </div>
                <div class="photo-caption-bar">
                    <input type="text" id="input-photo-caption" class="photo-caption-input"
                           value="${esc(caption)}" maxlength="80" placeholder="Viết câu truyền cảm hứng..." />
                </div>
                <input type="file" id="input-personal-photo" accept="image/*" class="hidden" />
            </div>
        `;
    }

    const cardEl = slot.querySelector('.photo-frame-card');
    const fileInput = slot.querySelector('#input-personal-photo');

    const handleChosenFile = async (file) => {
        if (!file) return;
        try {
            const compressed = await compressImageFile(file);
            await savePersonalPhotoState(compressed, undefined);
            renderSidebarPhotoWidget();
            showSnackbar('Đã cập nhật ảnh góc cá nhân');
        } catch (err) {
            showSnackbar(err?.message || 'Không thể tải ảnh lên');
        }
    };

    slot.querySelector('#btn-pick-personal-photo')?.addEventListener('click', () => fileInput?.click());
    slot.querySelector('#btn-change-personal-photo')?.addEventListener('click', (e) => {
        e.stopPropagation();
        fileInput?.click();
    });
    slot.querySelector('#btn-remove-personal-photo')?.addEventListener('click', async (e) => {
        e.stopPropagation();
        await savePersonalPhotoState('', '');
        renderSidebarPhotoWidget();
        showSnackbar('Đã gỡ ảnh góc cá nhân');
    });

    fileInput?.addEventListener('change', () => {
        const f = fileInput.files?.[0];
        fileInput.value = '';
        if (f) handleChosenFile(f);
    });

    const captionInput = slot.querySelector('#input-photo-caption');
    captionInput?.addEventListener('change', () => {
        savePersonalPhotoState(undefined, captionInput.value.trim());
    });
    captionInput?.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            captionInput.blur();
        }
    });

    cardEl?.addEventListener('dragover', (e) => {
        e.preventDefault();
        cardEl.classList.add('drag-over');
    });
    cardEl?.addEventListener('dragleave', () => {
        cardEl.classList.remove('drag-over');
    });
    cardEl?.addEventListener('drop', (e) => {
        e.preventDefault();
        cardEl.classList.remove('drag-over');
        const f = e.dataTransfer?.files?.[0];
        if (f) handleChosenFile(f);
    });
}

/* ---------- RENDER SIDEBAR ---------- */
function renderSidebar() {
    els.sidebar.classList.remove('hidden');
    let sidebarInner = els.sidebar.querySelector('#sidebar-inner');
    if (!sidebarInner) {
        sidebarInner = document.createElement('div');
        sidebarInner.id = 'sidebar-inner';
        sidebarInner.className = 'sidebar-inner';
        els.sidebar.innerHTML = '';
        els.sidebar.appendChild(sidebarInner);
    }
    els.sidebarInner = sidebarInner;
    motionState.wasSidebarOpen = state.isSidebarOpen;

    if (!state.isSidebarOpen) {
        els.sidebar.classList.add('collapsed');
        return;
    }

    const dt = parseDateStr(state.miniMonthDate);
    const first = formatDateStr(new Date(dt.getFullYear(), dt.getMonth(), 1));
    const gridStart = getStartOfWeek(first);

    let daysHtml = '';
    for (let i = 0; i < 42; i++) {
        const dStr = addDays(gridStart, i);
        const dObj = parseDateStr(dStr);
        const inMonth = dObj.getMonth() === dt.getMonth();
        const isToday = dStr === state.todayStr;
        const isSelected = dStr === state.selectedDate;
        daysHtml += `
            <button type="button" class="mini-cal-day ${inMonth ? '' : 'other-month'} ${isToday ? 'today' : ''} ${isSelected ? 'selected' : ''}"
                    data-mini-date="${dStr}">${dObj.getDate()}</button>
        `;
    }

    els.sidebarInner.innerHTML = `
        <div class="sidebar-brand">
            <div class="brand-left">
                <div class="brand-icon">${icon('compass', 18)}</div>
                <div>
                    <div class="brand-title">FlowPlan</div>
                    <div class="brand-sub">Studio Lịch trình</div>
                </div>
            </div>
            <div style="display:inline-flex;align-items:center;gap:6px">
                <span class="tz-pill">GMT+7</span>
                <button type="button" class="icon-btn sidebar-close-mobile" id="btn-close-sidebar-mobile" title="Đóng thanh bên">${icon('x', 15)}</button>
            </div>
        </div>

        <div class="sidebar-actions">
            <button type="button" class="btn-primary-pill" data-testid="btn-gcal-create">${icon('plus', 15)}<span>Tạo mới</span>${icon('chevronDown', 13)}</button>
            <button type="button" class="btn-soft-pill" data-testid="btn-open-magic">${icon('sparkles', 14)}<span>Gõ nhanh</span></button>
            ${
                state.isCreateMenuOpen
                    ? `
                <div class="create-menu">
                    <button type="button" data-testid="btn-create-event">${icon('calendar', 15)}<span>Sự kiện lịch</span></button>
                    <button type="button" data-testid="btn-create-task">${icon('checkSquare', 15)}<span>Việc cần làm (Task)</span></button>
                </div>
            `
                    : ''
            }
        </div>

        <div class="sidebar-scroll">
            <div class="mini-cal">
                <div class="mini-cal-header">
                    <span class="mini-cal-title">Tháng ${dt.getMonth() + 1}, ${dt.getFullYear()}</span>
                    <div class="mini-cal-nav">
                        <button type="button" id="mini-prev">${icon('chevronLeft', 14)}</button>
                        <button type="button" id="mini-next">${icon('chevronRight', 14)}</button>
                    </div>
                </div>
                <div class="mini-cal-grid">
                    ${WEEKDAY_SHORT.map((w, idx) => `<div class="mini-cal-dow ${idx >= 5 ? 'weekend' : ''}">${w}</div>`).join('')}
                    ${daysHtml}
                </div>
            </div>

            <div class="cal-section">
                <div class="cal-section-header">
                    <span>BỘ LỊCH CỦA TÔI${state.calendars.length > 5 ? ` <em class="cal-count-pill tabular-nums">${state.calendars.length}</em>` : ''}</span>
                    <button type="button" class="cal-add-btn" data-testid="btn-add-calendar" title="Thêm bộ lịch mới">
                        ${icon('plus', 13)}
                    </button>
                </div>

                <div class="cal-list-shell" id="cal-list-shell">
                    <div class="cal-scroll-fade-top" aria-hidden="true"></div>
                    <div class="cal-list" id="sidebar-cal-list">
                        ${
                            state.isAddCalendarOpen
                                ? `
                            <form id="form-add-calendar" class="cal-inline-card">
                                <input type="text" id="input-new-cal-name" data-testid="input-new-cal-name"
                                       class="field-input" style="padding:6px 10px;font-size:12px" placeholder="Tên bộ lịch mới..." autofocus />
                                <div class="color-swatch-row" style="justify-content:space-between">
                                    ${CAL_SWATCHES.map(
                                        (hex) => `
                                        <button type="button" class="color-swatch-btn ${state.newCalColor === hex ? 'active' : ''}"
                                                data-new-cal-color="${hex}" style="background:${hex};width:18px;height:18px"></button>
                                    `,
                                    ).join('')}
                                </div>
                                <div style="display:flex;justify-content:flex-end;gap:6px">
                                    <button type="button" id="btn-cancel-add-cal" class="btn-cancel" style="padding:4px 10px;font-size:11.5px">Hủy</button>
                                    <button type="submit" data-testid="btn-submit-new-cal" class="btn-save" style="padding:4px 12px;font-size:11.5px">Tạo</button>
                                </div>
                            </form>
                        `
                                : ''
                        }

                        ${state.calendars
                            .map(
                                (c) => `
                            <div class="cal-item-group" data-cal-group="${esc(c.id)}">
                                <div class="cal-item-wrap">
                                    <button type="button" class="cal-row" data-testid="cal-toggle-${esc(c.id)}" data-cal-id="${esc(c.id)}">
                                        <span class="cal-toggle-pill ${c.visible ? 'active' : ''}"
                                              style="background:${c.visible ? esc(c.color) : 'var(--border-soft)'}"></span>
                                        <span class="cal-name">${esc(c.name)}</span>
                                    </button>
                                    <button type="button" class="cal-manage-btn ${state.managingCalId === c.id ? 'active' : ''}"
                                            data-cal-manage="${esc(c.id)}" title="Đổi màu hoặc xóa bộ lịch">
                                        ${icon('moreHorizontal', 14)}
                                    </button>
                                </div>
                                ${
                                    state.managingCalId === c.id
                                        ? `
                                    <div class="cal-inline-card">
                                        <div class="color-swatch-row" style="justify-content:space-between">
                                            ${CAL_SWATCHES.map(
                                                (hex) => `
                                                <button type="button" class="color-swatch-btn ${c.color.toLowerCase() === hex.toLowerCase() ? 'active' : ''}"
                                                        data-recolor-cal="${esc(c.id)}" data-recolor-hex="${hex}"
                                                        style="background:${hex};width:18px;height:18px" title="Đổi sang màu ${hex}"></button>
                                            `,
                                            ).join('')}
                                        </div>
                                        ${
                                            !c.isDefault
                                                ? `
                                            <button type="button" class="cal-delete-btn" data-delete-cal="${esc(c.id)}">
                                                ${icon('trash', 12)}<span>Xóa bộ lịch &ldquo;${esc(c.name)}&rdquo;</span>
                                            </button>
                                        `
                                                : `<div style="font-size:10.5px;color:var(--text-muted)">Bộ lịch mặc định của hệ thống</div>`
                                        }
                                    </div>
                                `
                                        : ''
                                }
                            </div>
                        `,
                            )
                            .join('')}
                    </div>

                    <div class="cal-scroll-cue-bottom" id="cal-scroll-cue-bottom">
                        <button type="button" class="cal-scroll-more-pill" id="btn-cal-scroll-more" data-testid="btn-cal-scroll-more">
                            <span id="cal-scroll-more-label">Còn thêm bên dưới</span>
                            ${icon('chevronDown', 12)}
                        </button>
                    </div>
                </div>
            </div>

            <div id="sidebar-photo-slot" class="photo-frame-slot"></div>
        </div>

        <div class="sidebar-footer">
            <button type="button" class="btn-focus-banner" data-testid="btn-sidebar-focus-room">
                <span class="btn-focus-icon">${icon('headphones', 15)}</span>
                <span class="btn-focus-text">
                    <span class="btn-focus-title">Phòng Tập Trung 3D</span>
                    <span class="btn-focus-sub">12 không gian âm thanh</span>
                </span>
                <span class="btn-focus-arrow">${icon('chevronRight', 14)}</span>
            </button>
        </div>
    `;

    if (els.sidebar.classList.contains('collapsed')) {
        void els.sidebar.offsetWidth;
        els.sidebar.classList.remove('collapsed');
    }

    // Chuyển động lịch mini 30 ngày & menu Tạo mới
    if (motionState.initialized) {
        animateMiniCalendar(els.sidebarInner, {
            monthDir: motionState.pendingMiniMonthDir,
            selectedDate: motionState.pendingMiniPickedDate,
        });
        if (!motionState.wasCreateMenuOpen && state.isCreateMenuOpen) {
            animateDropdownMenu(els.sidebarInner.querySelector('.create-menu'));
        }
    }
    motionState.pendingMiniMonthDir = 0;
    motionState.pendingMiniPickedDate = null;
    motionState.wasCreateMenuOpen = state.isCreateMenuOpen;

    els.sidebar.querySelector('#btn-close-sidebar-mobile')?.addEventListener('click', () => {
        state.isSidebarOpen = false;
        renderSidebar();
        syncDrawerScrim();
    });

    els.sidebar.querySelector('[data-testid="btn-gcal-create"]').addEventListener('click', (e) => {
        e.stopPropagation();
        state.isCreateMenuOpen = !state.isCreateMenuOpen;
        renderSidebar();
    });

    els.sidebar.querySelector('[data-testid="btn-create-event"]')?.addEventListener('click', () => {
        state.isCreateMenuOpen = false;
        if (isCompactViewport()) state.isSidebarOpen = false;
        state.modalInit = { kind: 'event', startDate: state.selectedDate, startTime: '09:00', endTime: '10:00' };
        renderAll();
    });

    els.sidebar.querySelector('[data-testid="btn-create-task"]')?.addEventListener('click', () => {
        state.isCreateMenuOpen = false;
        if (isCompactViewport()) state.isSidebarOpen = false;
        state.modalInit = { kind: 'task', startDate: state.selectedDate, startTime: '09:00', endTime: '10:00' };
        renderAll();
    });

    els.sidebar.querySelector('[data-testid="btn-open-magic"]').addEventListener('click', () => {
        if (isCompactViewport()) {
            state.isSidebarOpen = false;
            renderSidebar();
            syncDrawerScrim();
        }
        state.isMagicOpen = true;
        renderOverlays();
    });

    els.sidebar.querySelector('#mini-prev').addEventListener('click', () => {
        motionState.pendingMiniMonthDir = -1;
        state.miniMonthDate = addMonths(state.miniMonthDate, -1);
        renderSidebar();
    });
    els.sidebar.querySelector('#mini-next').addEventListener('click', () => {
        motionState.pendingMiniMonthDir = 1;
        state.miniMonthDate = addMonths(state.miniMonthDate, 1);
        renderSidebar();
    });

    els.sidebar.querySelectorAll('[data-mini-date]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const nextDate = btn.dataset.miniDate;
            if (nextDate !== state.selectedDate) {
                motionState.pendingNavDir = nextDate > state.selectedDate ? 1 : -1;
            }
            motionState.pendingMiniPickedDate = nextDate;
            state.selectedDate = nextDate;
            state.appMode = 'calendar';
            if (isCompactViewport()) state.isSidebarOpen = false;
            renderAll();
        });
    });

    els.sidebar.querySelectorAll('[data-cal-id]').forEach((btn) => {
        btn.addEventListener('click', async () => {
            const calId = btn.dataset.calId;
            const updated = await api.toggleCalendarVisibility(calId);
            state.calendars = state.calendars.map((c) => (c.id === updated.id ? updated : c));
            renderAll();
        });
    });

    // Thêm mới / Đổi màu / Xóa Bộ lịch (nối trực tiếp tới CalendarServlet)
    els.sidebar.querySelector('[data-testid="btn-add-calendar"]')?.addEventListener('click', (e) => {
        e.stopPropagation();
        state.isAddCalendarOpen = !state.isAddCalendarOpen;
        state.managingCalId = null;
        if (state.isAddCalendarOpen) {
            lastCalListScrollTop = 0;
        }
        renderSidebar();
    });

    els.sidebar.querySelectorAll('[data-new-cal-color]').forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const draftName = els.sidebar.querySelector('#input-new-cal-name')?.value || '';
            state.newCalColor = btn.dataset.newCalColor;
            renderSidebar();
            const inp = els.sidebar.querySelector('#input-new-cal-name');
            if (inp) {
                inp.value = draftName;
                inp.focus();
            }
        });
    });

    els.sidebar.querySelector('#btn-cancel-add-cal')?.addEventListener('click', (e) => {
        e.stopPropagation();
        state.isAddCalendarOpen = false;
        renderSidebar();
    });

    els.sidebar.querySelector('#form-add-calendar')?.addEventListener('submit', async (e) => {
        e.preventDefault();
        const nameInput = els.sidebar.querySelector('#input-new-cal-name');
        const name = nameInput?.value.trim() || '';
        if (!name) return;
        try {
            const created = await api.createCalendar(name, state.newCalColor);
            state.calendars = [...state.calendars, created];
            state.isAddCalendarOpen = false;
            pendingCalScrollToEnd = true;
            showSnackbar(`Đã tạo bộ lịch "${created.name}"`);
            renderAll();
        } catch (err) {
            showSnackbar(err.message || 'Không thể tạo bộ lịch');
        }
    });

    els.sidebar.querySelectorAll('[data-cal-manage]').forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const id = btn.dataset.calManage;
            state.managingCalId = state.managingCalId === id ? null : id;
            state.isAddCalendarOpen = false;
            renderSidebar();
            if (state.managingCalId) {
                const activeGroup = els.sidebar.querySelector(`[data-cal-group="${CSS.escape(state.managingCalId)}"]`);
                activeGroup?.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
            }
        });
    });

    els.sidebar.querySelectorAll('[data-recolor-cal]').forEach((btn) => {
        btn.addEventListener('click', async (e) => {
            e.stopPropagation();
            const calId = btn.dataset.recolorCal;
            const hex = btn.dataset.recolorHex;
            const updated = await api.updateCalendarColor(calId, hex);
            state.calendars = state.calendars.map((c) => (c.id === updated.id ? updated : c));
            state.managingCalId = null;
            showSnackbar(`Đã đổi màu bộ lịch "${updated.name}"`);
            renderAll();
        });
    });

    els.sidebar.querySelectorAll('[data-delete-cal]').forEach((btn) => {
        btn.addEventListener('click', async (e) => {
            e.stopPropagation();
            const calId = btn.dataset.deleteCal;
            const target = state.calendars.find((c) => c.id === calId);
            await api.deleteCalendar(calId);
            state.managingCalId = null;
            const [calendars, items] = await Promise.all([api.listCalendars(), api.listItems()]);
            state.calendars = calendars || [];
            state.items = items || [];
            showSnackbar(`Đã xóa bộ lịch "${target?.name || calId}"`);
            renderAll();
        });
    });

    els.sidebar.querySelector('[data-testid="btn-sidebar-focus-room"]').addEventListener('click', (e) => {
        const trigger = e.currentTarget;
        if (isCompactViewport()) {
            state.isSidebarOpen = false;
            renderSidebar();
            syncDrawerScrim();
        }
        focusRoom.open(null, trigger);
    });

    // Khôi phục vị trí cuộn & cập nhật chỉ báo cuộn thông minh cho Bộ lịch của tôi
    const calShell = els.sidebar.querySelector('#cal-list-shell');
    const calListEl = els.sidebar.querySelector('#sidebar-cal-list');
    const calMoreLabel = els.sidebar.querySelector('#cal-scroll-more-label');
    if (calShell && calListEl) {
        if (pendingCalScrollToEnd) {
            calListEl.scrollTop = calListEl.scrollHeight;
            lastCalListScrollTop = calListEl.scrollTop;
            pendingCalScrollToEnd = false;
        } else {
            calListEl.scrollTop = lastCalListScrollTop;
        }

        const syncCalScrollCues = () => {
            lastCalListScrollTop = calListEl.scrollTop;
            const hasAbove = calListEl.scrollTop > 3;
            const hasBelow = calListEl.scrollTop + calListEl.clientHeight < calListEl.scrollHeight - 3;
            calShell.classList.toggle('has-more-above', hasAbove);
            calShell.classList.toggle('has-more-below', hasBelow);

            if (hasBelow && calMoreLabel) {
                const listBottom = calListEl.getBoundingClientRect().bottom;
                let hiddenCount = 0;
                calListEl.querySelectorAll('.cal-item-group').forEach((grp) => {
                    const r = grp.getBoundingClientRect();
                    if (r.top >= listBottom - 10) {
                        hiddenCount++;
                    }
                });
                calMoreLabel.textContent = hiddenCount > 0 ? `Còn ${hiddenCount} bộ lịch` : 'Cuộn xem tiếp';
            }
        };

        syncCalScrollCues();
        requestAnimationFrame(syncCalScrollCues);
        calListEl.addEventListener('scroll', syncCalScrollCues, { passive: true });

        els.sidebar.querySelector('#btn-cal-scroll-more')?.addEventListener('click', (e) => {
            e.stopPropagation();
            calListEl.scrollBy({ top: 88, behavior: 'smooth' });
        });
    }

    renderSidebarPhotoWidget();
}

/* ---------- RENDER HEADER ---------- */
function renderHeader() {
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
            renderWorkspace();
        });
        els.header.querySelector('#btn-close-search').addEventListener('click', () => {
            state.isSearchOpen = false;
            state.searchQuery = '';
            renderAll();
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
            renderInsights();
        }
        if (!isCompactViewport()) {
            savePreferences({ isSidebarOpen: state.isSidebarOpen });
        }
        renderSidebar();
        renderHeader();
        syncDrawerScrim();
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
        renderAll();
    });

    els.header.querySelectorAll('[data-view]').forEach((btn) => {
        btn.addEventListener('click', () => switchCalendarView(btn.dataset.view));
    });

    els.header.querySelector('[data-testid="switch-tasks-app"]').addEventListener('click', () => {
        state.appMode = state.appMode === 'tasks' ? 'calendar' : 'tasks';
        renderAll();
    });

    els.header.querySelector('[data-testid="btn-toggle-insights"]').addEventListener('click', () => {
        state.isInsightsOpen = !state.isInsightsOpen;
        if (state.isInsightsOpen && isCompactViewport()) {
            state.isSidebarOpen = false;
            renderSidebar();
        }
        renderHeader();
        renderInsights();
        syncDrawerScrim();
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
        state.isDark = !state.isDark;
        savePreferences({ isDark: state.isDark });
        animateThemeSwitch(triggerBtn, () => {
            applyTheme();
            renderHeader();
        });
    });

    els.header.querySelector('#btn-user-menu')?.addEventListener('click', (e) => {
        e.stopPropagation();
        if (state.isCreateMenuOpen) {
            state.isCreateMenuOpen = false;
            renderSidebar();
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
            state.currentUser = await api.updateProfile({ timeZone });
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
        showLoginScreen();
        showSnackbar('Đã đăng xuất trên mọi thiết bị');
    });

    els.header.querySelector('#btn-logout-account')?.addEventListener('click', async () => {
        motionState.wasUserMenuOpen = false;
        await api.logoutAccount();
        showLoginScreen();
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
            state.items = await api.listItems();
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
            state.items = state.items.map((it) => (it.id === updated.id ? updated : it));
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
            state.items = [created, ...state.items];
            showSnackbar('Đã thêm việc cần làm');
            renderAll();
        },
        onEditItem: (it) => {
            state.modalInit = { editingItem: it, startDate: it.startDate };
            renderOverlays();
        },
        onDeleteItem: handleDeleteItem,
        onToggleEarlyHours: () => {
            state.showEarlyHours = !state.showEarlyHours;
            savePreferences({ showEarlyHours: state.showEarlyHours });
            renderWorkspace();
        },
        onChangeGridDensity: (density) => {
            if (density === state.gridDensity) return;
            state.gridDensity = density;
            savePreferences({ gridDensity: density });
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
            state.items = [clone, ...state.items];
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
            state.items = state.items.map((it) => (it.id === updated.id ? updated : it));
            state.activePopover = null;
            renderAll();
            showSnackbar(`Đã xóa buổi ngày ${occ.occurrenceStartDate}`, async () => {
                const restored = await api.restoreOccurrence(target.id, day);
                state.items = state.items.map((it) => (it.id === restored.id ? restored : it));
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
            state.items = isEdit ? state.items.map((it) => (it.id === saved.id ? saved : it)) : [saved, ...state.items];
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
            state.items = [created, ...state.items];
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
            state.items = state.items.map((it) => (it.id === updated.id ? updated : it));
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
    state.items = state.items.filter((i) => i.id !== itemId);
    renderAll();

    if (deleted) {
        showSnackbar('Đã xóa sự kiện', async () => {
            const restored = await api.createItem(deleted);
            state.items = [restored, ...state.items];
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
    state.calendars = calendars || [];
    state.items = items || [];
    renderAll();
    if (!tickerStarted) {
        tickerStarted = true;
        startLiveClockTicker();
    }
    checkUpcomingReminders(getLiveClockState());
}

function showLoginScreen() {
    state.currentUser = null;
    state.isUserMenuOpen = false;
    state.activePopover = null;
    state.modalInit = null;
    state.isMagicOpen = false;
    state.isInsightsOpen = false;
    state.calendars = [];
    state.items = [];
    if (focusRoom.isOpen) focusRoom.close();
    if (els.appShell) els.appShell.style.display = 'none';
    if (!els.authRoot) return;

    renderAuthScreen(els.authRoot, {
        isDark: state.isDark,
        defaultBaseDate: state.todayStr,
        onToggleTheme: (triggerBtn) => {
            state.isDark = !state.isDark;
            savePreferences({ isDark: state.isDark });
            animateThemeSwitch(triggerBtn, () => applyTheme());
            return state.isDark;
        },
        onAuthSuccess: async (user, isRegister) => {
            state.currentUser = user;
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
        state.calendars = calendars;
        state.items = items;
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
    applyTheme();
    try {
        const authInfo = await api.getMe();
        state.authRequired = Boolean(authInfo?.authRequired);
        state.currentUser = authInfo?.user || null;
    } catch {
        state.authRequired = false;
        state.currentUser = null;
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

bootstrap();
