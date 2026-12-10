import { api } from './api.js?v=20261210-3';
import { esc, formatHoursText, getLiveClockState, getRecurrenceLabel } from './calendar-engine.js?v=20261207-1';
import { icon } from './icons.js?v=20261207-1';
import {
    animateGhostExit,
    animateInsightsContent,
    animateOverlayEnter,
    capturePillState,
    mountSlidingPill,
    prefersReducedMotion,
    tweenFromTo,
} from './motion.js?v=20261207-22';

let activeFpSelect = null;
let fpGlobalBound = false;

function getSelectPortal() {
    let portal = document.getElementById('fp-select-portal');
    if (!portal) {
        portal = document.createElement('div');
        portal.id = 'fp-select-portal';
        portal.className = 'fp-select-portal';
        document.body.appendChild(portal);
    }
    return portal;
}

export function closeActiveCustomSelect(animate = true) {
    if (activeFpSelect) {
        activeFpSelect.close(animate);
    }
}

function ensureCustomSelectGlobals() {
    if (fpGlobalBound || typeof window === 'undefined') return;
    fpGlobalBound = true;

    document.addEventListener('pointerdown', (e) => {
        if (!activeFpSelect) return;
        if (activeFpSelect.wrapper.contains(e.target) || activeFpSelect.menuEl.contains(e.target)) {
            return;
        }
        activeFpSelect.close(true);
    });

    window.addEventListener(
        'keydown',
        (e) => {
            if (!activeFpSelect) return;
            if (e.key === 'Escape') {
                e.preventDefault();
                e.stopPropagation();
                const btn = activeFpSelect.triggerBtn;
                activeFpSelect.close(true);
                btn?.focus();
                return;
            }
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                e.preventDefault();
                activeFpSelect.moveFocus(e.key === 'ArrowDown' ? 1 : -1);
                return;
            }
            if (e.key === 'Enter' || e.key === ' ') {
                if (document.activeElement && activeFpSelect.menuEl.contains(document.activeElement)) {
                    e.preventDefault();
                    document.activeElement.click();
                }
            }
        },
        true,
    );

    window.addEventListener('resize', () => closeActiveCustomSelect(false));
    document.addEventListener(
        'scroll',
        (e) => {
            if (activeFpSelect && !activeFpSelect.menuEl.contains(e.target)) {
                closeActiveCustomSelect(false);
            }
        },
        true,
    );
}

function upgradeCustomSelects(container) {
    if (!container) return;
    ensureCustomSelectGlobals();

    container.querySelectorAll('select.field-select').forEach((selectEl) => {
        if (selectEl.closest('.fp-select')) return;

        const wrapper = document.createElement('div');
        wrapper.className = 'fp-select';
        if (selectEl.style.flex) {
            wrapper.style.flex = selectEl.style.flex;
            selectEl.style.flex = '';
        }
        if (selectEl.style.width) {
            wrapper.style.width = selectEl.style.width;
            selectEl.style.width = '';
        }

        selectEl.parentNode.insertBefore(wrapper, selectEl);
        wrapper.appendChild(selectEl);
        selectEl.classList.add('fp-select-native');
        selectEl.tabIndex = -1;

        const triggerBtn = document.createElement('button');
        triggerBtn.type = 'button';
        triggerBtn.className = 'fp-select-trigger';
        triggerBtn.setAttribute('aria-haspopup', 'listbox');
        triggerBtn.setAttribute('aria-expanded', 'false');
        wrapper.appendChild(triggerBtn);

        const leadIcon = selectEl.dataset.fpIcon || '';

        const syncTriggerUI = () => {
            const opt = selectEl.options[selectEl.selectedIndex] || selectEl.options[0];
            const label = opt ? opt.textContent.trim() : '';
            const dotColor = opt?.dataset?.dot || '';
            const leadHtml = dotColor
                ? `<span class="fp-select-dot" style="background:${esc(dotColor)}"></span>`
                : leadIcon
                  ? `<span class="fp-select-lead-icon">${icon(leadIcon, 13)}</span>`
                  : '';

            triggerBtn.innerHTML = `
                ${leadHtml}
                <span class="fp-select-label">${esc(label)}</span>
                <span class="fp-select-chevron">${icon('chevronDown', 14)}</span>
            `;
        };

        syncTriggerUI();
        selectEl.addEventListener('change', syncTriggerUI);

        const openMenu = () => {
            if (activeFpSelect?.wrapper === wrapper) {
                activeFpSelect.close(true);
                return;
            }
            closeActiveCustomSelect(false);

            const portal = getSelectPortal();
            const menuEl = document.createElement('div');
            menuEl.className = 'fp-select-menu';
            menuEl.setAttribute('role', 'listbox');

            const optionsArr = Array.from(selectEl.options);
            menuEl.innerHTML = optionsArr
                .map((opt, idx) => {
                    const isSelected = idx === selectEl.selectedIndex;
                    const dotColor = opt.dataset.dot || '';
                    return `
                    <button type="button"
                            role="option"
                            class="fp-select-option ${isSelected ? 'is-selected' : ''}"
                            data-opt-idx="${idx}"
                            aria-selected="${isSelected}">
                        ${dotColor ? `<span class="fp-select-dot" style="background:${esc(dotColor)}"></span>` : ''}
                        <span class="fp-select-opt-text">${esc(opt.textContent.trim())}</span>
                        <span class="fp-select-check">${isSelected ? icon('check', 14) : ''}</span>
                    </button>
                `;
                })
                .join('');

            portal.appendChild(menuEl);
            wrapper.classList.add('is-open');
            triggerBtn.setAttribute('aria-expanded', 'true');

            const rect = triggerBtn.getBoundingClientRect();
            const minW = Math.max(rect.width, Number(selectEl.dataset.fpMinWidth || 184));
            menuEl.style.minWidth = `${Math.round(minW)}px`;
            menuEl.style.maxWidth = `${Math.min(340, window.innerWidth - 24)}px`;

            const menuRect = menuEl.getBoundingClientRect();
            const spaceBelow = window.innerHeight - rect.bottom;
            const openUpward = spaceBelow < menuRect.height + 14 && rect.top > menuRect.height + 14;

            let left = rect.left;
            if (left + menuRect.width > window.innerWidth - 12) {
                left = Math.max(12, rect.right - menuRect.width);
            }
            const top = openUpward
                ? Math.max(12, rect.top - menuRect.height - 6)
                : Math.min(window.innerHeight - menuRect.height - 12, rect.bottom + 6);

            menuEl.style.left = `${Math.round(left)}px`;
            menuEl.style.top = `${Math.round(top)}px`;
            menuEl.style.transformOrigin = openUpward ? 'bottom center' : 'top center';

            const selectedBtn = menuEl.querySelector('.fp-select-option.is-selected');
            if (selectedBtn) {
                selectedBtn.scrollIntoView({ block: 'nearest' });
            }

            if (!prefersReducedMotion() && typeof menuEl.animate === 'function') {
                menuEl.animate(
                    [
                        { opacity: 0, transform: `translateY(${openUpward ? 6 : -6}px) scale(0.95)` },
                        { opacity: 1, transform: 'translateY(0) scale(1)' },
                    ],
                    { duration: 185, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' },
                );
            }

            let focusIdx = Math.max(0, selectEl.selectedIndex);
            const optBtns = Array.from(menuEl.querySelectorAll('.fp-select-option'));

            const close = (animate = true) => {
                if (!activeFpSelect || activeFpSelect.menuEl !== menuEl) return;
                activeFpSelect = null;
                wrapper.classList.remove('is-open');
                triggerBtn.setAttribute('aria-expanded', 'false');

                if (animate && !prefersReducedMotion() && typeof menuEl.animate === 'function') {
                    menuEl.style.pointerEvents = 'none';
                    const anim = menuEl.animate(
                        [
                            { opacity: 1, transform: 'translateY(0) scale(1)' },
                            { opacity: 0, transform: `translateY(${openUpward ? 4 : -4}px) scale(0.96)` },
                        ],
                        { duration: 135, easing: 'cubic-bezier(0.4, 0, 0.2, 1)', fill: 'forwards' },
                    );
                    anim.onfinish = () => menuEl.remove();
                } else {
                    menuEl.remove();
                }
            };

            const moveFocus = (delta) => {
                if (optBtns.length === 0) return;
                focusIdx = (focusIdx + delta + optBtns.length) % optBtns.length;
                optBtns.forEach((b, i) => b.classList.toggle('is-focused', i === focusIdx));
                optBtns[focusIdx].focus();
                optBtns[focusIdx].scrollIntoView({ block: 'nearest' });
            };

            menuEl.addEventListener('click', (e) => {
                const btn = e.target.closest('[data-opt-idx]');
                if (!btn) return;
                e.stopPropagation();
                const pickedIdx = Number(btn.dataset.optIdx);
                if (!Number.isNaN(pickedIdx) && selectEl.selectedIndex !== pickedIdx) {
                    selectEl.selectedIndex = pickedIdx;
                    selectEl.dispatchEvent(new Event('input', { bubbles: true }));
                    selectEl.dispatchEvent(new Event('change', { bubbles: true }));
                }
                syncTriggerUI();
                close(true);
            });

            activeFpSelect = { wrapper, triggerBtn, menuEl, selectEl, close, moveFocus };
        };

        triggerBtn.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            openMenu();
        });

        triggerBtn.addEventListener('keydown', (e) => {
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                if (!activeFpSelect || activeFpSelect.wrapper !== wrapper) {
                    openMenu();
                }
            }
        });
    });
}

