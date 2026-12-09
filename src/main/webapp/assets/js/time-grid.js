import {
    WEEKDAY_HEADER,
    WEEKDAY_SHORT,
    addDays,
    esc,
    expandItemsInRange,
    formatDurationLabel,
    getLiveClockState,
    getStartOfWeek,
    minutesToTimeStr,
    parseDateStr,
    parseTimeToMinutes,
} from './calendar-engine.js?v=20261207-1';
import { icon } from './icons.js?v=20261207-1';
import {
    animateLandedCard,
    bindSmoothCardHover,
    capturePillState,
    createFloatingDragCard,
    mountSlidingPill,
    prefersReducedMotion,
    tweenFromTo,
} from './motion.js?v=20261207-5';

const DENSITY_OPTIONS = [
    { id: 'compact', label: 'Nhỏ', hourHeight: 54 },
    { id: 'comfortable', label: 'Vừa', hourHeight: 74 },
    { id: 'spacious', label: 'Lớn', hourHeight: 98 },
];

const EARLY_CUTOFF_HOUR = 6;
let lastScrollTop = null;
let activeGridCtrl = null;

/**
 * Sắp xếp các thẻ lịch trình trong cùng một ngày theo dạng SỔ DỌC (Vertical Cascading Deck):
 * - Mọi thẻ có bề ngang BẰNG NHAU 100% cột (không chia đôi/thu hẹp bề ngang).
 * - Khi hai thẻ bắt đầu trùng hoặc quá sát nhau (< 28px), thẻ sau tự dịch dọc nhẹ xuống
 *   để lộ phần đầu tiêu đề của thẻ trước, giúp nhìn rõ và rê chuột vào được từng thẻ.
 * - Tính chính xác khoảng trống dọc nhìn thấy (visibleHeightPx) để phân bổ thông tin theo đúng thứ tự ưu tiên.
 */
function layoutDayEventsVertical(timedItems, gridStartMins, hourHeight) {
    const sorted = [...timedItems].sort(
        (a, b) => a.startMins - b.startMins || b.endMins - b.startMins - (a.endMins - a.startMins),
    );

    const HEADER_PEEK_PX = 28;
    const placed = [];

    for (let i = 0; i < sorted.length; i++) {
        const ev = sorted[i];
        const clampedStart = Math.max(gridStartMins, ev.startMins);
        const rawTopPx = ((clampedStart - gridStartMins) / 60) * hourHeight + 2;
        const slotHeightPx = Math.max(26, ((ev.endMins - clampedStart) / 60) * hourHeight - 4);

        let visualTopPx = rawTopPx;
        if (i > 0) {
            const prev = placed[i - 1];
            const overlapsPrev = ev.startMins < prev.endMins;
            if (overlapsPrev && visualTopPx < prev.visualTopPx + HEADER_PEEK_PX) {
                visualTopPx = prev.visualTopPx + HEADER_PEEK_PX;
            }
        }

        placed.push({
            ...ev,
            visualTopPx,
            slotHeightPx,
            visibleHeightPx: slotHeightPx,
        });
    }

    // Tính phần chiều cao thực sự nhìn thấy của mỗi thẻ trước khi thẻ kế tiếp sổ xuống đè lên
    for (let i = 0; i < placed.length - 1; i++) {
        const cur = placed[i];
        const next = placed[i + 1];
        const curBottom = cur.visualTopPx + cur.slotHeightPx;
        if (next.visualTopPx < curBottom) {
            cur.visibleHeightPx = Math.max(26, next.visualTopPx - cur.visualTopPx);
        }
    }

    return placed;
}

