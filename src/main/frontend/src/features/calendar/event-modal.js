import { esc, getRecurrenceLabel } from '../../shared/calendar-engine.js';
import { closeActiveCustomSelect, upgradeCustomSelects } from '../../shared/ui/custom-select.js';
import { icon } from '../../shared/ui/icons.js';
import { animateGhostExit, animateOverlayEnter, tweenFromTo } from '../../shared/ui/motion.js';

/** Hộp thoại tạo / sửa sự kiện; lỗi từ server (400, 409) hiện ngay trong hộp thoại. */
let wasEventModalOpen = false;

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