/**
 * Các lớp phủ tương tác và Ngăn phải:
 * - Popover xem nhanh chi tiết sự kiện
 * - Modal Tạo / Sửa sự kiện (gọi Java EventServlet + hiển thị lỗi validate HTTP 400)
 * - Modal Gõ nhanh tiếng Việt (gọi Java SmartScheduleServlet /api/schedule/parse)
 * - Ngăn Trợ lý Quỹ Thời Gian (gọi Java SmartScheduleServlet /api/schedule/insights & /free-slots)
 */

const MAGIC_EXAMPLES = [
    'Họp nhóm thiết kế ngày mai 14h-15h30 tại Phòng B2 lặp hàng tuần',
    'Chạy bộ buổi chiều 17h30 45p mỗi ngày ở Công viên Thống Nhất',
    'Workshop sản phẩm từ 05/12 đến 07/12 09h-11h30',
    'Nộp báo cáo cuối kỳ thứ 6 10h',
];

let prevPopoverKey = null;
let wasEventModalOpen = false;
let wasMagicModalOpen = false;
let wasInsightsOpen = false;
let insightsReqSeq = 0;

const EVENT_COLOR_SWATCHES = ['#0EA5E9', '#0D9488', '#7C3AED', '#F97316', '#E11D48', '#10B981', '#6366F1'];

const REMINDER_OPTIONS = [
    { val: '', label: 'Không nhắc hẹn' },
    { val: '0', label: 'Nhắc đúng giờ (0 phút)' },
    { val: '5', label: 'Nhắc trước 5 phút' },
    { val: '10', label: 'Nhắc trước 10 phút' },
    { val: '15', label: 'Nhắc trước 15 phút' },
    { val: '30', label: 'Nhắc trước 30 phút' },
    { val: '60', label: 'Nhắc trước 1 giờ' },
];

