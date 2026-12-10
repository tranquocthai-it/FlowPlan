import { esc, getRecurrenceLabel } from '../../shared/calendar-engine.js';
import { icon } from '../../shared/ui/icons.js';
import { dyn, setHtml } from '../../shared/ui/dom.js';
import { animateGhostExit, animateOverlayEnter } from '../../shared/ui/motion.js';

/** Popover xem nhanh chi tiết sự kiện khi bấm vào thẻ trên lịch. */
let prevPopoverKey = null;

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

    setHtml(
        root,
        `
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
                    <div class="popover-head">
                        <span class="popover-swatch" ${dyn({ background: occ.color })}></span>
                        <div>
                            <div class="popover-title">${esc(item.title)}</div>
                            <div class="popover-when tabular-nums">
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

                    ${item.location ? `<div class="popover-row">${icon('mapPin', 14)}<span>${esc(item.location)}</span></div>` : ''}

                    ${
                        item.recurrence && item.recurrence !== 'none'
                            ? `
                        <div class="popover-row">
                            ${icon('repeat', 14)}
                            <span>${esc(getRecurrenceLabel(item.recurrence, item.startDate))}${item.recurrenceUntil ? ` (đến ${esc(item.recurrenceUntil)})` : ''}</span>
                        </div>
                    `
                            : ''
                    }

                    ${
                        cal
                            ? `
                        <div class="popover-row">
                            ${icon('calendar', 14)}
                            <span>Bộ lịch: <strong>${esc(cal.name)}</strong> • ${item.availability === 'free' ? 'Rảnh' : 'Bận'}</span>
                        </div>
                    `
                            : ''
                    }

                    ${
                        guests.length > 0
                            ? `
                        <div class="popover-row popover-row-small popover-row-top">
                            <span class="popover-row-icon">${icon('users', 14)}</span>
                            <div class="popover-guests">
                                ${guests.map((g) => `<span class="guest-chip">${esc(g)}</span>`).join('')}
                            </div>
                        </div>
                    `
                            : ''
                    }

                    ${
                        reminders.length > 0
                            ? `
                        <div class="popover-row popover-row-small">
                            ${icon('bell', 14)}
                            <span>${reminders.map((m) => (m === 0 ? 'Nhắc đúng giờ' : `Nhắc trước ${m} phút`)).join(', ')}</span>
                        </div>
                    `
                            : ''
                    }

                    ${item.description ? `<div class="popover-desc">${esc(item.description)}</div>` : ''}

                    ${
                        isSeriesOrMultiDay && handlers.onDeleteSingleOccurrence
                            ? `
                        <div class="popover-footer">
                            <button type="button" class="btn-soft-pill btn-pill-30" id="btn-popover-skip-occ">
                                ${icon('trash', 12)}<span>Chỉ xóa buổi ngày ${esc(occ.occurrenceStartDate)}</span>
                            </button>
                        </div>
                    `
                            : ''
                    }
                </div>
            </div>
        </div>
    `,
    );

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
