/**
 * Tiện ích ngày/giờ, định dạng nhãn tiếng Việt và bung lịch lặp để hiển thị trên giao diện.
 */

export const WEEKDAY_SHORT = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'];
export const WEEKDAY_HEADER = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ Nhật'];
export const WEEKDAY_FULL = ['Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy', 'Chủ Nhật'];

/**
 * Lấy thời điểm hiện tại theo đồng hồ hệ thống thực tế (hỗ trợ mốc cố định khi chạy UI Automation Test).
 */
export function getLiveNow() {
    if (typeof window !== 'undefined' && window.__FLOWPLAN_TEST_NOW__) {
        return new Date(window.__FLOWPLAN_TEST_NOW__);
    }
    return new Date();
}

export function getLiveClockState() {
    const now = getLiveNow();
    const dateStr = formatDateStr(now);
    const hours = now.getHours();
    const mins = now.getMinutes();
    const secs = now.getSeconds();
    const totalMinutes = hours * 60 + mins + secs / 60;
    const timeLabel = `${String(hours).padStart(2, '0')}:${String(mins).padStart(2, '0')}`;
    return { now, dateStr, totalMinutes, timeLabel, hours, mins };
}

export function esc(value) {
    return String(value ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

export function parseDateStr(dateStr) {
    const [y, m, d] = dateStr.split('-').map(Number);
    return new Date(y, (m || 1) - 1, d || 1);
}

export function formatDateStr(dt) {
    const y = dt.getFullYear();
    const m = String(dt.getMonth() + 1).padStart(2, '0');
    const d = String(dt.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

export function addDays(dateStr, delta) {
    const dt = parseDateStr(dateStr);
    dt.setDate(dt.getDate() + delta);
    return formatDateStr(dt);
}

export function addMonths(dateStr, delta) {
    const dt = parseDateStr(dateStr);
    const day = dt.getDate();
    dt.setDate(1);
    dt.setMonth(dt.getMonth() + delta);
    const maxDay = new Date(dt.getFullYear(), dt.getMonth() + 1, 0).getDate();
    dt.setDate(Math.min(day, maxDay));
    return formatDateStr(dt);
}

export function diffDays(aStr, bStr) {
    const a = parseDateStr(aStr);
    const b = parseDateStr(bStr);
    return Math.round((b.getTime() - a.getTime()) / (1000 * 60 * 60 * 24));
}

export function getMondayIndex(dateStr) {
    return (parseDateStr(dateStr).getDay() + 6) % 7;
}

export function getStartOfWeek(dateStr) {
    return addDays(dateStr, -getMondayIndex(dateStr));
}

export function parseTimeToMinutes(timeStr, fallback = 540) {
    if (!timeStr) return fallback;
    const [h, m] = timeStr.split(':').map(Number);
    if (Number.isNaN(h) || Number.isNaN(m)) return fallback;
    return h * 60 + m;
}

export function minutesToTimeStr(totalMins) {
    const clamped = Math.max(0, Math.min(23 * 60 + 59, Math.round(totalMins)));
    const h = Math.floor(clamped / 60);
    const m = clamped % 60;
    return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
}

export function formatDurationLabel(mins) {
    const h = Math.floor(mins / 60);
    const m = mins % 60;
    if (h > 0 && m > 0) return `${h}g${m < 10 ? '0' + m : m}`;
    if (h > 0) return `${h}g`;
    return `${m}p`;
}

export function formatHoursText(mins) {
    const h = Math.floor(mins / 60);
    const m = mins % 60;
    if (h > 0 && m > 0) return `${h}g ${m}p`;
    if (h > 0) return `${h} giờ`;
    return `${m} phút`;
}

export function getRecurrenceLabel(freq, startDate) {
    const dt = parseDateStr(startDate);
    const weekday = WEEKDAY_FULL[getMondayIndex(startDate)];
    switch (freq) {
        case 'daily':
            return 'Hằng ngày';
        case 'weekly':
            return `Hằng tuần vào ${weekday}`;
        case 'weekdays':
            return 'Mọi ngày trong tuần (Thứ 2 – Thứ 6)';
        case 'monthly':
            return `Hằng tháng vào ngày ${dt.getDate()}`;
        case 'yearly':
            return `Hằng năm vào ngày ${dt.getDate()} tháng ${dt.getMonth() + 1}`;
        default:
            return 'Không lặp lại';
    }
}

export function formatHeaderPeriodTitle(viewMode, selectedDate) {
    const dt = parseDateStr(selectedDate);
    const m = dt.getMonth() + 1;
    const y = dt.getFullYear();

    if (viewMode === 'year') return `${y}`;
    if (viewMode === 'day') return `${dt.getDate()} tháng ${m}, ${y}`;
    if (viewMode === 'week') {
        const startStr = getStartOfWeek(selectedDate);
        const endStr = addDays(startStr, 6);
        const sDt = parseDateStr(startStr);
        const eDt = parseDateStr(endStr);
        const sm = sDt.getMonth() + 1;
        const em = eDt.getMonth() + 1;
        if (sDt.getFullYear() !== eDt.getFullYear()) {
            return `Thg ${sm} ${sDt.getFullYear()} – Thg ${em} ${eDt.getFullYear()}`;
        }
        if (sm !== em) return `Tháng ${sm} – Tháng ${em}, ${y}`;
        return `Tháng ${sm}, ${y}`;
    }
    return `Tháng ${m}, ${y}`;
}

export function resolveItemColor(item, calendars) {
    if (item.colorOverride) return item.colorOverride;
    const cal = calendars.find((c) => c.id === item.calendarId);
    return cal ? cal.color : '#0284C7';
}

export function expandItemsInRange(items, calendars, rangeStart, rangeEnd) {
    const visibleIds = new Set(calendars.filter((c) => c.visible).map((c) => c.id));
    const results = [];

    for (const item of items) {
        if (!visibleIds.has(item.calendarId)) continue;
        const endDate = item.endDate || item.startDate;
        const spanDays = Math.max(0, diffDays(item.startDate, endDate));
        const color = resolveItemColor(item, calendars);

        const excluded = Array.isArray(item.excludedDates) ? item.excludedDates : [];

        if (!item.recurrence || item.recurrence === 'none') {
            if (endDate >= rangeStart && item.startDate <= rangeEnd) {
                if (excluded.length === 0 || spanDays === 0) {
                    if (!excluded.includes(item.startDate)) {
                        results.push({
                            occurrenceKey: `${item.id}__${item.startDate}`,
                            item,
                            occurrenceStartDate: item.startDate,
                            occurrenceEndDate: endDate,
                            color,
                            isCompleted: Boolean(item.completed),
                        });
                    }
                } else {
                    let cur = item.startDate < rangeStart ? rangeStart : item.startDate;
                    const last = endDate > rangeEnd ? rangeEnd : endDate;
                    let guard = 0;
                    while (cur <= last && guard < 366) {
                        guard++;
                        if (!excluded.includes(cur)) {
                            results.push({
                                occurrenceKey: `${item.id}__${cur}`,
                                item,
                                occurrenceStartDate: cur,
                                occurrenceEndDate: cur,
                                color,
                                isCompleted: (item.completedDates || []).includes(cur) || Boolean(item.completed),
                            });
                        }
                        cur = addDays(cur, 1);
                    }
                }
            }
            continue;
        }

        const hardEnd = item.recurrenceUntil && item.recurrenceUntil < rangeEnd ? item.recurrenceUntil : rangeEnd;
        if (item.startDate > hardEnd) continue;

        const searchFrom = addDays(rangeStart, -spanDays);
        const iterStart = item.startDate > searchFrom ? item.startDate : searchFrom;
        const baseDt = parseDateStr(item.startDate);
        const baseDow = baseDt.getDay();
        const baseDom = baseDt.getDate();
        const baseMonth = baseDt.getMonth();

        let curStr = iterStart;
        let safety = 0;
        while (curStr <= hardEnd && safety < 500) {
            safety++;
            const curDt = parseDateStr(curStr);
            let matches = false;
            if (item.recurrence === 'daily') matches = true;
            else if (item.recurrence === 'weekly') matches = curDt.getDay() === baseDow;
            else if (item.recurrence === 'weekdays') matches = curDt.getDay() >= 1 && curDt.getDay() <= 5;
            else if (item.recurrence === 'monthly') matches = curDt.getDate() === baseDom;
            else if (item.recurrence === 'yearly')
                matches = curDt.getMonth() === baseMonth && curDt.getDate() === baseDom;

            if (matches && !excluded.includes(curStr)) {
                const occEnd = addDays(curStr, spanDays);
                if (occEnd >= rangeStart && curStr <= rangeEnd) {
                    const isCompleted = (item.completedDates || []).includes(curStr) || Boolean(item.completed);
                    results.push({
                        occurrenceKey: `${item.id}__${curStr}`,
                        item,
                        occurrenceStartDate: curStr,
                        occurrenceEndDate: occEnd,
                        color,
                        isCompleted,
                    });
                }
            }
            curStr = addDays(curStr, 1);
        }
    }

    return results;
}

/**
 * Xuất danh sách lịch sang định dạng chuẩn iCalendar (.ics) tương thích Google / Apple / Outlook Calendar.
 */
export function exportItemsToIcs(items = []) {
    const escapeIcs = (str) =>
        String(str || '')
            .replace(/\\/g, '\\\\')
            .replace(/\n/g, '\\n')
            .replace(/,/g, '\\,')
            .replace(/;/g, '\\;');

    const toIcsDateTime = (dateStr, timeStr) => {
        const cleanDate = (dateStr || '2026-12-01').replace(/-/g, '');
        const cleanTime = (timeStr || '09:00').replace(':', '') + '00';
        return `${cleanDate}T${cleanTime}`;
    };

    const lines = [
        'BEGIN:VCALENDAR',
        'VERSION:2.0',
        'PRODID:-//FlowPlan Studio//Personal Schedule//VI',
        'CALSCALE:GREGORIAN',
        'METHOD:PUBLISH',
    ];

    for (const it of items) {
        lines.push('BEGIN:VEVENT');
        lines.push(`UID:${escapeIcs(it.id || crypto.randomUUID())}@flowplan.local`);
        lines.push(`SUMMARY:${escapeIcs(it.title)}`);
        lines.push(`DTSTART:${toIcsDateTime(it.startDate, it.startTime)}`);
        lines.push(`DTEND:${toIcsDateTime(it.endDate || it.startDate, it.endTime)}`);
        if (it.location) lines.push(`LOCATION:${escapeIcs(it.location)}`);
        if (it.description) lines.push(`DESCRIPTION:${escapeIcs(it.description)}`);
        if (it.recurrence && it.recurrence !== 'none') {
            const rruleMap = {
                daily: 'FREQ=DAILY',
                weekly: 'FREQ=WEEKLY',
                weekdays: 'FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR',
                monthly: 'FREQ=MONTHLY',
                yearly: 'FREQ=YEARLY',
            };
            if (rruleMap[it.recurrence]) {
                const untilPart = it.recurrenceUntil ? `;UNTIL=${it.recurrenceUntil.replace(/-/g, '')}T235959` : '';
                lines.push(`RRULE:${rruleMap[it.recurrence]}${untilPart}`);
            }
        }
        lines.push('END:VEVENT');
    }

    lines.push('END:VCALENDAR');
    return lines.join('\r\n');
}

/**
 * Đọc tệp .ics tiêu chuẩn thành mảng đối tượng CalendarItem để nhập vào Backend.
 */
export function parseIcsText(icsText, defaultCalendarId = 'cal-personal') {
    const blocks = String(icsText || '')
        .split(/BEGIN:VEVENT/i)
        .slice(1);
    const parsed = [];

    const parseIcsDt = (raw) => {
        const clean = String(raw || '')
            .trim()
            .replace(/Z$/i, '');
        const m = clean.match(/^(\d{4})(\d{2})(\d{2})(?:T(\d{2})(\d{2}))?/);
        if (!m) return null;
        return {
            dateStr: `${m[1]}-${m[2]}-${m[3]}`,
            timeStr: m[4] && m[5] ? `${m[4]}:${m[5]}` : null,
        };
    };

    for (const rawBlock of blocks) {
        const block = rawBlock.split(/END:VEVENT/i)[0] || '';
        const unfolded = block.replace(/\r?\n[ \t]/g, '');
        const lines = unfolded.split(/\r?\n/);
        const fields = {};
        for (const line of lines) {
            const idx = line.indexOf(':');
            if (idx === -1) continue;
            const key = line.slice(0, idx).split(';')[0].trim().toUpperCase();
            const val = line
                .slice(idx + 1)
                .trim()
                .replace(/\\n/g, '\n')
                .replace(/\\,/g, ',')
                .replace(/\\;/g, ';');
            fields[key] = val;
        }
        if (!fields.SUMMARY) continue;
        const dtStart = parseIcsDt(fields.DTSTART);
        const dtEnd = parseIcsDt(fields.DTEND);
        const startDate = dtStart?.dateStr || formatDateStr(getLiveNow());
        const endDate = dtEnd?.dateStr && dtEnd.dateStr >= startDate ? dtEnd.dateStr : startDate;
        const startTime = dtStart?.timeStr || '09:00';
        let endTime = dtEnd?.timeStr || '10:00';
        if (parseTimeToMinutes(endTime, 600) <= parseTimeToMinutes(startTime, 540)) {
            endTime = minutesToTimeStr(Math.min(23 * 60 + 55, parseTimeToMinutes(startTime, 540) + 60));
        }

        parsed.push({
            kind: 'event',
            title: fields.SUMMARY,
            calendarId: defaultCalendarId,
            allDay: !dtStart?.timeStr,
            startDate,
            endDate,
            startTime,
            endTime,
            recurrence: 'none',
            location: fields.LOCATION || '',
            description: fields.DESCRIPTION || '',
            reminders: [15],
        });
    }
    return parsed;
}