export function renderDetailPopover(root, state, handlers) {
    const occ = state.activePopover;
    if (!occ) {
        if (prevPopoverKey !== null) {
            const card = root.querySelector('.popover-card');
            if (card) animateGhostExit(card, { opacity: 0, scale: 0.94, y: 8, zIndex: 70 }, 0.17);
            prevPopoverKey = null;
        }
        root.innerHTML = '';
        return;
    }
    const item = occ.item;
    const cal = state.calendars.find((c) => c.id === item.calendarId);
    const isSeriesOrMultiDay =
        (item.recurrence && item.recurrence !== 'none') || (item.endDate && item.endDate > item.startDate);
    const guests = Array.isArray(item.guests) ? item.guests.filter(Boolean) : [];
    const reminders = Array.isArray(item.reminders) ? item.reminders : [];
    const timeDisplay = item.allDay ? 'Cả ngày' : `${esc(item.startTime)} – ${esc(item.endTime)}`;

    root.innerHTML = `
        <div class="backdrop" id="popover-backdrop">
            <div class="popover-card" data-testid="gcal-event-popover">
                <div class="popover-toolbar">
                    <button type="button" class="icon-btn" data-testid="btn-popover-focus" title="Tập trung sâu 3D">${icon('headphones', 15)}</button>
                    <button type="button" class="icon-btn" data-testid="btn-popover-edit" title="Chỉnh sửa">${icon('pencil', 15)}</button>
                    <button type="button" class="icon-btn" id="btn-popover-dup" title="Nhân bản sự kiện">${icon('copy', 15)}</button>
                    <button type="button" class="icon-btn" data-testid="btn-popover-delete" title="Xóa sự kiện">${icon('trash', 15)}</button>
                    <button type="button" class="icon-btn" id="btn-popover-close" title="Đóng">${icon('x', 15)}</button>
                </div>
                <div class="popover-body">
                    <div style="display:flex;align-items:flex-start;gap:10px">
                        <span style="width:14px;height:14px;border-radius:4px;background:${esc(occ.color)};margin-top:4px;flex-shrink:0"></span>
                        <div>
                            <div style="font-size:18px;font-weight:700">${esc(item.title)}</div>
                            <div class="tabular-nums" style="font-size:12.5px;color:var(--text-secondary);margin-top:3px">
                                ${esc(occ.occurrenceStartDate)}${occ.occurrenceEndDate > occ.occurrenceStartDate ? ` → ${esc(occ.occurrenceEndDate)}` : ''}
                                • ${timeDisplay}
                            </div>
                        </div>
                    </div>

                    ${
                        item.videoLink
                            ? `
                        <a href="${esc(item.videoLink)}" target="_blank" rel="noopener noreferrer" class="popover-video-link">
                            ${icon('video', 14)}
                            <span>Tham gia phòng họp trực tuyến</span>
                            ${icon('externalLink', 12)}
                        </a>
                    `
                            : ''
                    }

                    ${item.location ? `<div style="font-size:12.5px;color:var(--text-secondary);display:flex;align-items:center;gap:7px">${icon('mapPin', 14)}<span>${esc(item.location)}</span></div>` : ''}

                    ${
                        item.recurrence && item.recurrence !== 'none'
                            ? `
                        <div style="font-size:12.5px;color:var(--text-secondary);display:flex;align-items:center;gap:7px">
                            ${icon('repeat', 14)}
                            <span>${esc(getRecurrenceLabel(item.recurrence, item.startDate))}${item.recurrenceUntil ? ` (đến ${esc(item.recurrenceUntil)})` : ''}</span>
                        </div>
                    `
                            : ''
                    }

                    ${
                        cal
                            ? `
                        <div style="font-size:12.5px;color:var(--text-secondary);display:flex;align-items:center;gap:7px">
                            ${icon('calendar', 14)}
                            <span>Bộ lịch: <strong>${esc(cal.name)}</strong> • ${item.availability === 'free' ? 'Rảnh' : 'Bận'}</span>
                        </div>
                    `
                            : ''
                    }

                    ${
                        guests.length > 0
                            ? `
                        <div style="display:flex;align-items:flex-start;gap:7px;font-size:12px;color:var(--text-secondary)">
                            <span style="margin-top:2px;display:inline-flex">${icon('users', 14)}</span>
                            <div style="display:flex;flex-wrap:wrap;gap:5px">
                                ${guests.map((g) => `<span class="guest-chip">${esc(g)}</span>`).join('')}
                            </div>
                        </div>
                    `
                            : ''
                    }

                    ${
                        reminders.length > 0
                            ? `
                        <div style="font-size:12px;color:var(--text-secondary);display:flex;align-items:center;gap:7px">
                            ${icon('bell', 14)}
                            <span>${reminders.map((m) => (m === 0 ? 'Nhắc đúng giờ' : `Nhắc trước ${m} phút`)).join(', ')}</span>
                        </div>
                    `
                            : ''
                    }

                    ${item.description ? `<div style="font-size:12.5px;color:var(--text-secondary);background:var(--bg-subtle);padding:10px 12px;border-radius:12px;border:1px solid var(--border-soft)">${esc(item.description)}</div>` : ''}

                    ${
                        isSeriesOrMultiDay && handlers.onDeleteSingleOccurrence
                            ? `
                        <div style="padding-top:4px;border-top:1px dashed var(--border-soft);display:flex;justify-content:flex-end">
                            <button type="button" class="btn-soft-pill" id="btn-popover-skip-occ" style="height:30px;padding:0 12px;font-size:11.5px">
                                ${icon('trash', 12)}<span>Chỉ xóa buổi ngày ${esc(occ.occurrenceStartDate)}</span>
                            </button>
                        </div>
                    `
                            : ''
                    }
                </div>
            </div>
        </div>
    `;

    if (occ.occurrenceKey !== prevPopoverKey) {
        animateOverlayEnter(root.querySelector('#popover-backdrop'), '.popover-card');
        prevPopoverKey = occ.occurrenceKey;
    }

    root.querySelector('#popover-backdrop').addEventListener('click', (e) => {
        if (e.target.id === 'popover-backdrop') handlers.onClosePopover();
    });
    root.querySelector('#btn-popover-close').addEventListener('click', handlers.onClosePopover);
    root.querySelector('[data-testid="btn-popover-edit"]').addEventListener('click', () =>
        handlers.onEditFromPopover(occ),
    );
    root.querySelector('#btn-popover-dup').addEventListener('click', () => handlers.onDuplicateFromPopover(occ));
    root.querySelector('[data-testid="btn-popover-delete"]').addEventListener('click', () =>
        handlers.onDeleteItem(item.id),
    );
    root.querySelector('#btn-popover-skip-occ')?.addEventListener('click', () =>
        handlers.onDeleteSingleOccurrence(occ),
    );
    root.querySelector('[data-testid="btn-popover-focus"]').addEventListener('click', (e) =>
        handlers.onFocusFromPopover(occ, e.currentTarget),
    );
}