export function renderTimeGridView(container, state, handlers) {
    const mode = state.viewMode === 'day' ? 'day' : 'week';
    const hourHeight = DENSITY_OPTIONS.find((d) => d.id === state.gridDensity)?.hourHeight ?? 74;
    const startHour = state.showEarlyHours ? 0 : EARLY_CUTOFF_HOUR;
    const gridStartMins = startHour * 60;
    const totalHours = 24 - startHour;

    const weekStart = getStartOfWeek(state.selectedDate);
    const colDates = mode === 'day' ? [state.selectedDate] : Array.from({ length: 7 }, (_, i) => addDays(weekStart, i));

    const occs = expandItemsInRange(state.items, state.calendars, colDates[0], colDates[colDates.length - 1]);
    const occByKey = new Map();

    const colsHtmlHeader = colDates
        .map((dStr) => {
            const dt = parseDateStr(dStr);
            const wdIdx = (dt.getDay() + 6) % 7;
            const isToday = dStr === state.todayStr;
            const isWeekend = wdIdx >= 5;
            return `
            <button type="button" class="day-header-btn ${isToday ? 'today' : ''} ${isWeekend ? 'weekend' : ''}" data-select-date="${dStr}">
                <span class="day-wd"><span class="wd-full">${WEEKDAY_HEADER[wdIdx]}</span><span class="wd-short">${WEEKDAY_SHORT[wdIdx]}</span></span>
                <span class="day-num tabular-nums ${isToday ? 'today-badge' : ''}">${dt.getDate()}</span>
            </button>
        `;
        })
        .join('');

    let axisHtml = '';
    for (let h = startHour; h < 24; h++) {
        const idx = h - startHour;
        const styleTop = h === startHour ? 'top:10px' : `top:calc(${idx} * var(--hour-h))`;
        axisHtml += `<div class="time-axis-label tabular-nums" style="${styleTop}">${String(h).padStart(2, '0')}:00</div>`;
    }

    const hourLinesHtml = Array.from(
        { length: totalHours },
        (_, idx) => `<div class="hour-line" style="top:calc(${idx} * var(--hour-h))"></div>`,
    ).join('');

    const liveClock = getLiveClockState();
    const nowMinutes = liveClock.totalMinutes;
    const showNowLine = nowMinutes >= gridStartMins && nowMinutes <= 24 * 60;
    const nowHoursOffset = (nowMinutes - gridStartMins) / 60;
    const nowTop = nowHoursOffset * hourHeight;

    const allDayOccs = occs.filter((o) => Boolean(o.item.allDay));
    const timedOccs = occs.filter((o) => !o.item.allDay);

    const allDayRowHtml =
        allDayOccs.length > 0
            ? `
        <div class="allday-row" style="grid-template-columns:var(--gutter-w, 64px) repeat(${colDates.length}, minmax(0, 1fr))">
            <div class="timegrid-gutter-cell">Cả ngày</div>
            ${colDates
                .map((dStr) => {
                    const list = allDayOccs.filter((o) => o.occurrenceStartDate <= dStr && dStr <= o.occurrenceEndDate);
                    return `
                    <div class="allday-cell">
                        ${list
                            .map(
                                (o) => `
                            <button type="button" class="allday-chip" data-allday-key="${esc(o.occurrenceKey)}"
                                    style="background:${esc(o.color)}">${esc(o.item.title)}</button>
                        `,
                            )
                            .join('')}
                    </div>
                `;
                })
                .join('')}
        </div>
    `
            : '';

    const dayItemsByCol = new Map();

    const colsBodyHtml = colDates
        .map((dStr) => {
            const dayItems = timedOccs
                .filter((o) => o.occurrenceStartDate <= dStr && dStr <= o.occurrenceEndDate)
                .map((o) => {
                    const s = parseTimeToMinutes(o.item.startTime, 540);
                    const e = Math.max(s + 15, parseTimeToMinutes(o.item.endTime, s + 60));
                    return { occ: o, startMins: s, endMins: e };
                })
                .filter((x) => x.endMins > gridStartMins);

            dayItemsByCol.set(dStr, dayItems);
            const laidOut = layoutDayEventsVertical(dayItems, gridStartMins, hourHeight);

            const cardsHtml = laidOut
                .map((ev, evIdx) => {
                    const { occ, startMins, endMins, visualTopPx, slotHeightPx, visibleHeightPx } = ev;
                    const key = `${dStr}__${occ.occurrenceKey}`;
                    occByKey.set(key, { occ, colDate: dStr, startMins, endMins });

                    const durationMins = Math.max(15, endMins - startMins);

                    // Sổ dọc: thẻ sau xếp nối tầng lên phần đuôi thẻ trước (z tăng theo thứ tự thời gian)
                    // -> cả đầu thẻ trước lẫn thẻ sau đều lộ rõ 100% bề ngang; rê chuột vào thẻ nào nổi lên z-50 bung hết chi tiết
                    const baseZ = 15 + evIdx;

                    const isTask = occ.item.kind === 'task';
                    const checkBtn = isTask
                        ? `<button type="button" class="task-check-btn ${occ.isCompleted ? 'done' : ''}" data-event-control="true" data-task-toggle="${esc(occ.item.id)}" data-occ-date="${dStr}" title="Đánh dấu hoàn thành">${occ.isCompleted ? icon('check', 10) : ''}</button>`
                        : '';

                    const cal = state.calendars.find((c) => c.id === occ.item.calendarId);
                    const firstReminder =
                        Array.isArray(occ.item.reminders) && occ.item.reminders.length > 0
                            ? occ.item.reminders[0]
                            : null;
                    const guestCount = Array.isArray(occ.item.guests) ? occ.item.guests.length : 0;

                    // 3 trường CỐ ĐỊNH LUÔN HIỆN:
                    //   1. Tiêu đề (luôn hiện)
                    //   2. Thời gian (luôn hiện)
                    //   3. Địa điểm (luôn hiện nếu lịch có địa điểm)
                    // Các trường còn lại giữ nguyên logic phân bổ động theo khoảng trống bề dọc thực tế (visibleHeightPx):
                    //   4. Tag Bộ lịch / Lặp / Meet
                    //   5. Mô tả chi tiết (1..3 dòng)
                    //   6. Khách mời & Nhắc nhở
                    const hasLocation = Boolean(occ.item.location);
                    const isShortSlot = visibleHeightPx < 74;
                    const headEstimatedPx = isShortSlot ? 26 : 34;
                    let remPx = visibleHeightPx - headEstimatedPx - 8;

                    // Trừ phần không gian đã dùng cho Thời gian & Địa điểm (luôn hiện)
                    remPx -= 20; // Thời gian
                    if (hasLocation) remPx -= 18; // Địa điểm

                    const hasTag = Boolean(cal);
                    const showTag = hasTag && remPx >= 19;
                    if (showTag) remPx -= 22;

                    const hasDesc = Boolean(occ.item.description);
                    const descLines = hasDesc && remPx >= 16 ? Math.min(3, Math.floor(remPx / 15)) : 0;
                    if (descLines > 0) remPx -= descLines * 15 + 4;

                    const hasExtraMeta = guestCount > 0 || firstReminder !== null;
                    const showExtraMeta = hasExtraMeta && remPx >= 17;

                    const headIcons =
                        occ.item.videoLink || (occ.item.recurrence && occ.item.recurrence !== 'none')
                            ? `
                <span class="event-head-icons ${isShortSlot ? 'is-compact-hidden' : ''}" style="display:${isShortSlot ? 'none' : 'inline-flex'};align-items:center;gap:4px;opacity:0.9;flex-shrink:0">
                    ${occ.item.videoLink ? icon('video', 12) : ''}
                    ${occ.item.recurrence && occ.item.recurrence !== 'none' ? icon('repeat', 12) : ''}
                </span>
            `
                            : '';

                    // Tiêu đề, Thời gian, Địa điểm: AUTO HIỆN (không gắn hide-at-rest)
                    const locationHtml = hasLocation
                        ? `<div class="event-meta" style="display:flex;align-items:center;gap:4px">${icon('mapPin', 11)}<span>${esc(occ.item.location)}</span></div>`
                        : '';

                    // Tag, Mô tả, Khách mời & Nhắc nhở: giữ logic ẩn nếu thiếu khoảng trống dọc, tự bung khi rê chuột
                    const tagHtml = hasTag
                        ? `<div class="event-tag-row ${showTag ? '' : 'hide-at-rest'}">
                        <span class="event-cal-pill" style="--pill-color:${esc(occ.color)}">${esc(cal.name)}</span>
                        ${occ.item.recurrence && occ.item.recurrence !== 'none' ? `<span class="event-sub-tag">Lặp</span>` : ''}
                        ${occ.item.videoLink ? `<span class="event-sub-tag">Meet</span>` : ''}
                   </div>`
                        : '';

                    const descHtml = hasDesc
                        ? `<div class="event-desc ${descLines > 0 ? '' : 'hide-at-rest'}" style="${descLines > 0 ? `-webkit-line-clamp:${descLines}` : ''}">${esc(occ.item.description)}</div>`
                        : '';

                    const metaBits = [];
                    if (guestCount > 0) metaBits.push(`${guestCount} khách`);
                    if (firstReminder !== null)
                        metaBits.push(firstReminder === 0 ? 'Nhắc đúng giờ' : `Nhắc ${firstReminder}p`);
                    const extraMetaHtml = hasExtraMeta
                        ? `<div class="event-footer-bar ${showExtraMeta ? '' : 'hide-at-rest'}"><span class="tabular-nums">${esc(metaBits.join(' • '))}</span></div>`
                        : '';

                    // Thẻ ngắn (< 64px) cho phép tự vừa khít 3 dòng cố định (Tiêu đề + Giờ + Địa điểm) không bị cắt chữ; thẻ dài khóa đúng chiều cao khung giờ
                    const minAutoHeight = hasLocation ? 62 : 46;
                    const restH = slotHeightPx < minAutoHeight ? '' : `${slotHeightPx}px`;
                    const restMinH = `${slotHeightPx}px`;
                    const heightRule =
                        slotHeightPx < minAutoHeight
                            ? `min-height:${slotHeightPx}px`
                            : `height:${slotHeightPx}px;min-height:${slotHeightPx}px`;
                    const cardSizeClass = isShortSlot ? 'tier-compact' : 'tier-rich';

                    return `
                <div class="event-card ${cardSizeClass}"
                     data-gcal-event="true"
                     data-testid="gcal-event-${esc(occ.item.id)}"
                     data-card-key="${esc(key)}"
                     data-rest-height="${restH}"
                     data-rest-min-height="${restMinH}"
                     style="top:${visualTopPx}px;${heightRule};left:4px;width:calc(100% - 8px);z-index:${baseZ}">
                    <div class="event-card-head" style="background:${esc(occ.color)}">
                        <div class="event-card-title-row">
                            ${checkBtn}
                            <div class="event-card-title ${occ.isCompleted ? 'line-through' : ''}">${esc(occ.item.title)}</div>
                        </div>
                        ${headIcons}
                    </div>
                    <div class="event-card-body">
                        <div class="event-card-time tabular-nums">
                            <span class="event-dot" style="background:${esc(occ.color)}"></span>
                            <span>${esc(occ.item.startTime)} – ${esc(occ.item.endTime)}</span>
                            <span style="font-size:10px;font-weight:600;color:var(--text-muted);margin-left:auto">${formatDurationLabel(durationMins)}</span>
                        </div>
                        ${locationHtml}
                        ${tagHtml}
                        ${descHtml}
                        ${extraMetaHtml}
                    </div>
                    <div class="event-resize-handle" data-event-control="true" data-resize-key="${esc(key)}" title="Kéo để thay đổi giờ kết thúc"></div>
                </div>
            `;
                })
                .join('');

            return `
            <div class="time-col ${dStr === state.todayStr ? 'today-col' : ''}"
                 data-testid="timegrid-col-${dStr}"
                 data-col-date="${dStr}"
                 style="height:calc(var(--total-hours) * var(--hour-h))">
                ${hourLinesHtml}
                ${
                    dStr === state.todayStr && showNowLine
                        ? `<div class="now-line" data-testid="gcal-now-line" style="--now-offset:${nowHoursOffset.toFixed(4)};top:calc(var(--now-offset) * var(--hour-h))">
                           <span class="now-time-badge tabular-nums">${liveClock.timeLabel}</span>
                       </div>`
                        : ''
                }
                ${cardsHtml}
            </div>
        `;
        })
        .join('');

    // Cột tóm tắt chế độ Ngày (Daily Studio Panel)
    const dailyPanelHtml = mode === 'day' ? buildDailyStudioPanel(state, occs) : '';

    capturePillState('grid-density', container.querySelector('.density-group'));

    container.innerHTML = `
        <div class="timegrid-wrap" data-testid="gcal-timegrid-${mode}">
            <div class="timegrid-main">
                <div class="timegrid-sticky">
                    <div class="timegrid-days-row" style="grid-template-columns:var(--gutter-w, 64px) repeat(${colDates.length}, minmax(0, 1fr))">
                        <div class="timegrid-gutter-cell">GMT+7</div>
                        ${colsHtmlHeader}
                    </div>
                    ${allDayRowHtml}
                    <div class="night-bar-row">
                        <div class="timegrid-gutter-cell">00–06</div>
                        <div class="night-bar-content">
                            <button type="button" class="btn-early-hours ${state.showEarlyHours ? 'is-open' : ''}" data-testid="btn-toggle-early-hours">
                                <span class="early-icon-dot">${icon('moon', 12)}</span>
                                <span class="early-title"><span class="early-title-full">Khung giờ đêm (00:00 – 06:00)</span><span class="early-title-short">Giờ đêm 00–06</span></span>
                                <span class="early-action-chip">
                                    ${state.showEarlyHours ? `Thu gọn ${icon('chevronUp', 12)}` : `Mở rộng ${icon('chevronDown', 12)}`}
                                </span>
                            </button>
                            <div class="density-control" data-testid="grid-density-control">
                                <span class="density-label">Cỡ lưới</span>
                                <div class="density-group">
                                    ${DENSITY_OPTIONS.map(
                                        (opt) => `
                                        <button type="button" data-testid="grid-density-${opt.id}" data-density="${opt.id}"
                                                class="${state.gridDensity === opt.id ? 'active' : ''}">${opt.label}</button>
                                    `,
                                    ).join('')}
                                </div>
                            </div>
                        </div>
                    </div>
                </div>

                <div class="timegrid-scroll" id="timegrid-scroll">
                    <div class="timegrid-body" style="--hour-h:${hourHeight}px;--total-hours:${totalHours}">
                        <div class="time-axis" style="height:calc(var(--total-hours) * var(--hour-h))">${axisHtml}</div>
                        <div class="time-columns" id="timegrid-columns" style="grid-template-columns:repeat(${colDates.length}, minmax(0, 1fr))">
                            ${colsBodyHtml}
                        </div>
                    </div>
                </div>
            </div>
            ${dailyPanelHtml}
        </div>
    `;

    // Khôi phục hoặc tự động cuộn mượt tới gần vạch giờ hiện tại thực tế
    const scrollEl = container.querySelector('#timegrid-scroll');
    if (scrollEl) {
        if (lastScrollTop !== null) {
            scrollEl.scrollTop = lastScrollTop;
        } else if (!window.__FLOWPLAN_TEST_NOW__ && colDates.includes(state.todayStr) && showNowLine) {
            scrollEl.scrollTop = Math.max(0, nowTop - 165);
        } else {
            scrollEl.scrollTop = hourHeight * (state.showEarlyHours ? 7.5 : 1.6);
        }
        scrollEl.addEventListener('scroll', () => {
            lastScrollTop = scrollEl.scrollTop;
        });
    }

    container.querySelectorAll('[data-allday-key]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const occ = allDayOccs.find((o) => o.occurrenceKey === btn.dataset.alldayKey);
            if (occ) handlers.onSelectOccurrence(occ);
        });
    });

    // Gắn sự kiện click nút tiêu đề ngày, mở rộng giờ đêm, cỡ lưới
    container.querySelectorAll('[data-select-date]').forEach((btn) => {
        btn.addEventListener('click', () => handlers.onSelectDate(btn.dataset.selectDate));
    });

    container.querySelector('[data-testid="btn-toggle-early-hours"]')?.addEventListener('click', () => {
        const curH = activeGridCtrl ? activeGridCtrl.liveHourHeight : hourHeight;
        const curScroll = scrollEl ? scrollEl.scrollTop : 0;
        if (!state.showEarlyHours) {
            lastScrollTop = curScroll <= 90 ? 0 : curScroll + EARLY_CUTOFF_HOUR * curH;
        } else {
            lastScrollTop = Math.max(0, curScroll - EARLY_CUTOFF_HOUR * curH);
        }
        handlers.onToggleEarlyHours();
        const nextBody = container.querySelector('.timegrid-body');
        if (nextBody) {
            tweenFromTo(
                nextBody,
                { opacity: 0.72, y: state.showEarlyHours ? -18 : 14 },
                { opacity: 1, y: 0 },
                { duration: 0.28, ease: 'expo.out', clearProps: 'transform,opacity' },
            );
        }
    });

    container.querySelectorAll('[data-density]').forEach((btn) => {
        btn.addEventListener('click', () => handlers.onChangeGridDensity(btn.dataset.density));
    });

    // Nút đánh dấu hoàn thành Task trực tiếp trên thẻ
    container.querySelectorAll('[data-task-toggle]').forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            handlers.onToggleTaskComplete(btn.dataset.taskToggle, btn.dataset.occDate);
        });
    });

    // Tương tác kéo chuột (Tạo mới / Dời lịch / Giãn thời lượng)
    const columnsContainer = container.querySelector('#timegrid-columns');
    const pointerCtx = {
        hourHeight,
        gridStartMins,
        handlers,
    };
    bindGridPointerInteractions(container, columnsContainer, scrollEl, colDates, occByKey, pointerCtx);

    // Lưu tham chiếu DOM trực tiếp để co giãn cỡ lưới mượt 60fps tại chỗ mà không phá hủy DOM
    if (activeGridCtrl?.cancelAnim) {
        activeGridCtrl.cancelAnim();
    }
    if (activeGridCtrl?.resizeObserver) {
        activeGridCtrl.resizeObserver.disconnect();
    }
    const wrapEl = container.querySelector('.timegrid-wrap');
    const stickyEl = container.querySelector('.timegrid-sticky');
    const bodyEl = container.querySelector('.timegrid-body');
    const densityGroupEl = container.querySelector('.density-group');

    const syncScrollbarGutter = () => {
        if (!stickyEl || !scrollEl || !bodyEl) return;
        const sbw = Math.max(0, scrollEl.getBoundingClientRect().width - bodyEl.getBoundingClientRect().width);
        stickyEl.style.setProperty('--grid-sbw', `${sbw.toFixed(2)}px`);
    };
    syncScrollbarGutter();
    let resizeObserver = null;
    if (typeof ResizeObserver === 'function' && scrollEl && bodyEl) {
        resizeObserver = new ResizeObserver(syncScrollbarGutter);
        resizeObserver.observe(scrollEl);
        resizeObserver.observe(bodyEl);
    }
    const colBindings = colDates.map((dStr) => {
        const colEl = container.querySelector(`[data-col-date="${dStr}"]`);
        const cardMap = new Map();
        colEl?.querySelectorAll('.event-card').forEach((cardEl) => {
            cardMap.set(cardEl.dataset.cardKey, {
                cardEl,
                headEl: cardEl.querySelector('.event-card-head'),
                titleEl: cardEl.querySelector('.event-card-title'),
                headIconsEl: cardEl.querySelector('.event-head-icons'),
                tagRowEl: cardEl.querySelector('.event-tag-row'),
                descEl: cardEl.querySelector('.event-desc'),
                footerEl: cardEl.querySelector('.event-footer-bar'),
            });
        });
        return { dStr, dayItems: dayItemsByCol.get(dStr) || [], cardMap };
    });

    activeGridCtrl = {
        wrapEl,
        bodyEl,
        scrollEl,
        densityGroupEl,
        gridStartMins,
        colBindings,
        pointerCtx,
        liveHourHeight: hourHeight,
        cancelAnim: null,
        resizeObserver,
    };

    // Con trượt FLIP cho nút Cỡ lưới (Nhỏ / Vừa / Lớn) + bung mượt chi tiết thẻ khi rê chuột
    mountSlidingPill('grid-density', densityGroupEl, 'button.active', 'pill-compact');
    bindSmoothCardHover(container);

    // Phản hồi hạ cánh êm cho thẻ sự kiện vừa được kéo thả / giãn thời lượng
    if (state.lastLandedSlot) {
        const { itemId, dateStr, startTime, endTime } = state.lastLandedSlot;
        const colEl = container.querySelector(`[data-col-date="${dateStr}"]`);
        if (colEl) {
            let landedEl = colEl.querySelector(`[data-testid="gcal-event-${CSS.escape(itemId)}"]`);
            if (!landedEl) {
                colEl.querySelectorAll('.event-card').forEach((el) => {
                    const meta = occByKey.get(el.dataset.cardKey);
                    if (meta && meta.occ.item.startTime === startTime && meta.occ.item.endTime === endTime) {
                        landedEl = el;
                    }
                });
            }
            if (landedEl) {
                const landedMeta = occByKey.get(landedEl.dataset.cardKey);
                animateLandedCard(landedEl, landedMeta?.occ?.color || '#0EA5E9');
            }
        }
    }
}

