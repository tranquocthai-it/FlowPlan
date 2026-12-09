import {
    WEEKDAY_HEADER,
    WEEKDAY_SHORT,
    addDays,
    esc,
    expandItemsInRange,
    formatDateStr,
    getStartOfWeek,
    parseDateStr,
    resolveItemColor,
} from './calendar-engine.js?v=20261207-1';
import { icon } from './icons.js?v=20261207-1';

/**
 * Các chế độ xem phụ: Tháng, Năm, Lịch biểu (Agenda), Bảng Việc cần làm (Tasks) và Kết quả tìm kiếm.
 */

export function renderMonthView(container, state, handlers) {
    const dt = parseDateStr(state.selectedDate);
    const firstOfMonth = formatDateStr(new Date(dt.getFullYear(), dt.getMonth(), 1));
    const gridStart = getStartOfWeek(firstOfMonth);
    const gridEnd = addDays(gridStart, 41);
    const occs = expandItemsInRange(state.items, state.calendars, gridStart, gridEnd);

    let cellsHtml = '';
    for (let i = 0; i < 42; i++) {
        const dStr = addDays(gridStart, i);
        const curDt = parseDateStr(dStr);
        const isCurrentMonth = curDt.getMonth() === dt.getMonth();
        const isToday = dStr === state.todayStr;
        const dayOccs = occs.filter((o) => o.occurrenceStartDate <= dStr && dStr <= o.occurrenceEndDate);

        const chips = dayOccs
            .slice(0, 3)
            .map(
                (o) => `
            <div class="month-chip" style="background:${esc(o.color)}" data-occ-key="${esc(o.occurrenceKey)}">
                ${esc(o.item.startTime)} ${esc(o.item.title)}
            </div>
        `,
            )
            .join('');

        const more =
            dayOccs.length > 3
                ? `<div style="font-size:10px;color:var(--text-muted)">+${dayOccs.length - 3} mục khác</div>`
                : '';

        cellsHtml += `
            <div class="month-cell" data-date="${dStr}" style="opacity:${isCurrentMonth ? 1 : 0.45}">
                <div style="display:flex;justify-content:space-between;align-items:center">
                    <span class="day-num ${isToday ? 'today-badge' : ''}" style="font-size:11px;min-width:22px;height:22px">${curDt.getDate()}</span>
                </div>
                ${chips}${more}
            </div>
        `;
    }

    container.innerHTML = `
        <div class="month-view" data-testid="gcal-month-view">
            <div class="month-dow-row">
                ${WEEKDAY_HEADER.map((w, idx) => `<div class="${idx >= 5 ? 'weekend' : ''}"><span class="wd-full">${w}</span><span class="wd-short">${WEEKDAY_SHORT[idx]}</span></div>`).join('')}
            </div>
            <div class="month-grid">${cellsHtml}</div>
        </div>
    `;

    container.querySelectorAll('.month-chip').forEach((el) => {
        el.addEventListener('click', (e) => {
            e.stopPropagation();
            const occ = occs.find((o) => o.occurrenceKey === el.dataset.occKey);
            if (occ) handlers.onSelectOccurrence(occ);
        });
    });

    container.querySelectorAll('.month-cell').forEach((cell) => {
        cell.addEventListener('click', () => handlers.onSelectDateAndDayView(cell.dataset.date));
    });
}

export function renderYearView(container, state, handlers) {
    const year = parseDateStr(state.selectedDate).getFullYear();
    let monthsHtml = '';

    for (let m = 0; m < 12; m++) {
        const firstStr = formatDateStr(new Date(year, m, 1));
        const start = getStartOfWeek(firstStr);
        let daysHtml = '';
        for (let i = 0; i < 42; i++) {
            const dStr = addDays(start, i);
            const dObj = parseDateStr(dStr);
            const inMonth = dObj.getMonth() === m;
            const isToday = dStr === state.todayStr;
            daysHtml += `
                <button type="button" class="mini-cal-day ${inMonth ? '' : 'other-month'} ${isToday ? 'today' : ''}"
                        data-date="${dStr}">${dObj.getDate()}</button>
            `;
        }
        monthsHtml += `
            <div class="year-month-card">
                <div class="mini-cal-title" style="margin-bottom:8px">Tháng ${m + 1}</div>
                <div class="mini-cal-grid">
                    ${WEEKDAY_SHORT.map((w, idx) => `<div class="mini-cal-dow ${idx >= 5 ? 'weekend' : ''}">${w}</div>`).join('')}
                    ${daysHtml}
                </div>
            </div>
        `;
    }

    container.innerHTML = `<div class="year-view" data-testid="gcal-year-view">${monthsHtml}</div>`;
    container.querySelectorAll('.mini-cal-day').forEach((btn) => {
        btn.addEventListener('click', () => handlers.onSelectDateAndDayView(btn.dataset.date));
    });
}