export function renderEventModal(root, state, handlers) {
    const init = state.modalInit;
    if (!init) {
        closeActiveCustomSelect(false);
        if (wasEventModalOpen) {
            const card = root.querySelector('.modal-card');
            if (card) animateGhostExit(card, { opacity: 0, scale: 0.94, y: 10, zIndex: 72 }, 0.18);
            wasEventModalOpen = false;
        }
        root.innerHTML = '';
        return;
    }

    const justOpened = !wasEventModalOpen;
    wasEventModalOpen = true;

    const editing = init.editingItem || null;
    const isEdit = Boolean(editing);
    const kind = editing ? editing.kind : init.kind || 'event';
    const isAllDay = Boolean(editing?.allDay || init.allDay);
    const startDate = editing ? editing.startDate : init.startDate;
    const endDate = editing ? editing.endDate : init.endDate || init.startDate;
    const startTime = editing ? editing.startTime : init.startTime || '09:00';
    const endTime = editing ? editing.endTime : init.endTime || '10:00';
    const recurrence = editing?.recurrence || 'none';
    const recurrenceUntil = editing?.recurrenceUntil || '';
    const selectedColor = editing?.colorOverride || '';
    const availability = editing?.availability || 'busy';
    const currentReminder = Array.isArray(editing?.reminders)
        ? editing.reminders.length > 0
            ? String(editing.reminders[0])
            : ''
        : '10';
    const guestsStr = Array.isArray(editing?.guests) ? editing.guests.join(', ') : '';
    const defaultCalId = editing
        ? editing.calendarId
        : kind === 'task'
          ? 'cal-tasks'
          : state.calendars[0]?.id || 'cal-personal';

    root.innerHTML = `
        <div class="backdrop" id="event-modal-backdrop">
            <div class="modal-card" data-testid="gcal-event-modal">
                <div class="modal-head">
                    <span>${isEdit ? 'Chỉnh sửa mục lịch' : 'Tạo mục mới'}</span>
                    <button type="button" class="icon-btn" id="btn-modal-close" style="width:28px;height:28px">${icon('x', 14)}</button>
                </div>

                <form id="gcal-event-form" class="modal-form">
                    <div>
                        <input type="text" class="modal-title-input" data-testid="gcal-modal-title"
                               value="${esc(editing ? editing.title : '')}" placeholder="Thêm tiêu đề" autofocus />
                        <div id="modal-error-slot"></div>
                    </div>

                    <div class="field-row" style="justify-content:space-between">
                        <div style="display:flex;gap:8px;align-items:center">
                            <input type="hidden" id="modal-kind-input" value="${esc(kind)}" />
                            <button type="button" data-kind-tab="event" class="${kind === 'event' ? 'btn-save' : 'btn-cancel'}" style="padding:6px 14px;font-size:12px">Sự kiện</button>
                            <button type="button" data-kind-tab="task" class="${kind === 'task' ? 'btn-save' : 'btn-cancel'}" style="padding:6px 14px;font-size:12px">Việc cần làm</button>
                        </div>
                        <label class="allday-toggle-label">
                            <input type="checkbox" id="modal-allday-check" data-testid="gcal-modal-allday" ${isAllDay ? 'checked' : ''} />
                            <span>Cả ngày</span>
                        </label>
                    </div>

                    <div class="field-row">
                        <input type="date" class="field-input tabular-nums" data-testid="gcal-modal-start-date" value="${esc(startDate)}" />
                        <span id="modal-time-wrap" style="display:${isAllDay ? 'none' : 'inline-flex'};align-items:center;gap:6px">
                            <input type="time" class="field-input tabular-nums" data-testid="gcal-modal-start-time" value="${esc(startTime)}" />
                            <span>–</span>
                            <input type="time" class="field-input tabular-nums" data-testid="gcal-modal-end-time" value="${esc(endTime)}" />
                        </span>
                        <span>đến</span>
                        <input type="date" class="field-input tabular-nums" data-testid="gcal-modal-end-date" min="${esc(startDate)}" value="${esc(endDate)}" />
                    </div>

                    <div class="field-row">
                        <select class="field-select" data-testid="gcal-modal-recurrence" data-fp-icon="repeat" style="flex:1">
                            ${['none', 'daily', 'weekly', 'weekdays', 'monthly', 'yearly']
                                .map(
                                    (r) => `
                                <option value="${r}" ${recurrence === r ? 'selected' : ''}>
                                    ${esc(getRecurrenceLabel(r, startDate))}
                                </option>
                            `,
                                )
                                .join('')}
                        </select>
                        <select class="field-select" data-testid="gcal-modal-calendar" style="flex:1">
                            ${state.calendars
                                .map(
                                    (c) => `
                                <option value="${esc(c.id)}" data-dot="${esc(c.color)}" ${defaultCalId === c.id ? 'selected' : ''}>${esc(c.name)}</option>
                            `,
                                )
                                .join('')}
                        </select>
                    </div>

                    <div class="field-row" id="modal-recurrence-until-row" style="display:${recurrence === 'none' ? 'none' : 'flex'}">
                        <span style="font-size:12px;color:var(--text-secondary);font-weight:600">Kết thúc lặp (tùy chọn):</span>
                        <input type="date" class="field-input tabular-nums" data-testid="gcal-modal-recurrence-until"
                               min="${esc(startDate)}" value="${esc(recurrenceUntil)}" style="flex:1" />
                    </div>

                    <div class="field-row" style="justify-content:space-between">
                        <div class="color-swatch-row" role="group" aria-label="Màu riêng cho thẻ">
                            <input type="hidden" id="modal-color-override" value="${esc(selectedColor)}" />
                            <button type="button" class="color-swatch-btn auto ${!selectedColor ? 'active' : ''}" data-color-val="" title="Theo màu bộ lịch">Mặc định</button>
                            ${EVENT_COLOR_SWATCHES.map(
                                (hex) => `
                                <button type="button" class="color-swatch-btn ${selectedColor.toLowerCase() === hex.toLowerCase() ? 'active' : ''}"
                                        data-color-val="${hex}" style="background:${hex}" title="${hex}"></button>
                            `,
                            ).join('')}
                        </div>
                        <select class="field-select" data-testid="gcal-modal-availability">
                            <option value="busy" data-dot="#E11D48" ${availability === 'busy' ? 'selected' : ''}>Trạng thái: Bận</option>
                            <option value="free" data-dot="#10B981" ${availability === 'free' ? 'selected' : ''}>Trạng thái: Rảnh</option>
                        </select>
                    </div>

                    <div class="field-row">
                        <input type="text" class="field-input" data-testid="gcal-modal-location" style="flex:1"
                               value="${esc(editing ? editing.location : '')}" placeholder="Thêm vị trí / địa điểm" />
                        <select class="field-select" data-testid="gcal-modal-reminder" data-fp-icon="bell">
                            ${REMINDER_OPTIONS.map(
                                (opt) => `
                                <option value="${opt.val}" ${currentReminder === opt.val ? 'selected' : ''}>${opt.label}</option>
                            `,
                            ).join('')}
                        </select>
                    </div>

                    <div class="field-row">
                        <input type="url" class="field-input" data-testid="gcal-modal-video" style="flex:1"
                               value="${esc(editing?.videoLink || '')}" placeholder="Link họp trực tuyến (Google Meet, Zoom, Teams...)" />
                        <button type="button" class="btn-soft-pill" id="btn-gen-meet" style="height:35px;padding:0 11px;font-size:11.5px;flex-shrink:0">
                            ${icon('video', 13)}<span>Tạo Meet</span>
                        </button>
                    </div>

                    <input type="text" class="field-input" data-testid="gcal-modal-guests"
                           value="${esc(guestsStr)}" placeholder="Khách mời (phân tách bằng dấu phẩy, VD: minh.nguyen@flowplan.vn)" />

                    <textarea rows="2" class="field-textarea" data-testid="gcal-modal-description"
                              placeholder="Thêm mô tả chi tiết">${esc(editing ? editing.description : '')}</textarea>
                </form>

                <div class="modal-footer">
                    <div>
                        ${isEdit ? `<button type="button" id="btn-modal-delete" style="color:var(--rose-500);font-size:12.5px;font-weight:600;display:inline-flex;align-items:center;gap:5px">${icon('trash', 14)}<span>Xóa</span></button>` : ''}
                    </div>
                    <div style="display:flex;gap:8px">
                        <button type="button" class="btn-cancel" id="btn-modal-cancel">Hủy</button>
                        <button type="submit" form="gcal-event-form" class="btn-save" data-testid="btn-gcal-save">Lưu</button>
                    </div>
                </div>
            </div>
        </div>
    `;

    if (justOpened) {
        animateOverlayEnter(root.querySelector('#event-modal-backdrop'), '.modal-card');
    }
    upgradeCustomSelects(root);

    const startInput = root.querySelector('[data-testid="gcal-modal-start-date"]');
    const endInput = root.querySelector('[data-testid="gcal-modal-end-date"]');
    const titleInput = root.querySelector('[data-testid="gcal-modal-title"]');
    const errorSlot = root.querySelector('#modal-error-slot');
    const kindInput = root.querySelector('#modal-kind-input');
    const allDayCheck = root.querySelector('#modal-allday-check');
    const timeWrap = root.querySelector('#modal-time-wrap');
    const recurrenceSel = root.querySelector('[data-testid="gcal-modal-recurrence"]');
    const untilRow = root.querySelector('#modal-recurrence-until-row');
    const untilInput = root.querySelector('[data-testid="gcal-modal-recurrence-until"]');
    const colorInput = root.querySelector('#modal-color-override');
    const videoInput = root.querySelector('[data-testid="gcal-modal-video"]');

    allDayCheck.addEventListener('change', () => {
        timeWrap.style.display = allDayCheck.checked ? 'none' : 'inline-flex';
    });

    recurrenceSel.addEventListener('change', () => {
        untilRow.style.display = recurrenceSel.value === 'none' ? 'none' : 'flex';
    });

    root.querySelectorAll('[data-color-val]').forEach((btn) => {
        btn.addEventListener('click', () => {
            colorInput.value = btn.dataset.colorVal;
            root.querySelectorAll('[data-color-val]').forEach((b) => {
                b.classList.toggle('active', b === btn);
            });
        });
    });

    root.querySelector('#btn-gen-meet').addEventListener('click', () => {
        const seg = () => Math.random().toString(36).slice(2, 5);
        videoInput.value = `https://meet.google.com/${seg()}-${seg()}-${seg()}`;
    });

    startInput.addEventListener('change', () => {
        endInput.min = startInput.value;
        untilInput.min = startInput.value;
        if (endInput.value < startInput.value) {
            endInput.value = startInput.value;
        }
    });

    titleInput.addEventListener('input', () => {
        errorSlot.innerHTML = '';
    });

    root.querySelectorAll('[data-kind-tab]').forEach((tab) => {
        tab.addEventListener('click', () => {
            kindInput.value = tab.dataset.kindTab;
            root.querySelectorAll('[data-kind-tab]').forEach((b) => {
                b.className = b.dataset.kindTab === kindInput.value ? 'btn-save' : 'btn-cancel';
            });
            if (kindInput.value === 'task') {
                const calSel = root.querySelector('[data-testid="gcal-modal-calendar"]');
                if (calSel.querySelector('option[value="cal-tasks"]')) {
                    calSel.value = 'cal-tasks';
                    calSel.dispatchEvent(new Event('change', { bubbles: true }));
                }
            }
        });
    });

    root.querySelector('#event-modal-backdrop').addEventListener('click', (e) => {
        if (e.target.id === 'event-modal-backdrop') handlers.onCloseModal();
    });
    root.querySelector('#btn-modal-close').addEventListener('click', handlers.onCloseModal);
    root.querySelector('#btn-modal-cancel').addEventListener('click', handlers.onCloseModal);
    root.querySelector('#btn-modal-delete')?.addEventListener('click', () => {
        handlers.onDeleteItem(editing.id);
        handlers.onCloseModal();
    });

    root.querySelector('#gcal-event-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        errorSlot.innerHTML = '';

        const rawGuests = root.querySelector('[data-testid="gcal-modal-guests"]').value;
        const guestsList = rawGuests
            .split(/[,;]+/)
            .map((g) => g.trim())
            .filter(Boolean);

        const remVal = root.querySelector('[data-testid="gcal-modal-reminder"]').value;
        const remindersList = remVal === '' ? [] : [Number(remVal)];

        const isAllDayChecked = allDayCheck.checked;
        const recValue = recurrenceSel.value;

        const payload = {
            id: editing?.id || undefined,
            kind: kindInput.value,
            title: titleInput.value.trim(),
            calendarId: root.querySelector('[data-testid="gcal-modal-calendar"]').value,
            colorOverride: colorInput.value || null,
            allDay: isAllDayChecked,
            startDate: startInput.value,
            endDate: endInput.value >= startInput.value ? endInput.value : startInput.value,
            startTime: isAllDayChecked ? '00:00' : root.querySelector('[data-testid="gcal-modal-start-time"]').value,
            endTime: isAllDayChecked ? '23:59' : root.querySelector('[data-testid="gcal-modal-end-time"]').value,
            recurrence: recValue,
            recurrenceUntil: recValue !== 'none' && untilInput.value ? untilInput.value : null,
            location: root.querySelector('[data-testid="gcal-modal-location"]').value.trim(),
            videoLink: videoInput.value.trim(),
            guests: guestsList,
            reminders: remindersList,
            availability: root.querySelector('[data-testid="gcal-modal-availability"]').value,
            visibility: editing?.visibility || 'default',
            description: root.querySelector('[data-testid="gcal-modal-description"]').value.trim(),
            completed: editing?.completed ?? false,
            completedDates: editing?.completedDates ?? [],
            excludedDates: editing?.excludedDates ?? [],
            // ARCH-09: version của bản đang sửa; server trả 409 nếu nơi khác đã lưu bản mới hơn.
            version: editing?.version ?? null,
        };

        try {
            await handlers.onSaveModal(payload, isEdit);
        } catch (err) {
            errorSlot.innerHTML = `<div class="modal-error" data-testid="gcal-modal-error" role="alert">${esc(err.message)}</div>`;
            const errEl = errorSlot.querySelector('.modal-error');
            tweenFromTo(errEl, { x: -6, opacity: 0.2 }, { x: 0, opacity: 1 }, { duration: 0.22, ease: 'back.out(3)' });
        }
    });
}

