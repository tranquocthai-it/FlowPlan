import { addDays, addMonths } from '../shared/calendar-engine.js';
import { motionState, state } from './context.js';
import { view } from './view.js';

/** Điều hướng lịch: đổi chế độ xem, lùi / tiến kỳ, áp chủ đề sáng / tối. */
const VIEW_ORDER = ['day', 'week', 'month', 'year', 'schedule'];

export function applyTheme() {
    document.documentElement.classList.toggle('dark', state.isDark);
}

export function switchCalendarView(nextView) {
    const prevIdx = VIEW_ORDER.indexOf(state.viewMode);
    const nextIdx = VIEW_ORDER.indexOf(nextView);
    if (state.appMode === 'calendar' && prevIdx !== -1 && nextIdx !== -1 && prevIdx !== nextIdx) {
        motionState.pendingNavDir = nextIdx > prevIdx ? 1 : -1;
    } else {
        motionState.pendingNavDir = 0;
    }
    state.appMode = 'calendar';
    state.viewMode = nextView;
    view.all();
}

export function shiftPeriod(dir) {
    const prevMiniMonth = state.miniMonthDate.slice(0, 7);
    motionState.pendingNavDir = dir;
    if (state.viewMode === 'day') state.selectedDate = addDays(state.selectedDate, dir);
    else if (state.viewMode === 'week') state.selectedDate = addDays(state.selectedDate, dir * 7);
    else if (state.viewMode === 'month' || state.viewMode === 'schedule')
        state.selectedDate = addMonths(state.selectedDate, dir);
    else if (state.viewMode === 'year') state.selectedDate = addMonths(state.selectedDate, dir * 12);
    state.miniMonthDate = state.selectedDate;
    if (state.miniMonthDate.slice(0, 7) !== prevMiniMonth) {
        motionState.pendingMiniMonthDir = dir;
    }
    view.all();
}
