import { describe, expect, it } from 'vitest';
import { addDays, esc, expandItemsInRange, getStartOfWeek, parseTimeToMinutes } from './calendar-engine.js';

const calendars = [{ id: 'cal-work', color: '#0D9488', visible: true }];

function weekly(extra = {}) {
    return {
        id: 'evt-1',
        title: 'Họp tuần',
        calendarId: 'cal-work',
        startDate: '2026-12-01',
        endDate: '2026-12-01',
        startTime: '09:00',
        endTime: '10:00',
        recurrence: 'weekly',
        completedDates: [],
        excludedDates: [],
        ...extra,
    };
}

describe('calendar-engine (chốt hành vi trước khi chuyển chỗ, ARCH-11)', () => {
    it('esc chống chèn HTML', () => {
        expect(esc('<img src=x onerror="a">&')).toBe('&lt;img src=x onerror=&quot;a&quot;&gt;&amp;');
    });

    it('tính ngày: đầu tuần là Thứ Hai, cộng ngày qua tháng', () => {
        expect(getStartOfWeek('2026-12-03')).toBe('2026-11-30');
        expect(addDays('2026-12-30', 3)).toBe('2027-01-02');
        expect(parseTimeToMinutes('13:30')).toBe(810);
    });

    it('bung sự kiện lặp tuần, bỏ ngày đã tách', () => {
        const occ = expandItemsInRange(
            [weekly({ excludedDates: ['2026-12-08'] })],
            calendars,
            '2026-12-01',
            '2026-12-21',
        );
        expect(occ.map((o) => o.occurrenceStartDate)).toEqual(['2026-12-01', '2026-12-15']);
    });
});
