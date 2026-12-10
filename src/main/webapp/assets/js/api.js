/** Múi giờ IANA của trình duyệt (vd "Asia/Ho_Chi_Minh"), gửi khi đăng ký để server tính "hôm nay" đúng (ARCH-08). */
function browserTimeZone() {
    try {
        return Intl.DateTimeFormat().resolvedOptions().timeZone || null;
    } catch {
        return null;
    }
}

/** Gốc API v1 (ARCH-05, ARCH-11), đường dẫn tương đối để chạy được dưới mọi context path. */
const V1 = 'api/v1';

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
        if (res.status === 401 && !url.startsWith(`${V1}/auth/`)) {
            window.dispatchEvent(new CustomEvent('flowplan:unauthorized'));
        }
        if (res.status === 409) {
            // ARCH-09: bản đang sửa đã cũ (người khác / tab khác vừa lưu) -> app tải lại dữ liệu mới.
            window.dispatchEvent(new CustomEvent('flowplan:conflict'));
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
        return request(`${V1}/auth/me`);
    },

    registerAccount(fullName, email, password, rememberMe = true, baseDate = null) {
        return request(`${V1}/auth/register`, {
            method: 'POST',
            body: JSON.stringify({ fullName, email, password, rememberMe, baseDate, timeZone: browserTimeZone() }),
        });
    },

    loginAccount(email, password, rememberMe = true) {
        return request(`${V1}/auth/login`, {
            method: 'POST',
            body: JSON.stringify({ email, password, rememberMe }),
        });
    },

    logoutAccount() {
        return request(`${V1}/auth/logout`, {
            method: 'POST',
        });
    },

    /** SEC-07: thu hồi mọi phiên của tài khoản trên mọi thiết bị, kể cả máy này. */
    logoutEverywhere() {
        return request(`${V1}/auth/logout-all`, {
            method: 'POST',
        });
    },

    updateProfile(patch) {
        return request(`${V1}/auth/profile`, {
            method: 'PUT',
            body: JSON.stringify(patch),
        });
    },

    listItems(query = '') {
        const qs = query ? `?q=${encodeURIComponent(query)}` : '';
        return request(`${V1}/events${qs}`);
    },

    createItem(item) {
        return request(`${V1}/events`, {
            method: 'POST',
            body: JSON.stringify(item),
        });
    },

    /** Gửi kèm `version` của bản đã đọc: server trả 409 nếu bản đang lưu đã khác (ARCH-09). */
    updateItem(id, item) {
        return request(`${V1}/events/${encodeURIComponent(id)}`, {
            method: 'PUT',
            body: JSON.stringify(item),
        });
    },

    /** Bỏ riêng buổi ngày `date` khỏi chuỗi lặp / sự kiện nhiều ngày. */
    excludeOccurrence(id, date) {
        return request(`${V1}/events/${encodeURIComponent(id)}/exclusions`, {
            method: 'POST',
            body: JSON.stringify({ date }),
        });
    },

    /** Khôi phục buổi đã bỏ (Hoàn tác). */
    restoreOccurrence(id, date) {
        return request(`${V1}/events/${encodeURIComponent(id)}/exclusions/${encodeURIComponent(date)}`, {
            method: 'DELETE',
        });
    },

    moveOrResizeItem(id, startDate, startTime, endTime, originDate = null) {
        const body = { startDate, startTime, endTime };
        if (originDate) body.originDate = originDate;
        return request(`${V1}/events/${encodeURIComponent(id)}/move`, {
            method: 'POST',
            body: JSON.stringify(body),
        });
    },

    duplicateItem(id, occurrenceStartDate, occurrenceEndDate) {
        return request(`${V1}/events/${encodeURIComponent(id)}/duplicate`, {
            method: 'POST',
            body: JSON.stringify({ occurrenceStartDate, occurrenceEndDate }),
        });
    },

    toggleTaskComplete(id, occurrenceDate) {
        return request(`${V1}/events/${encodeURIComponent(id)}/toggle-complete`, {
            method: 'POST',
            body: JSON.stringify({ occurrenceDate }),
        });
    },

    deleteItem(id) {
        return request(`${V1}/events/${encodeURIComponent(id)}`, {
            method: 'DELETE',
        });
    },

    resetDemoData(baseDate = null) {
        return request(`${V1}/events/reset`, {
            method: 'POST',
            body: JSON.stringify(baseDate ? { baseDate } : {}),
        });
    },

    listCalendars() {
        return request(`${V1}/calendars`);
    },

    createCalendar(name, color) {
        return request(`${V1}/calendars`, {
            method: 'POST',
            body: JSON.stringify({ name, color }),
        });
    },

    updateCalendarColor(id, color) {
        return request(`${V1}/calendars/${encodeURIComponent(id)}/color`, {
            method: 'PUT',
            body: JSON.stringify({ color }),
        });
    },

    deleteCalendar(id) {
        return request(`${V1}/calendars/${encodeURIComponent(id)}`, {
            method: 'DELETE',
        });
    },

    toggleCalendarVisibility(id) {
        return request(`${V1}/calendars/${encodeURIComponent(id)}/toggle-visibility`, {
            method: 'POST',
        });
    },

    /**
     * @param baseDate ngày hôm nay, mốc cho "thứ X", "ngày mai"... (BUG-01)
     * @param defaultDate ngày dùng khi câu không nói ngày nào (ngày đang xem)
     */
    parseNaturalSchedule(text, baseDate, defaultDate) {
        return request(`${V1}/assistant/parse`, {
            method: 'POST',
            body: JSON.stringify({ text, baseDate, defaultDate }),
        });
    },

    getWeeklyInsights(date) {
        return request(`${V1}/assistant/insights?date=${encodeURIComponent(date)}`);
    },

    getFreeSlots(date, duration, period) {
        return request(
            `${V1}/assistant/free-slots?date=${encodeURIComponent(date)}&duration=${duration}&period=${encodeURIComponent(period)}`,
        );
    },

    /** Gỡ xung đột 1 chạm: dời sự kiện sang khung giờ gợi ý (cùng route với kéo thả). */
    resolveConflict(itemId, dateStr, startTime, endTime) {
        return this.moveOrResizeItem(itemId, dateStr, startTime, endTime);
    },
};