/**
 * Co giãn mượt mà tại chỗ (60fps) toàn bộ lưới giờ, vạch chia giờ, dây giờ hiện tại và các thẻ lịch
 * khi người dùng chuyển đổi Cỡ lưới (Nhỏ / Vừa / Lớn), đồng thời ghim cố định khung giờ đang nhìn.
 */
export function animateTimeGridDensity(container, state, nextDensity) {
    if (!activeGridCtrl || !container || !activeGridCtrl.wrapEl || !container.contains(activeGridCtrl.wrapEl)) {
        return false;
    }

    const { bodyEl, scrollEl, densityGroupEl, gridStartMins, colBindings, pointerCtx } = activeGridCtrl;
    if (!bodyEl) return false;

    const toH = DENSITY_OPTIONS.find((d) => d.id === nextDensity)?.hourHeight ?? 74;
    if (activeGridCtrl.cancelAnim) {
        activeGridCtrl.cancelAnim();
    }
    const fromH = activeGridCtrl.liveHourHeight || toH;
    pointerCtx.hourHeight = toH;

    if (densityGroupEl) {
        capturePillState('grid-density', densityGroupEl);
        densityGroupEl.querySelectorAll('[data-density]').forEach((btn) => {
            btn.classList.toggle('active', btn.dataset.density === nextDensity);
        });
        mountSlidingPill('grid-density', densityGroupEl, 'button.active', 'pill-compact');
    }

    const viewportH = scrollEl ? scrollEl.clientHeight : 0;
    const anchorOffset = Math.min(180, viewportH * 0.32);
    const startScroll = scrollEl ? scrollEl.scrollTop : 0;
    const focalHours = (startScroll + anchorOffset) / Math.max(1, fromH);

    const clamp01 = (v) => (v <= 0 ? 0 : v >= 1 ? 1 : v);
    const smoothStep = (v) => {
        const x = clamp01(v);
        return x * x * (3 - 2 * x);
    };

    const computeCardTierSpec = (occ, visibleHeightPx, refs) => {
        const hasLocation = Boolean(occ.item.location);
        const isShortSlot = visibleHeightPx < 74;
        const headEstimatedPx = isShortSlot ? 26 : 34;
        let remPx = visibleHeightPx - headEstimatedPx - 8 - 20;
        if (hasLocation) remPx -= 18;

        const showTag = Boolean(refs.tagRowEl) && remPx >= 19;
        if (showTag) remPx -= 22;

        const descLines = refs.descEl && remPx >= 16 ? Math.min(3, Math.floor(remPx / 15)) : 0;
        if (descLines > 0) remPx -= descLines * 15 + 4;

        const showExtraMeta = Boolean(refs.footerEl) && remPx >= 17;

        return {
            minAutoHeight: hasLocation ? 62 : 46,
            isShortSlot,
            showHeadIcons: Boolean(refs.headIconsEl) && !isShortSlot,
            showTag,
            descLines,
            showDesc: descLines > 0,
            showExtraMeta,
        };
    };

    const commitFinalCardState = (refs, ev, spec) => {
        const { cardEl, headEl, titleEl, headIconsEl, tagRowEl, descEl, footerEl } = refs;
        const slotH = ev.slotHeightPx;
        const minPx = `${slotH.toFixed(2)}px`;

        cardEl.style.top = `${ev.visualTopPx.toFixed(2)}px`;
        if (slotH < spec.minAutoHeight) {
            cardEl.style.height = '';
            cardEl.style.minHeight = minPx;
            cardEl.dataset.restHeight = '';
        } else {
            cardEl.style.height = minPx;
            cardEl.style.minHeight = minPx;
            cardEl.dataset.restHeight = minPx;
        }
        cardEl.dataset.restMinHeight = minPx;

        cardEl.classList.toggle('tier-compact', spec.isShortSlot);
        cardEl.classList.toggle('tier-rich', !spec.isShortSlot);

        if (headEl) headEl.style.height = '';
        if (titleEl) titleEl.style.webkitLineClamp = '';

        if (headIconsEl) {
            headIconsEl.style.display = spec.showHeadIcons ? 'inline-flex' : 'none';
            headIconsEl.style.opacity = '0.9';
            headIconsEl.style.transform = '';
            delete headIconsEl._morphAlpha;
        }
        if (tagRowEl) {
            tagRowEl.classList.toggle('hide-at-rest', !spec.showTag);
            tagRowEl.style.opacity = '';
            tagRowEl.style.transform = '';
            delete tagRowEl._morphAlpha;
        }
        if (descEl) {
            descEl.classList.toggle('hide-at-rest', !spec.showDesc);
            descEl.style.webkitLineClamp = spec.descLines > 0 ? String(spec.descLines) : '';
            descEl.style.opacity = '';
            descEl.style.transform = '';
            delete descEl._morphAlpha;
        }
        if (footerEl) {
            footerEl.classList.toggle('hide-at-rest', !spec.showExtraMeta);
            footerEl.style.opacity = '';
            footerEl.style.transform = '';
            delete footerEl._morphAlpha;
        }
    };

    bodyEl.classList.remove('is-morphing-density');

    if (prefersReducedMotion() || Math.abs(toH - fromH) < 0.5) {
        activeGridCtrl.liveHourHeight = toH;
        bodyEl.style.setProperty('--hour-h', `${toH.toFixed(3)}px`);
        for (let c = 0; c < colBindings.length; c++) {
            const { dStr, dayItems, cardMap } = colBindings[c];
            if (dayItems.length === 0) continue;
            const laidOut = layoutDayEventsVertical(dayItems, gridStartMins, toH);
            for (let i = 0; i < laidOut.length; i++) {
                const ev = laidOut[i];
                const refs = cardMap.get(`${dStr}__${ev.occ.occurrenceKey}`);
                if (!refs) continue;
                commitFinalCardState(refs, ev, computeCardTierSpec(ev.occ, ev.visibleHeightPx, refs));
            }
        }
        if (scrollEl) {
            const nextScroll = Math.max(0, focalHours * toH - anchorOffset);
            scrollEl.scrollTop = nextScroll;
            lastScrollTop = nextScroll;
        }
        return true;
    }

    // Bước 1: Đo chiều cao thực tế & trạng thái hiển thị hiện tại của toàn bộ thẻ trước khi biến đổi
    const cardPlans = [];
    for (let c = 0; c < colBindings.length; c++) {
        const { dStr, dayItems, cardMap } = colBindings[c];
        if (dayItems.length === 0) continue;
        const startLaidOut = layoutDayEventsVertical(dayItems, gridStartMins, fromH);
        const endLaidOut = layoutDayEventsVertical(dayItems, gridStartMins, toH);
        for (let i = 0; i < endLaidOut.length; i++) {
            const startEv = startLaidOut[i];
            const endEv = endLaidOut[i];
            const refs = cardMap.get(`${dStr}__${endEv.occ.occurrenceKey}`);
            if (!refs || !startEv) continue;

            const { cardEl, headEl, headIconsEl, tagRowEl, descEl, footerEl } = refs;
            const wasShortSlot = cardEl.classList.contains('tier-compact');
            const wasHeadIcons = Boolean(headIconsEl) && headIconsEl.style.display !== 'none';
            const wasTag = Boolean(tagRowEl) && !tagRowEl.classList.contains('hide-at-rest');
            const wasDesc = Boolean(descEl) && !descEl.classList.contains('hide-at-rest');
            const wasDescLines = wasDesc ? parseInt(descEl.style.webkitLineClamp, 10) || 2 : 0;
            const wasFooter = Boolean(footerEl) && !footerEl.classList.contains('hide-at-rest');

            cardPlans.push({
                colIdx: c,
                evIdx: i,
                refs,
                startEv,
                endEv,
                targetSpec: computeCardTierSpec(endEv.occ, endEv.visibleHeightPx, refs),
                fromCardH: cardEl.offsetHeight,
                fromHeadH: headEl ? headEl.offsetHeight : 0,
                toCardH: 0,
                toHeadH: 0,
                wasShortSlot,
                wasDescLines,
                startAlphas: {
                    icons: wasHeadIcons ? (headIconsEl._morphAlpha ?? 0.9) : 0,
                    tag: wasTag ? (tagRowEl._morphAlpha ?? 1) : 0,
                    desc: wasDesc ? (descEl._morphAlpha ?? 1) : 0,
                    footer: wasFooter ? (footerEl._morphAlpha ?? 1) : 0,
                },
                tracks: [],
            });
        }
    }

    // Bước 2: Tạm áp trạng thái đích (chưa vẽ ra màn hình) để đo chính xác chiều cao đích thực tế
    bodyEl.style.setProperty('--hour-h', `${toH.toFixed(3)}px`);
    for (let k = 0; k < cardPlans.length; k++) {
        const plan = cardPlans[k];
        commitFinalCardState(plan.refs, plan.endEv, plan.targetSpec);
    }

    // Bước 3: Đọc gộp một lượt chiều cao đích của thẻ & phần đầu thẻ (không gây layout thrashing)
    for (let k = 0; k < cardPlans.length; k++) {
        const plan = cardPlans[k];
        plan.toCardH = plan.refs.cardEl.offsetHeight;
        plan.toHeadH = plan.refs.headEl ? plan.refs.headEl.offsetHeight : 0;
    }

    // Bước 4: Khôi phục khung hình 0 và mở sẵn các dòng chuyển tiếp để trượt/mờ dần đồng bộ theo độ mở của thẻ
    bodyEl.style.setProperty('--hour-h', `${fromH.toFixed(3)}px`);
    for (let k = 0; k < cardPlans.length; k++) {
        const plan = cardPlans[k];
        const { refs, startEv, targetSpec, wasShortSlot, wasDescLines, startAlphas } = plan;
        const { cardEl, headEl, titleEl, headIconsEl, tagRowEl, descEl, footerEl } = refs;

        cardEl.classList.toggle('tier-compact', wasShortSlot);
        cardEl.classList.toggle('tier-rich', !wasShortSlot);
        cardEl.style.top = `${startEv.visualTopPx.toFixed(2)}px`;
        cardEl.style.height = `${plan.fromCardH.toFixed(2)}px`;
        cardEl.style.minHeight = `${plan.fromCardH.toFixed(2)}px`;

        if (headEl && Math.abs(plan.toHeadH - plan.fromHeadH) > 0.5) {
            headEl.style.height = `${plan.fromHeadH.toFixed(2)}px`;
        }
        if (titleEl && !wasShortSlot && targetSpec.isShortSlot) {
            titleEl.style.webkitLineClamp = '2';
        }

        const candidates = [
            {
                el: headIconsEl,
                kind: 'icons',
                fromA: startAlphas.icons,
                toA: targetSpec.showHeadIcons ? 0.9 : 0,
                shiftPx: 3,
            },
            { el: tagRowEl, kind: 'row', fromA: startAlphas.tag, toA: targetSpec.showTag ? 1 : 0, shiftPx: 6 },
            { el: descEl, kind: 'desc', fromA: startAlphas.desc, toA: targetSpec.showDesc ? 1 : 0, shiftPx: 7 },
            { el: footerEl, kind: 'row', fromA: startAlphas.footer, toA: targetSpec.showExtraMeta ? 1 : 0, shiftPx: 6 },
        ];

        const revealing = [];
        const hiding = [];

        for (let m = 0; m < candidates.length; m++) {
            const item = candidates[m];
            if (!item.el) continue;
            const activeDuringMorph = item.fromA > 0.001 || item.toA > 0.001;
            if (item.kind === 'icons') {
                item.el.style.display = activeDuringMorph ? 'inline-flex' : 'none';
            } else {
                item.el.classList.toggle('hide-at-rest', !activeDuringMorph);
                if (item.kind === 'desc' && activeDuringMorph) {
                    const maxLines = Math.max(wasDescLines, targetSpec.descLines, 1);
                    item.el.style.webkitLineClamp = String(maxLines);
                }
            }

            if (Math.abs(item.toA - item.fromA) > 0.01) {
                if (item.toA > item.fromA) revealing.push(item);
                else hiding.push(item);
            } else if (activeDuringMorph) {
                item.el.style.opacity = item.kind === 'icons' ? '0.9' : '1';
                item.el.style.transform = '';
                item.el._morphAlpha = item.toA;
            }
        }

        revealing.forEach((tr, rIdx) => {
            plan.tracks.push({
                ...tr,
                mode: 'reveal',
                pStart: Math.min(0.48, 0.12 + rIdx * 0.14),
                pSpan: Math.max(0.46, 0.72 - rIdx * 0.05),
            });
        });

        hiding.reverse().forEach((tr, hIdx) => {
            plan.tracks.push({
                ...tr,
                mode: 'hide',
                pStart: Math.min(0.22, hIdx * 0.08),
                pSpan: 0.48,
            });
        });
    }

    const applyMorphProgress = (p) => {
        const curH = fromH + (toH - fromH) * p;
        activeGridCtrl.liveHourHeight = curH;
        bodyEl.style.setProperty('--hour-h', `${curH.toFixed(3)}px`);

        const laidOutByCol = new Array(colBindings.length);
        for (let c = 0; c < colBindings.length; c++) {
            const { dayItems } = colBindings[c];
            if (dayItems.length > 0) {
                laidOutByCol[c] = layoutDayEventsVertical(dayItems, gridStartMins, curH);
            }
        }

        for (let k = 0; k < cardPlans.length; k++) {
            const plan = cardPlans[k];
            const { cardEl, headEl } = plan.refs;
            const liveEv = laidOutByCol[plan.colIdx]?.[plan.evIdx];
            if (liveEv) {
                cardEl.style.top = `${liveEv.visualTopPx.toFixed(2)}px`;
            }

            const curCardH = plan.fromCardH + (plan.toCardH - plan.fromCardH) * p;
            const hPx = `${curCardH.toFixed(2)}px`;
            cardEl.style.height = hPx;
            cardEl.style.minHeight = hPx;

            if (headEl && Math.abs(plan.toHeadH - plan.fromHeadH) > 0.5) {
                const curHeadH = plan.fromHeadH + (plan.toHeadH - plan.fromHeadH) * p;
                headEl.style.height = `${curHeadH.toFixed(2)}px`;
            }

            for (let tIdx = 0; tIdx < plan.tracks.length; tIdx++) {
                const tr = plan.tracks[tIdx];
                const u = smoothStep((p - tr.pStart) / tr.pSpan);
                const alpha = tr.fromA + (tr.toA - tr.fromA) * u;
                const dy = tr.mode === 'reveal' ? (1 - u) * tr.shiftPx : -u * 4;
                tr.el.style.opacity = alpha.toFixed(3);
                tr.el.style.transform = Math.abs(dy) < 0.05 ? '' : `translateY(${dy.toFixed(2)}px)`;
                tr.el._morphAlpha = alpha;
            }
        }

        if (scrollEl) {
            const nextScroll = Math.max(0, focalHours * curH - anchorOffset);
            scrollEl.scrollTop = nextScroll;
            lastScrollTop = nextScroll;
        }
    };

    applyMorphProgress(0);
    void bodyEl.offsetHeight;
    bodyEl.classList.add('is-morphing-density');
    for (let k = 0; k < cardPlans.length; k++) {
        const plan = cardPlans[k];
        plan.refs.cardEl.classList.toggle('tier-compact', plan.targetSpec.isShortSlot);
        plan.refs.cardEl.classList.toggle('tier-rich', !plan.targetSpec.isShortSlot);
    }

    const finishMorph = () => {
        bodyEl.classList.remove('is-morphing-density');
        activeGridCtrl.liveHourHeight = toH;
        bodyEl.style.setProperty('--hour-h', `${toH.toFixed(3)}px`);
        for (let k = 0; k < cardPlans.length; k++) {
            const plan = cardPlans[k];
            commitFinalCardState(plan.refs, plan.endEv, plan.targetSpec);
        }
        if (scrollEl) {
            const nextScroll = Math.max(0, focalHours * toH - anchorOffset);
            scrollEl.scrollTop = nextScroll;
            lastScrollTop = nextScroll;
        }
        if (activeGridCtrl) activeGridCtrl.cancelAnim = null;
    };

    let rafId = 0;
    const startTs = performance.now();
    const durMs = 380;
    const tick = (now) => {
        const rawT = Math.min(1, Math.max(0, (now - startTs) / durMs));
        const eased = 1 - Math.pow(1 - rawT, 3.4);
        if (rawT < 1) {
            applyMorphProgress(eased);
            rafId = requestAnimationFrame(tick);
        } else {
            finishMorph();
        }
    };
    rafId = requestAnimationFrame(tick);
    activeGridCtrl.cancelAnim = () => cancelAnimationFrame(rafId);

    return true;
}