export function renderMagicModal(root, state, handlers) {
    if (!state.isMagicOpen) {
        closeActiveCustomSelect(false);
        if (wasMagicModalOpen) {
            const card = root.querySelector('.magic-card');
            if (card) animateGhostExit(card, { opacity: 0, scale: 0.95, y: -8, zIndex: 72 }, 0.18);
            wasMagicModalOpen = false;
        }
        root.innerHTML = '';
        return;
    }

    if (wasMagicModalOpen && root.querySelector('[data-testid="magic-schedule-modal"]')) {
        return;
    }

    wasMagicModalOpen = true;
    let currentParsed = null;
    let hadPreview = false;
    let selectedMagicCalId = state.calendars[0]?.id || 'cal-personal';
    // BUG-02: theo gợi ý của server cho tới khi người dùng tự chọn bộ lịch
    let userPickedCal = false;

    root.innerHTML = `
        <div class="backdrop" id="magic-backdrop" style="align-items:flex-start;padding-top:11vh">
            <div class="magic-card" data-testid="magic-schedule-modal">
                <form id="magic-form">
                    <div class="magic-input-row">
                        <div class="brand-icon" style="width:36px;height:36px;flex-shrink:0">${icon('sparkles', 18)}</div>
                        <input type="text" data-testid="magic-schedule-input"
                               placeholder='Gõ tiếng Việt tự nhiên, VD: "Họp nhóm ngày mai 14h-15h30 tại Phòng B2 lặp hàng tuần"' />
                        <button type="button" class="icon-btn" id="btn-magic-close">${icon('x', 15)}</button>
                    </div>
                    <div id="magic-body-area"></div>
                </form>
            </div>
        </div>
    `;

    animateOverlayEnter(root.querySelector('#magic-backdrop'), '.magic-card');

    const inputEl = root.querySelector('[data-testid="magic-schedule-input"]');
    const bodyArea = root.querySelector('#magic-body-area');

    const renderExamples = () => {
        hadPreview = false;
        bodyArea.innerHTML = `
            <div style="padding:16px 20px 20px;display:flex;flex-direction:column;gap:8px">
                <div style="font-size:12px;color:var(--text-muted);font-weight:600">Thử chọn nhanh một câu lệnh tiếng Việt mẫu:</div>
                ${MAGIC_EXAMPLES.map(
                    (ex, i) => `
                    <button type="button" data-magic-ex="${i}" style="padding:10px 14px;border-radius:12px;background:var(--bg-subtle);border:1px solid var(--border-soft);text-align:left;font-size:12.5px">
                        ${esc(ex)}
                    </button>
                `,
                ).join('')}
            </div>
        `;
        bodyArea.querySelectorAll('[data-magic-ex]').forEach((btn) => {
            btn.addEventListener('click', () => {
                inputEl.value = MAGIC_EXAMPLES[Number(btn.dataset.magicEx)];
                inputEl.dispatchEvent(new Event('input'));
            });
        });
    };

    const renderPreview = (parsed) => {
        closeActiveCustomSelect(false);
        currentParsed = parsed;
        if (!userPickedCal && state.calendars.some((c) => c.id === parsed.suggestedCalendarId)) {
            selectedMagicCalId = parsed.suggestedCalendarId;
        }
        const conflictHtml = parsed.conflict
            ? `<div class="conflict-card" style="flex-direction:row;align-items:center">${icon('alertTriangle', 15)}<span>Trùng khung giờ với <strong>&ldquo;${esc(parsed.conflict.title)}&rdquo;</strong> (${esc(parsed.conflict.startTime)} – ${esc(parsed.conflict.endTime)})</span></div>`
            : `<div style="font-size:12px;font-weight:600;color:var(--emerald-600);display:flex;align-items:center;gap:6px">${icon('checkCircle', 15)}<span>Khung giờ trống — sẵn sàng xếp lên lịch!</span></div>`;

        bodyArea.innerHTML = `
            <div class="magic-preview-box" data-testid="magic-parsed-preview">
                <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px">
                    <div style="min-width:0;flex:1">
                        <div style="font-size:10.5px;font-weight:700;text-transform:uppercase;color:var(--sky-600)">
                            ${parsed.kind === 'task' ? 'Nhận diện: Việc cần làm (Task)' : 'Nhận diện: Sự kiện lịch'}
                        </div>
                        <div style="font-size:16px;font-weight:700;margin-top:2px">${esc(parsed.title)}</div>
                    </div>
                    <select id="magic-cal-select" class="field-select" data-fp-min-width="192">
                        ${state.calendars
                            .map(
                                (c) => `
                            <option value="${esc(c.id)}" data-dot="${esc(c.color)}" ${selectedMagicCalId === c.id ? 'selected' : ''}>${esc(c.name)}</option>
                        `,
                            )
                            .join('')}
                    </select>
                </div>
                <div class="chip-row tabular-nums">
                    <span class="info-chip" style="display:inline-flex;align-items:center;gap:5px">${icon('calendar', 13)}<span>${esc(parsed.startDate)}${parsed.endDate > parsed.startDate ? ` → ${esc(parsed.endDate)}` : ''}</span></span>
                    <span class="info-chip" style="display:inline-flex;align-items:center;gap:5px">${icon('clock', 13)}<span>${esc(parsed.startTime)} – ${esc(parsed.endTime)}</span></span>
                    ${parsed.recurrence && parsed.recurrence !== 'none' ? `<span class="info-chip" style="display:inline-flex;align-items:center;gap:5px">${icon('repeat', 13)}<span>${esc(getRecurrenceLabel(parsed.recurrence, parsed.startDate))}</span></span>` : ''}
                    ${parsed.location ? `<span class="info-chip" style="display:inline-flex;align-items:center;gap:5px">${icon('mapPin', 13)}<span>${esc(parsed.location)}</span></span>` : ''}
                </div>
                ${conflictHtml}
                <div style="display:flex;justify-content:flex-end">
                    <button type="submit" class="btn-save" data-testid="btn-magic-submit" style="display:inline-flex;align-items:center;gap:6px"><span>Xếp lên lịch ngay</span>${icon('arrowRight', 14)}</button>
                </div>
            </div>
        `;
        const calSelectEl = bodyArea.querySelector('#magic-cal-select');
        calSelectEl?.addEventListener('change', () => {
            selectedMagicCalId = calSelectEl.value;
            userPickedCal = true;
        });
        upgradeCustomSelects(bodyArea);
        if (!hadPreview) {
            hadPreview = true;
            tweenFromTo(
                bodyArea.querySelector('.magic-preview-box'),
                { opacity: 0.15, y: 8 },
                { opacity: 1, y: 0 },
                { duration: 0.22, ease: 'power3.out' },
            );
        }
    };

    renderExamples();
    setTimeout(() => inputEl.focus(), 20);

    let reqSeq = 0;
    inputEl.addEventListener('input', async () => {
        const val = inputEl.value.trim();
        if (!val) {
            currentParsed = null;
            renderExamples();
            return;
        }
        const seq = ++reqSeq;
        try {
            const parsed = await api.parseNaturalSchedule(val, getLiveClockState().dateStr, state.selectedDate);
            if (seq === reqSeq) renderPreview(parsed);
        } catch {
            // Bỏ qua lỗi mạng thoáng qua khi đang gõ
        }
    });

    root.querySelector('#magic-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentParsed || !currentParsed.title) return;
        const selectedCal = root.querySelector('#magic-cal-select')?.value || state.calendars[0]?.id || 'cal-personal';
        const targetCal = currentParsed.kind === 'task' ? 'cal-tasks' : selectedCal;
        await handlers.onCreateMagicItem({
            kind: currentParsed.kind,
            title: currentParsed.title,
            calendarId: targetCal,
            allDay: false,
            startDate: currentParsed.startDate,
            endDate: currentParsed.endDate,
            startTime: currentParsed.startTime,
            endTime: currentParsed.endTime,
            recurrence: currentParsed.recurrence || 'none',
            location: currentParsed.location || '',
            videoLink: '',
            guests: [],
            reminders: [15],
            availability: 'busy',
            visibility: 'default',
            description: '',
            completed: false,
        });
    });

    root.querySelector('#magic-backdrop').addEventListener('click', (e) => {
        if (e.target.id === 'magic-backdrop') handlers.onCloseMagic();
    });
    root.querySelector('#btn-magic-close').addEventListener('click', handlers.onCloseMagic);
}

