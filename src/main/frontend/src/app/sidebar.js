import { upsertItem } from '../features/calendar/items.js';
import { api } from '../shared/api/client.js';
import {
    WEEKDAY_SHORT,
    addDays,
    addMonths,
    esc,
    formatDateStr,
    getStartOfWeek,
    parseDateStr,
} from '../shared/calendar-engine.js';
import { icon } from '../shared/ui/icons.js';
import { animateDropdownMenu, animateMiniCalendar } from '../shared/ui/motion.js';
import { showSnackbar } from '../shared/ui/snackbar.js';
import { els, focusRoom, isCompactViewport, motionState, state, store } from './context.js';
import { view } from './view.js';

/** Cột trái: lịch mini, danh sách bộ lịch, ảnh cá nhân, nút tạo nhanh. */
const CAL_SWATCHES = ['#0EA5E9', '#0D9488', '#7C3AED', '#F97316', '#E11D48', '#10B981', '#6366F1'];
let lastCalListScrollTop = 0;
let pendingCalScrollToEnd = false;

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

export async function savePersonalPhotoState(nextPhoto, nextCaption) {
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
            if (res) store.set({ currentUser: res });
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

export function renderSidebarPhotoWidget() {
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
export function renderSidebar() {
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
        view.syncDrawerScrim();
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
        view.all();
    });

    els.sidebar.querySelector('[data-testid="btn-create-task"]')?.addEventListener('click', () => {
        state.isCreateMenuOpen = false;
        if (isCompactViewport()) state.isSidebarOpen = false;
        state.modalInit = { kind: 'task', startDate: state.selectedDate, startTime: '09:00', endTime: '10:00' };
        view.all();
    });

    els.sidebar.querySelector('[data-testid="btn-open-magic"]').addEventListener('click', () => {
        if (isCompactViewport()) {
            state.isSidebarOpen = false;
            renderSidebar();
            view.syncDrawerScrim();
        }
        state.isMagicOpen = true;
        view.overlays();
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
            view.all();
        });
    });

    els.sidebar.querySelectorAll('[data-cal-id]').forEach((btn) => {
        btn.addEventListener('click', async () => {
            const calId = btn.dataset.calId;
            const updated = await api.toggleCalendarVisibility(calId);
            store.set({ calendars: upsertItem(state.calendars, updated) });
            view.all();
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
            store.set({ calendars: [...state.calendars, created] });
            state.isAddCalendarOpen = false;
            pendingCalScrollToEnd = true;
            showSnackbar(`Đã tạo bộ lịch "${created.name}"`);
            view.all();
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
            store.set({ calendars: upsertItem(state.calendars, updated) });
            state.managingCalId = null;
            showSnackbar(`Đã đổi màu bộ lịch "${updated.name}"`);
            view.all();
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
            store.set({ calendars: calendars || [] });
            store.set({ items: items || [] });
            showSnackbar(`Đã xóa bộ lịch "${target?.name || calId}"`);
            view.all();
        });
    });

    els.sidebar.querySelector('[data-testid="btn-sidebar-focus-room"]').addEventListener('click', (e) => {
        const trigger = e.currentTarget;
        if (isCompactViewport()) {
            state.isSidebarOpen = false;
            renderSidebar();
            view.syncDrawerScrim();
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