export function renderScheduleAgendaView(container, state, handlers) {
    const start = state.selectedDate;
    const end = addDays(start, 30);
    const occs = expandItemsInRange(state.items, state.calendars, start, end).sort((a, b) =>
        (a.occurrenceStartDate + a.item.startTime).localeCompare(b.occurrenceStartDate + b.item.startTime),
    );

    const grouped = new Map();
    for (const occ of occs) {
        const key = occ.occurrenceStartDate;
        if (!grouped.has(key)) grouped.set(key, []);
        grouped.get(key).push(occ);
    }

    let bodyHtml = '';
    if (grouped.size === 0) {
        bodyHtml = `<div style="padding:48px;text-align:center;color:var(--text-muted);font-size:13px">Không có sự kiện nào trong 30 ngày tới.</div>`;
    } else {
        for (const [dateStr, list] of grouped.entries()) {
            bodyHtml += `
                <div class="agenda-group">
                    <div class="agenda-date-heading tabular-nums">${dateStr}</div>
                    ${list
                        .map(
                            (o) => `
                        <button type="button" class="agenda-row" data-occ-key="${esc(o.occurrenceKey)}">
                            <span style="width:10px;height:10px;border-radius:999px;background:${esc(o.color)};flex-shrink:0"></span>
                            <span class="tabular-nums" style="width:110px;font-size:12px;color:var(--text-secondary)">${esc(o.item.startTime)} – ${esc(o.item.endTime)}</span>
                            <div style="flex:1;min-width:0">
                                <div style="font-size:13.5px;font-weight:600" class="${o.isCompleted ? 'line-through' : ''}">${esc(o.item.title)}</div>
                                ${o.item.location ? `<div style="font-size:11.5px;color:var(--text-muted)">${esc(o.item.location)}</div>` : ''}
                            </div>
                        </button>
                    `,
                        )
                        .join('')}
                </div>
            `;
        }
    }

    container.innerHTML = `<div class="agenda-view" data-testid="gcal-schedule-view">${bodyHtml}</div>`;
    container.querySelectorAll('.agenda-row').forEach((row) => {
        row.addEventListener('click', () => {
            const occ = occs.find((o) => o.occurrenceKey === row.dataset.occKey);
            if (occ) handlers.onSelectOccurrence(occ);
        });
    });
}