/**
 * Cập nhật trực tiếp vị trí dây cam & nhãn giờ hiện tại theo thời gian thực mà không cần render lại toàn bộ lưới.
 */
export function updateLiveNowLineInDom(container, state) {
    if (!container) return;
    const todayCol = container.querySelector(`[data-col-date="${state.todayStr}"]`);
    if (!todayCol) return;

    const startHour = state.showEarlyHours ? 0 : EARLY_CUTOFF_HOUR;
    const gridStartMins = startHour * 60;
    const liveClock = getLiveClockState();
    const showNowLine = liveClock.totalMinutes >= gridStartMins && liveClock.totalMinutes <= 24 * 60;
    const nowHoursOffset = (liveClock.totalMinutes - gridStartMins) / 60;

    let lineEl = todayCol.querySelector('.now-line');
    if (!showNowLine) {
        if (lineEl) lineEl.remove();
        return;
    }
    if (!lineEl) {
        lineEl = document.createElement('div');
        lineEl.className = 'now-line';
        lineEl.setAttribute('data-testid', 'gcal-now-line');
        lineEl.innerHTML = `<span class="now-time-badge tabular-nums"></span>`;
        todayCol.appendChild(lineEl);
    }
    lineEl.style.setProperty('--now-offset', nowHoursOffset.toFixed(4));
    lineEl.style.top = 'calc(var(--now-offset) * var(--hour-h))';
    const badgeEl = lineEl.querySelector('.now-time-badge');
    if (badgeEl) badgeEl.textContent = liveClock.timeLabel;
}

