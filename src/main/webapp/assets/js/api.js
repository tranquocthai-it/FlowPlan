/** Múi giờ IANA của trình duyệt (vd "Asia/Ho_Chi_Minh"), gửi khi đăng ký để server tính "hôm nay" đúng (ARCH-08). */
function browserTimeZone() {
    try {
        return Intl.DateTimeFormat().resolvedOptions().timeZone || null;
    } catch {
        return null;
    }
}

export class ApiError extends Error {
    constructor(status, message, field = null, requestId = null) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
        this.field = field;
        this.requestId = requestId;
    }
}

async function request(url, options = {}) {
    const res = await fetch(url, {
        credentials: 'same-origin',
        ...options,
        headers: {
            'Content-Type': 'application/json',
            Accept: 'application/json, application/problem+json',
            ...(options.headers || {}),
        },
    });

    if (res.status === 204) {
        return null;
    }

    const body = await res.json().catch(() => null);
    if (!res.ok) {
        if (res.status === 401 && !url.startsWith('api/auth/')) {
            window.dispatchEvent(new CustomEvent('flowplan:unauthorized'));
        }
        // Lỗi theo RFC 9457 (application/problem+json): câu cho người dùng nằm ở `detail`.
        throw new ApiError(
            res.status,
            body?.detail || `Lỗi máy chủ (HTTP ${res.status})`,
            body?.field || null,
            body?.requestId || res.headers.get('X-Request-Id'),
        );
    }
    return body;
}

export const api = {
    getMe() {
        return request('api/auth/me');
    },

    registerAccount(fullName, email, password, rememberMe = true, baseDate = null) {
        return request('api/auth/register', {
            method: 'POST',
            body: JSON.stringify({ fullName, email, password, rememberMe, baseDate, timeZone: browserTimeZone() }),
        });
    },

    loginAccount(email, password, rememberMe = true) {
        return request('api/auth/login', {
            method: 'POST',
            body: JSON.stringify({ email, password, rememberMe }),
        });
    },

    logoutAccount() {
        return request('api/auth/logout', {
            method: 'POST',
        });
    },

    updateProfile(patch) {
        return request('api/auth/profile', {
            method: 'PUT',
            body: JSON.stringify(patch),
        });
    },

    listItems(query = '') {
        const qs = query ? `?q=${encodeURIComponent(query)}` : '';
        return request(`api/events${qs}`);
    },

    createItem(item) {
        return request('api/events', {
            method: 'POST',
            body: JSON.stringify(item),
        });
    },

    updateItem(id, item) {
        return request(`api/events/${encodeURIComponent(id)}`, {
            method: 'PUT',
            body: JSON.stringify(item),
        });
    },

    moveOrResizeItem(id, startDate, startTime, endTime, originDate = null) {
        const body = { startDate, startTime, endTime };
        if (originDate) body.originDate = originDate;
        return request(`api/events/${encodeURIComponent(id)}/move`, {
            method: 'POST',
            body: JSON.stringify(body),
        });
    },

    duplicateItem(id, occurrenceStartDate, occurrenceEndDate) {
        return request(`api/events/${encodeURIComponent(id)}/duplicate`, {
            method: 'POST',
            body: JSON.stringify({ occurrenceStartDate, occurrenceEndDate }),
        });
    },

    toggleTaskComplete(id, occurrenceDate) {
        return request(`api/events/${encodeURIComponent(id)}/toggle-complete`, {
            method: 'POST',
            body: JSON.stringify({ occurrenceDate }),
        });
    },

    deleteItem(id) {
        return request(`api/events/${encodeURIComponent(id)}`, {
            method: 'DELETE',
        });
    },

    resetDemoData(baseDate = null) {
        return request('api/events/reset', {
            method: 'POST',
            body: JSON.stringify(baseDate ? { baseDate } : {}),
        });
    },

    listCalendars() {
        return request('api/calendars');
    },

    createCalendar(name, color) {
        return request('api/calendars', {
            method: 'POST',
            body: JSON.stringify({ name, color }),
        });
    },

    updateCalendarColor(id, color) {
        return request(`api/calendars/${encodeURIComponent(id)}/color`, {
            method: 'PUT',
            body: JSON.stringify({ color }),
        });
    },

    deleteCalendar(id) {
        return request(`api/calendars/${encodeURIComponent(id)}`, {
            method: 'DELETE',
        });
    },

    toggleCalendarVisibility(id) {
        return request(`api/calendars/${encodeURIComponent(id)}/toggle`, {
            method: 'POST',
        });
    },

    /**
     * @param baseDate ngày hôm nay, mốc cho "thứ X", "ngày mai"... (BUG-01)
     * @param defaultDate ngày dùng khi câu không nói ngày nào (ngày đang xem)
     */
    parseNaturalSchedule(text, baseDate, defaultDate) {
        return request('api/schedule/parse', {
            method: 'POST',
            body: JSON.stringify({ text, baseDate, defaultDate }),
        });
    },

    getWeeklyInsights(date) {
        return request(`api/schedule/insights?date=${encodeURIComponent(date)}`);
    },

    getFreeSlots(date, duration, period) {
        return request(
            `api/schedule/free-slots?date=${encodeURIComponent(date)}&duration=${duration}&period=${encodeURIComponent(period)}`,
        );
    },

    resolveConflict(itemId, dateStr, startTime, endTime) {
        return request('api/schedule/resolve-conflict', {
            method: 'POST',
            body: JSON.stringify({ itemId, dateStr, startTime, endTime }),
        });
    },
};
