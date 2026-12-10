import { esc, getRecurrenceLabel } from '../../shared/calendar-engine.js';
import { icon } from '../../shared/ui/icons.js';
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