function buildDailyStudioPanel(state, occs) {
    const dayOccs = occs
        .filter((o) => o.occurrenceStartDate <= state.selectedDate && state.selectedDate <= o.occurrenceEndDate)
        .sort((a, b) => a.item.startTime.localeCompare(b.item.startTime));

    const totalMins = dayOccs.reduce((acc, o) => {
        const s = parseTimeToMinutes(o.item.startTime, 540);
        const e = Math.max(s + 15, parseTimeToMinutes(o.item.endTime, s + 60));
        return acc + (e - s);
    }, 0);

    return `
        <aside class="daily-studio-panel" data-testid="daily-studio-panel">
            <div class="daily-card">
                <div style="font-size:11px;font-weight:700;color:var(--sky-600);text-transform:uppercase">Tóm tắt trong ngày</div>
                <div style="font-size:20px;font-weight:700;margin-top:4px" class="tabular-nums">${esc(state.selectedDate)}</div>
                <div style="font-size:12px;color:var(--text-secondary);margin-top:6px">
                    ${dayOccs.length} mục lịch • Tổng ${formatDurationLabel(totalMins)}
                </div>
            </div>
            <div class="daily-card" style="display:flex;flex-direction:column;gap:8px">
                <div style="font-size:12px;font-weight:700">Lịch trình chi tiết</div>
                ${
                    dayOccs.length === 0
                        ? `<div style="font-size:12px;color:var(--text-muted)">Ngày này hiện đang trống lịch.</div>`
                        : dayOccs
                              .map(
                                  (o) => `
                        <div style="padding:8px 10px;border-radius:12px;background:var(--bg-subtle);border-left:3px solid ${esc(o.color)}">
                            <div style="font-size:12px;font-weight:600">${esc(o.item.title)}</div>
                            <div class="tabular-nums" style="font-size:11px;color:var(--text-muted)">${esc(o.item.startTime)} – ${esc(o.item.endTime)}</div>
                        </div>
                    `,
                              )
                              .join('')
                }
            </div>
        </aside>
    `;
}