export async function renderInsightsDrawer(drawerEl, state, handlers) {
    if (!drawerEl) return;
    drawerEl.classList.remove('hidden');

    let innerEl = drawerEl.querySelector('#insights-drawer-inner');
    if (!innerEl) {
        innerEl = document.createElement('div');
        innerEl.id = 'insights-drawer-inner';
        innerEl.className = 'insights-drawer-inner';
        drawerEl.innerHTML = '';
        drawerEl.appendChild(innerEl);
    }

    if (!state.isInsightsOpen) {
        wasInsightsOpen = false;
        drawerEl.classList.add('is-closed');
        return;
    }

    const justOpened = !wasInsightsOpen;
    wasInsightsOpen = true;
    const seq = ++insightsReqSeq;

    const tab = state.insightsTab;
    const duration = state.slotDuration;
    const period = state.slotPeriod;

    // Tạo khung tĩnh (header + tabs + body) một lần và giữ nguyên khi đóng/mở hoặc đổi tab
    if (!innerEl.querySelector('#insights-body')) {
        innerEl.innerHTML = `
            <div class="drawer-header">
                <div style="font-size:14px;font-weight:700;display:flex;align-items:center;gap:8px">
                    <span class="icon-badge-sky">${icon('sparkles', 13)}</span>
                    <span>Trợ lý Quỹ Thời Gian</span>
                </div>
                <button type="button" class="icon-btn" id="btn-close-insights" style="width:28px;height:28px">${icon('x', 14)}</button>
            </div>
            <div class="drawer-tabs">
                <div class="drawer-tabs-inner">
                    <button type="button" data-testid="insights-tab-dna" class="${tab === 'dna' ? 'active' : ''}">Time DNA tuần</button>
                    <button type="button" data-testid="insights-tab-slots" class="${tab === 'slots' ? 'active' : ''}">Tìm khe rảnh</button>
                </div>
            </div>
            <div class="drawer-body" id="insights-body">
                <div style="font-size:12px;color:var(--text-muted)">Đang phân tích từ Java Backend...</div>
            </div>
        `;
    } else {
        capturePillState('insights-tabs', innerEl.querySelector('.drawer-tabs-inner'));
        innerEl.querySelector('[data-testid="insights-tab-dna"]')?.classList.toggle('active', tab === 'dna');
        innerEl.querySelector('[data-testid="insights-tab-slots"]')?.classList.toggle('active', tab === 'slots');
    }

    const closeBtn = innerEl.querySelector('#btn-close-insights');
    if (closeBtn) closeBtn.onclick = handlers.onCloseInsights;
    const dnaTabBtn = innerEl.querySelector('[data-testid="insights-tab-dna"]');
    if (dnaTabBtn) dnaTabBtn.onclick = () => handlers.onChangeInsightsTab('dna');
    const slotsTabBtn = innerEl.querySelector('[data-testid="insights-tab-slots"]');
    if (slotsTabBtn) slotsTabBtn.onclick = () => handlers.onChangeInsightsTab('slots');

    if (justOpened) {
        // Neo trạng thái đóng (width: 0, translateX(42px)) trước khi mở để cả ngăn phải & khung lịch co giãn đồng bộ
        void drawerEl.offsetWidth;
        drawerEl.classList.remove('is-closed');
    } else {
        drawerEl.classList.remove('is-closed');
    }

    mountSlidingPill('insights-tabs', innerEl.querySelector('.drawer-tabs-inner'), 'button.active', 'pill-surface');

    const bodyEl = innerEl.querySelector('#insights-body');

    if (tab === 'dna') {
        const dna = await api.getWeeklyInsights(state.selectedDate);
        if (seq !== insightsReqSeq || !state.isInsightsOpen) return;

        const barHtml = dna.byCalendar
            .map(
                (c) => `
            <div style="width:${Math.max(4, c.percent)}%;background:${esc(c.color)};height:100%" title="${esc(c.name)}: ${c.percent}%"></div>
        `,
            )
            .join('');

        const listHtml =
            dna.byCalendar.length === 0
                ? `<div style="font-size:12px;color:var(--text-muted)">Chưa có sự kiện nào trong tuần này.</div>`
                : dna.byCalendar
                      .map(
                          (c) => `
                <div style="display:flex;justify-content:space-between;align-items:center;font-size:12px">
                    <div style="display:flex;align-items:center;gap:8px;min-width:0">
                        <span style="width:9px;height:9px;border-radius:999px;background:${esc(c.color)};flex-shrink:0"></span>
                        <span style="font-weight:500">${esc(c.name)}</span>
                    </div>
                    <span class="tabular-nums" style="color:var(--text-secondary)"><strong>${formatHoursText(c.minutes)}</strong> (${c.percent}%)</span>
                </div>
            `,
                      )
                      .join('');

        const conflictsHtml =
            dna.conflicts.length === 0
                ? `<div style="padding:12px;border-radius:14px;background:rgba(5,150,105,0.1);color:var(--emerald-600);font-size:12px;font-weight:600;display:flex;align-items:center;gap:8px">${icon('checkCircle', 15)}<span>Không có xung đột khung giờ nào trong tuần này!</span></div>`
                : dna.conflicts
                      .map(
                          (cf, idx) => `
                <div class="conflict-card">
                    <div style="font-weight:700;display:flex;align-items:center;gap:6px">${icon('alertTriangle', 14)}<span>Trùng ngày ${cf.date.slice(8, 10)}/${cf.date.slice(5, 7)} (${esc(cf.overlapStart)} – ${esc(cf.overlapEnd)})</span></div>
                    <div style="font-size:11.5px">• ${esc(cf.first.title)}</div>
                    <div style="font-size:11.5px">• ${esc(cf.second.title)}</div>
                    ${
                        cf.suggestedStartTime
                            ? `
                        <button type="button" class="btn-save" style="width:100%;padding:7px 12px;font-size:11.5px;display:inline-flex;align-items:center;justify-content:center;gap:6px"
                                data-resolve-idx="${idx}">
                            ${icon('wand', 13)}<span>Tự dời sang ${esc(cf.suggestedStartTime)} – ${esc(cf.suggestedEndTime)}</span>
                        </button>
                    `
                            : ''
                    }
                </div>
            `,
                      )
                      .join('');

        bodyEl.innerHTML = `
            <div class="dna-card">
                <div style="display:flex;justify-content:space-between;align-items:flex-end">
                    <div>
                        <div style="font-size:11px;color:var(--text-muted)">Tổng giờ đã xếp trong tuần</div>
                        <div class="tabular-nums" style="font-size:22px;font-weight:700;margin-top:2px">${formatHoursText(dna.totalMinutes)}</div>
                    </div>
                    ${
                        dna.busiestDay
                            ? `
                        <div style="text-align:right">
                            <div style="font-size:10.5px;color:var(--text-muted)">Ngày bận nhất</div>
                            <div style="font-size:12px;font-weight:700;color:var(--sky-600)">${esc(dna.busiestDay.label)}</div>
                        </div>
                    `
                            : ''
                    }
                </div>
                ${dna.byCalendar.length ? `<div class="dna-bar">${barHtml}</div>` : ''}
                <div style="display:flex;flex-direction:column;gap:8px">${listHtml}</div>
            </div>

            <div style="display:flex;flex-direction:column;gap:10px">
                <div style="font-size:12.5px;font-weight:700;display:flex;justify-content:space-between">
                    <span>Radar Xung Đột &amp; Cân Bằng</span>
                    ${dna.conflicts.length ? `<span style="color:var(--rose-500);font-size:11px">${dna.conflicts.length} trùng giờ</span>` : ''}
                </div>
                ${conflictsHtml}
            </div>
        `;

        animateInsightsContent(bodyEl);

        bodyEl.querySelectorAll('[data-resolve-idx]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const cf = dna.conflicts[Number(btn.dataset.resolveIdx)];
                handlers.onAutoResolveConflict(cf.second.id, cf.date, cf.suggestedStartTime, cf.suggestedEndTime);
            });
        });
    } else {
        const slots = await api.getFreeSlots(state.selectedDate, duration, period);
        if (seq !== insightsReqSeq || !state.isInsightsOpen) return;

        const durOptions = [
            { m: 30, label: '30p' },
            { m: 60, label: '1 giờ' },
            { m: 90, label: '1.5g' },
            { m: 120, label: '2 giờ' },
        ];
        const periodOptions = [
            { id: 'all', label: 'Tất cả' },
            { id: 'morning', label: 'Sáng' },
            { id: 'afternoon', label: 'Chiều' },
            { id: 'evening', label: 'Tối' },
        ];

        bodyEl.innerHTML = `
            <div style="display:flex;flex-direction:column;gap:10px">
                <div>
                    <div style="font-size:11px;font-weight:700;color:var(--text-muted);margin-bottom:6px">Thời lượng bạn cần tìm</div>
                    <div class="slot-filter-grid">
                        ${durOptions
                            .map(
                                (o) => `
                            <button type="button" data-slot-dur="${o.m}" class="${duration === o.m ? 'active' : ''}">${o.label}</button>
                        `,
                            )
                            .join('')}
                    </div>
                </div>
                <div>
                    <div style="font-size:11px;font-weight:700;color:var(--text-muted);margin-bottom:6px">Khung buổi ưu tiên</div>
                    <div class="slot-filter-grid">
                        ${periodOptions
                            .map(
                                (p) => `
                            <button type="button" data-slot-period="${p.id}" class="${period === p.id ? 'active' : ''}">${p.label}</button>
                        `,
                            )
                            .join('')}
                    </div>
                </div>
            </div>

            <div style="display:flex;flex-direction:column;gap:8px">
                <div style="font-size:12.5px;font-weight:700">Gợi ý ${slots.length} khe rảnh đẹp nhất tuần này</div>
                ${
                    slots.length === 0
                        ? `<div style="padding:24px 0;text-align:center;font-size:12px;color:var(--text-muted)">Không tìm thấy khe rảnh phù hợp.</div>`
                        : slots
                              .map(
                                  (s, i) => `
                        <div class="free-slot-card" data-testid="free-slot-item-${i}">
                            <div>
                                <div style="font-size:12.5px;font-weight:700">${esc(s.weekdayLabel)}</div>
                                <div class="tabular-nums" style="font-size:12px;font-weight:600;color:var(--sky-600);margin-top:2px;display:flex;align-items:center;gap:5px">${icon('clock', 12)}<span>${esc(s.startTime)} – ${esc(s.endTime)}</span></div>
                            </div>
                            <button type="button" class="btn-save" style="padding:6px 12px;font-size:11.5px;display:inline-flex;align-items:center;gap:4px" data-book-slot="${i}">${icon('plus', 12)}<span>Đặt lịch</span></button>
                        </div>
                    `,
                              )
                              .join('')
                }
            </div>
        `;

        animateInsightsContent(bodyEl);

        bodyEl.querySelectorAll('[data-slot-dur]').forEach((btn) => {
            btn.addEventListener('click', () => handlers.onChangeSlotFilter(Number(btn.dataset.slotDur), period));
        });
        bodyEl.querySelectorAll('[data-slot-period]').forEach((btn) => {
            btn.addEventListener('click', () => handlers.onChangeSlotFilter(duration, btn.dataset.slotPeriod));
        });
        bodyEl.querySelectorAll('[data-book-slot]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const s = slots[Number(btn.dataset.bookSlot)];
                handlers.onBookFreeSlot(s.date, s.startTime, s.endTime);
            });
        });
    }
}