export function renderTasksBoardView(container, state, handlers) {
    const tasks = state.items.filter((i) => i.kind === 'task');
    const pending = tasks.filter((t) => !t.completed);
    const done = tasks.filter((t) => t.completed);

    const renderRow = (t) => `
        <div class="task-row">
            <button type="button" data-toggle-task="${esc(t.id)}" title="Đánh dấu hoàn thành"
                    style="width:20px;height:20px;border-radius:999px;border:2px solid var(--sky-500);display:flex;align-items:center;justify-content:center;background:${t.completed ? 'var(--sky-500)' : 'transparent'};color:#fff">
                ${t.completed ? icon('check', 12) : ''}
            </button>
            <div style="flex:1;min-width:0">
                <div style="font-size:13.5px;font-weight:600" class="${t.completed ? 'line-through' : ''}">${esc(t.title)}</div>
                <div class="tabular-nums" style="font-size:11.5px;color:var(--text-muted)">${esc(t.startDate)} • ${esc(t.startTime)} – ${esc(t.endTime)}</div>
            </div>
            <button type="button" data-edit-task="${esc(t.id)}" class="btn-cancel" style="padding:5px 10px;font-size:12px">Sửa</button>
            <button type="button" data-delete-task="${esc(t.id)}" style="color:var(--rose-500);font-size:12px;font-weight:600;padding:5px 8px">Xóa</button>
        </div>
    `;

    container.innerHTML = `
        <div class="tasks-board" data-testid="gcal-tasks-board">
            <div style="max-width:760px;display:flex;flex-direction:column;gap:20px">
                <div>
                    <h2 style="margin:0 0 6px;font-size:18px;font-weight:700">Bảng Việc cần làm (Tasks)</h2>
                    <form id="quick-task-form" style="display:flex;gap:8px;margin-top:10px">
                        <input type="text" id="quick-task-input" class="field-input" style="flex:1" placeholder="Thêm nhanh việc cần làm rồi nhấn Enter..." />
                        <button type="submit" class="btn-save">Thêm việc</button>
                    </form>
                </div>

                <div>
                    <div style="font-size:12.5px;font-weight:700;color:var(--text-secondary);margin-bottom:8px">Chưa hoàn thành (${pending.length})</div>
                    ${pending.length ? pending.map(renderRow).join('') : '<div style="font-size:12.5px;color:var(--text-muted);padding:12px 0">Tất cả việc cần làm đã hoàn thành!</div>'}
                </div>

                <div>
                    <div style="font-size:12.5px;font-weight:700;color:var(--emerald-600);margin-bottom:8px">Đã hoàn thành (${done.length})</div>
                    ${done.length ? done.map(renderRow).join('') : '<div style="font-size:12.5px;color:var(--text-muted);padding:8px 0">Chưa có việc nào hoàn thành.</div>'}
                </div>
            </div>
        </div>
    `;

    container.querySelector('#quick-task-form')?.addEventListener('submit', (e) => {
        e.preventDefault();
        const input = container.querySelector('#quick-task-input');
        const val = input.value.trim();
        if (val) {
            handlers.onQuickAddTask(val);
            input.value = '';
        }
    });

    container.querySelectorAll('[data-toggle-task]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const task = tasks.find((t) => t.id === btn.dataset.toggleTask);
            if (task) handlers.onToggleTaskComplete(task.id, task.startDate);
        });
    });

    container.querySelectorAll('[data-edit-task]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const task = tasks.find((t) => t.id === btn.dataset.editTask);
            if (task) handlers.onEditItem(task);
        });
    });

    container.querySelectorAll('[data-delete-task]').forEach((btn) => {
        btn.addEventListener('click', () => handlers.onDeleteItem(btn.dataset.deleteTask));
    });
}

export function renderSearchResultsView(container, state, handlers) {
    const q = state.searchQuery.trim().toLowerCase();
    const matched = state.items
        .filter(
            (it) =>
                it.title.toLowerCase().includes(q) ||
                (it.description || '').toLowerCase().includes(q) ||
                (it.location || '').toLowerCase().includes(q) ||
                (it.guests || []).some((g) => g.toLowerCase().includes(q)),
        )
        .sort((a, b) => a.startDate.localeCompare(b.startDate));

    container.innerHTML = `
        <div class="search-results" data-testid="gcal-search-results">
            <div style="max-width:820px">
                <div style="font-size:13.5px;font-weight:600;color:var(--text-secondary);margin-bottom:14px">
                    Tìm thấy ${matched.length} kết quả cho &ldquo;${esc(state.searchQuery)}&rdquo;
                </div>
                ${
                    matched.length === 0
                        ? `<div style="padding:56px 0;text-align:center;color:var(--text-muted);font-size:13.5px">Không có sự kiện nào phù hợp với từ khóa của bạn.</div>`
                        : matched
                              .map((it) => {
                                  const color = resolveItemColor(it, state.calendars);
                                  return `
                            <button type="button" class="search-row" data-item-id="${esc(it.id)}">
                                <span style="width:11px;height:11px;border-radius:999px;background:${esc(color)};flex-shrink:0"></span>
                                <span class="tabular-nums" style="width:96px;font-size:12px;font-weight:600;color:var(--text-muted)">${esc(it.startDate)}</span>
                                <span class="tabular-nums" style="width:105px;font-size:12px;color:var(--text-secondary)">${esc(it.startTime)} – ${esc(it.endTime)}</span>
                                <div style="flex:1;min-width:0">
                                    <div style="font-size:13.5px;font-weight:600">${esc(it.title)}</div>
                                    ${it.location ? `<div style="font-size:11.5px;color:var(--text-muted)">${esc(it.location)}</div>` : ''}
                                </div>
                            </button>
                        `;
                              })
                              .join('')
                }
            </div>
        </div>
    `;

    container.querySelectorAll('.search-row').forEach((row) => {
        row.addEventListener('click', () => {
            const it = matched.find((x) => x.id === row.dataset.itemId);
            if (!it) return;
            handlers.onSelectOccurrence({
                occurrenceKey: `${it.id}__${it.startDate}`,
                item: it,
                occurrenceStartDate: it.startDate,
                occurrenceEndDate: it.endDate || it.startDate,
                color: resolveItemColor(it, state.calendars),
                isCompleted: Boolean(it.completed),
            });
        });
    });
}