function bindGridPointerInteractions(container, columnsContainer, scrollEl, colDates, occByKey, ctx) {
    const { gridStartMins, handlers } = ctx;

    const startSession = (session) => {
        let ghost = null;
        let floatingPreview = null;
        const originScrollTop = scrollEl ? scrollEl.scrollTop : 0;

        const updateGhost = () => {
            if (!session.hasMoved) return;
            const hourHeight = ctx.hourHeight;
            const targetCol = container.querySelector(`[data-col-date="${session.currentDateStr}"]`);
            if (!targetCol) return;
            const isNewGhost = !ghost;
            if (!ghost) {
                ghost = document.createElement('div');
                ghost.className = 'drag-ghost tabular-nums';
            }
            if (ghost.parentElement !== targetCol) {
                targetCol.appendChild(ghost);
            }
            const top = ((Math.max(gridStartMins, session.currentStartMins) - gridStartMins) / 60) * hourHeight;
            const height = Math.max(24, ((session.currentEndMins - session.currentStartMins) / 60) * hourHeight);
            ghost.style.top = `${top}px`;
            ghost.style.height = `${height}px`;
            ghost.textContent = `${minutesToTimeStr(session.currentStartMins)} – ${minutesToTimeStr(session.currentEndMins)}`;
            if (isNewGhost) {
                tweenFromTo(ghost, { opacity: 0.25, scale: 0.97 }, { opacity: 1, scale: 1 }, { duration: 0.15 });
            }
        };

        const cleanup = () => {
            window.removeEventListener('pointermove', onMove);
            window.removeEventListener('pointerup', onUp);
            window.removeEventListener('pointercancel', cleanup);
            if (floatingPreview) {
                floatingPreview.destroy();
                floatingPreview = null;
            }
            if (ghost && ghost.parentElement) ghost.parentElement.removeChild(ghost);
            if (session.cardEl) session.cardEl.classList.remove('dragging');
        };

        const onMove = (e) => {
            const dx = e.clientX - session.startX;
            const currentScrollTop = scrollEl ? scrollEl.scrollTop : 0;
            const dy = e.clientY - session.startY + (currentScrollTop - originScrollTop);
            if (!session.hasMoved && Math.hypot(dx, dy) > 5) {
                session.hasMoved = true;
                if (session.cardEl) {
                    session.cardEl.classList.add('dragging');
                    if (session.type === 'move') {
                        floatingPreview = createFloatingDragCard(session.cardEl, session.startX, session.startY);
                    }
                }
            }
            if (!session.hasMoved) return;

            const hourHeight = ctx.hourHeight;
            const deltaMins = Math.round(((dy / hourHeight) * 60) / 15) * 15;

            if (session.type === 'create') {
                const targetEnd = Math.max(
                    gridStartMins + 30,
                    Math.min(23 * 60 + 55, session.originStartMins + deltaMins),
                );
                if (targetEnd >= session.originStartMins) {
                    session.currentStartMins = session.originStartMins;
                    session.currentEndMins = Math.max(session.originStartMins + 30, targetEnd);
                } else {
                    session.currentStartMins = Math.max(gridStartMins, targetEnd);
                    session.currentEndMins = session.originStartMins + 30;
                }
            } else if (session.type === 'move') {
                const dur = Math.max(15, session.originEndMins - session.originStartMins);
                const maxStart = Math.max(0, 23 * 60 + 55 - dur);
                const nextStart = Math.max(0, Math.min(maxStart, session.originStartMins + deltaMins));
                session.currentStartMins = nextStart;
                session.currentEndMins = nextStart + dur;

                if (columnsContainer && colDates.length > 1) {
                    const rect = columnsContainer.getBoundingClientRect();
                    const colWidth = rect.width / colDates.length;
                    const idx = Math.max(
                        0,
                        Math.min(colDates.length - 1, Math.floor((e.clientX - rect.left) / colWidth)),
                    );
                    session.currentDateStr = colDates[idx];
                }
            } else if (session.type === 'resize') {
                session.currentEndMins = Math.max(
                    session.originStartMins + 15,
                    Math.min(23 * 60 + 55, session.originEndMins + deltaMins),
                );
            }

            updateGhost();
            if (floatingPreview) {
                floatingPreview.move(
                    e.clientX,
                    e.clientY,
                    `${minutesToTimeStr(session.currentStartMins)} – ${minutesToTimeStr(session.currentEndMins)}`,
                );
            }
        };

        const onUp = () => {
            cleanup();

            if (session.type === 'create') {
                handlers.onQuickCreateSlot(
                    session.currentDateStr,
                    minutesToTimeStr(session.currentStartMins),
                    minutesToTimeStr(Math.min(23 * 60 + 55, session.currentEndMins)),
                );
            } else if ((session.type === 'move' || session.type === 'resize') && session.hasMoved) {
                const finalEndMins = Math.min(23 * 60 + 55, session.currentEndMins);
                const hasActualSlotChange =
                    session.currentDateStr !== session.originDate ||
                    session.currentStartMins !== session.originStartMins ||
                    finalEndMins !== session.originEndMins;

                if (hasActualSlotChange) {
                    handlers.onMoveOrResizeItem(
                        session.itemId,
                        session.currentDateStr,
                        minutesToTimeStr(session.currentStartMins),
                        minutesToTimeStr(finalEndMins),
                        session.originDate,
                    );
                }
            } else if (session.type === 'move' && !session.hasMoved && session.occ) {
                handlers.onSelectOccurrence(session.occ);
            }
        };

        window.addEventListener('pointermove', onMove);
        window.addEventListener('pointerup', onUp);
        window.addEventListener('pointercancel', cleanup);
    };

    // 1. Kéo chuột trên vùng giờ trống -> Tạo mới (trên màn hình cảm ứng: cho phép vuốt cuộn tự nhiên, chạm nhanh để tạo sự kiện)
    container.querySelectorAll('.time-col').forEach((colEl) => {
        colEl.addEventListener('pointerdown', (e) => {
            if (e.button !== 0) return;
            if (e.target.closest('[data-gcal-event="true"]')) return;
            const rect = colEl.getBoundingClientRect();
            const relY = Math.max(0, e.clientY - rect.top);
            const snapped = Math.floor(((relY / ctx.hourHeight) * 60) / 30) * 30;
            const startMins = Math.max(gridStartMins, Math.min(23 * 60, gridStartMins + snapped));

            if (e.pointerType === 'touch') {
                const downX = e.clientX;
                const downY = e.clientY;
                const downTs = performance.now();
                const onTouchUp = (upEv) => {
                    window.removeEventListener('pointerup', onTouchUp);
                    window.removeEventListener('pointercancel', onTouchCancel);
                    if (
                        Math.hypot(upEv.clientX - downX, upEv.clientY - downY) < 10 &&
                        performance.now() - downTs < 380
                    ) {
                        handlers.onQuickCreateSlot(
                            colEl.dataset.colDate,
                            minutesToTimeStr(startMins),
                            minutesToTimeStr(Math.min(23 * 60 + 55, startMins + 60)),
                        );
                    }
                };
                const onTouchCancel = () => {
                    window.removeEventListener('pointerup', onTouchUp);
                    window.removeEventListener('pointercancel', onTouchCancel);
                };
                window.addEventListener('pointerup', onTouchUp);
                window.addEventListener('pointercancel', onTouchCancel);
                return;
            }

            startSession({
                type: 'create',
                originStartMins: startMins,
                originEndMins: Math.min(23 * 60 + 55, startMins + 60),
                originDate: colEl.dataset.colDate,
                currentDateStr: colEl.dataset.colDate,
                currentStartMins: startMins,
                currentEndMins: Math.min(23 * 60 + 55, startMins + 60),
                startX: e.clientX,
                startY: e.clientY,
                hasMoved: false,
            });
        });
    });

    // 2. Kéo thẻ sự kiện -> Dời lịch (dùng đúng cột ngày colDate đang cầm kéo, KHÔNG làm dịch chuyển lịch bên trái/phải)
    container.querySelectorAll('.event-card').forEach((cardEl) => {
        cardEl.addEventListener('pointerdown', (e) => {
            if (e.button !== 0) return;
            if (e.target.closest('[data-event-control="true"]')) return;
            e.stopPropagation();
            const meta = occByKey.get(cardEl.dataset.cardKey);
            if (!meta) return;
            startSession({
                type: 'move',
                itemId: meta.occ.item.id,
                occ: meta.occ,
                cardEl,
                originStartMins: meta.startMins,
                originEndMins: meta.endMins,
                originDate: meta.colDate,
                currentDateStr: meta.colDate,
                currentStartMins: meta.startMins,
                currentEndMins: meta.endMins,
                startX: e.clientX,
                startY: e.clientY,
                hasMoved: false,
            });
        });
    });

    // 3. Kéo cạnh dưới thẻ -> Giãn thời lượng (chỉ áp dụng cho đúng cột ngày colDate đang giãn)
    container.querySelectorAll('.event-resize-handle').forEach((handleEl) => {
        handleEl.addEventListener('pointerdown', (e) => {
            if (e.button !== 0) return;
            e.stopPropagation();
            const meta = occByKey.get(handleEl.dataset.resizeKey);
            if (!meta) return;
            startSession({
                type: 'resize',
                itemId: meta.occ.item.id,
                cardEl: handleEl.closest('.event-card'),
                originStartMins: meta.startMins,
                originEndMins: meta.endMins,
                originDate: meta.colDate,
                currentDateStr: meta.colDate,
                currentStartMins: meta.startMins,
                currentEndMins: meta.endMins,
                startX: e.clientX,
                startY: e.clientY,
                hasMoved: false,
            });
        });
    });
}
