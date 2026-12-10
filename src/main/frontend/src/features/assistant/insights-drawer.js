import { api } from '../../shared/api/client.js';
import { esc, formatHoursText } from '../../shared/calendar-engine.js';
import { icon } from '../../shared/ui/icons.js';
import { dyn, setHtml } from '../../shared/ui/dom.js';
import { animateInsightsContent, capturePillState, mountSlidingPill } from '../../shared/ui/motion.js';

/** Ngăn Trợ lý Quỹ Thời Gian: Time DNA của tuần và khe rảnh (`/api/v1/assistant/insights`, `/free-slots`). */
let wasInsightsOpen = false;
let insightsReqSeq = 0;

export async function renderInsightsDrawer(drawerEl, state, handlers) {
    if (!drawerEl) return;
    drawerEl.classList.remove('hidden');

    let innerEl = drawerEl.querySelector('#insights-drawer-inner');
    if (!innerEl) {
        innerEl = document.createElement('div');
        innerEl.id = 'insights-drawer-inner';
        innerEl.className = 'insights-drawer-inner';
        drawerEl.innerHTML = '';
        drawerEl.appendChild(innerEl);
    }

    if (!state.isInsightsOpen) {
        wasInsightsOpen = false;
        drawerEl.classList.add('is-closed');
        return;
    }

    const justOpened = !wasInsightsOpen;
    wasInsightsOpen = true;
    const seq = ++insightsReqSeq;

    const tab = state.insightsTab;
    const duration = state.slotDuration;
    const period = state.slotPeriod;

    // Tạo khung tĩnh (header + tabs + body) một lần và giữ nguyên khi đóng/mở hoặc đổi tab
    if (!innerEl.querySelector('#insights-body')) {
        innerEl.innerHTML = `
            <div class="drawer-header">
                <div class="drawer-title">
                    <span class="icon-badge-sky">${icon('sparkles', 13)}</span>
                    <span>Trợ lý Quỹ Thời Gian</span>
                </div>
                <button type="button" class="icon-btn icon-btn-28" id="btn-close-insights">${icon('x', 14)}</button>
            </div>
            <div class="drawer-tabs">
                <div class="drawer-tabs-inner">
                    <button type="button" data-testid="insights-tab-dna" class="${tab === 'dna' ? 'active' : ''}">Time DNA tuần</button>
                    <button type="button" data-testid="insights-tab-slots" class="${tab === 'slots' ? 'active' : ''}">Tìm khe rảnh</button>
                </div>
            </div>
            <div class="drawer-body" id="insights-body">
                <div class="muted-12">Đang phân tích từ Java Backend...</div>
            </div>
        `;
    } else {
        capturePillState('insights-tabs', innerEl.querySelector('.drawer-tabs-inner'));
        innerEl.querySelector('[data-testid="insights-tab-dna"]')?.classList.toggle('active', tab === 'dna');
        innerEl.querySelector('[data-testid="insights-tab-slots"]')?.classList.toggle('active', tab === 'slots');
    }

    const closeBtn = innerEl.querySelector('#btn-close-insights');
    if (closeBtn) closeBtn.onclick = handlers.onCloseInsights;
    const dnaTabBtn = innerEl.querySelector('[data-testid="insights-tab-dna"]');
    if (dnaTabBtn) dnaTabBtn.onclick = () => handlers.onChangeInsightsTab('dna');
    const slotsTabBtn = innerEl.querySelector('[data-testid="insights-tab-slots"]');
    if (slotsTabBtn) slotsTabBtn.onclick = () => handlers.onChangeInsightsTab('slots');

    if (justOpened) {
        // Neo trạng thái đóng (width: 0, translateX(42px)) trước khi mở để cả ngăn phải & khung lịch co giãn đồng bộ
        void drawerEl.offsetWidth;
        drawerEl.classList.remove('is-closed');
    } else {
        drawerEl.classList.remove('is-closed');
    }

    mountSlidingPill('insights-tabs', innerEl.querySelector('.drawer-tabs-inner'), 'button.active', 'pill-surface');

    const bodyEl = innerEl.querySelector('#insights-body');

    if (tab === 'dna') {
        const dna = await api.getWeeklyInsights(state.selectedDate);
        if (seq !== insightsReqSeq || !state.isInsightsOpen) return;

        const barHtml = dna.byCalendar
            .map(
                (c) => `
            <div class="dna-bar-seg" ${dyn({ width: `${Math.max(4, c.percent)}%`, background: c.color })} title="${esc(c.name)}: ${c.percent}%"></div>
        `,
            )
            .join('');

        const listHtml =
            dna.byCalendar.length === 0
                ? `<div class="muted-12">Chưa có sự kiện nào trong tuần này.</div>`
                : dna.byCalendar
                      .map(
                          (c) => `
                <div class="dna-row">
                    <div class="dna-row-name">
                        <span class="list-dot list-dot-9" ${dyn({ background: c.color })}></span>
                        <span class="fw-500">${esc(c.name)}</span>
                    </div>
                    <span class="dna-row-value tabular-nums"><strong>${formatHoursText(c.minutes)}</strong> (${c.percent}%)</span>
                </div>
            `,
                      )
                      .join('');

        const conflictsHtml =
            dna.conflicts.length === 0
                ? `<div class="no-conflict-card">${icon('checkCircle', 15)}<span>Không có xung đột khung giờ nào trong tuần này!</span></div>`
                : dna.conflicts
                      .map(
                          (cf, idx) => `
                <div class="conflict-card">
                    <div class="conflict-title">${icon('alertTriangle', 14)}<span>Trùng ngày ${cf.date.slice(8, 10)}/${cf.date.slice(5, 7)} (${esc(cf.overlapStart)} – ${esc(cf.overlapEnd)})</span></div>
                    <div class="fs-11-5">• ${esc(cf.first.title)}</div>
                    <div class="fs-11-5">• ${esc(cf.second.title)}</div>
                    ${
                        cf.suggestedStartTime
                            ? `
                        <button type="button" class="btn-save btn-resolve"
                                data-resolve-idx="${idx}">
                            ${icon('wand', 13)}<span>Tự dời sang ${esc(cf.suggestedStartTime)} – ${esc(cf.suggestedEndTime)}</span>
                        </button>
                    `
                            : ''
                    }
                </div>
            `,
                      )
                      .join('');

        setHtml(
            bodyEl,
            `
            <div class="dna-card">
                <div class="dna-summary">
                    <div>
                        <div class="dna-summary-label">Tổng giờ đã xếp trong tuần</div>
                        <div class="dna-summary-value tabular-nums">${formatHoursText(dna.totalMinutes)}</div>
                    </div>
                    ${
                        dna.busiestDay
                            ? `
                        <div class="text-right">
                            <div class="dna-busiest-label">Ngày bận nhất</div>
                            <div class="dna-busiest-value">${esc(dna.busiestDay.label)}</div>
                        </div>
                    `
                            : ''
                    }
                </div>
                ${dna.byCalendar.length ? `<div class="dna-bar">${barHtml}</div>` : ''}
                <div class="stack-8">${listHtml}</div>
            </div>

            <div class="stack-10">
                <div class="section-title-12 section-title-split">
                    <span>Radar Xung Đột &amp; Cân Bằng</span>
                    ${dna.conflicts.length ? `<span class="conflict-count">${dna.conflicts.length} trùng giờ</span>` : ''}
                </div>
                ${conflictsHtml}
            </div>
        `,
        );

        animateInsightsContent(bodyEl);

        bodyEl.querySelectorAll('[data-resolve-idx]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const cf = dna.conflicts[Number(btn.dataset.resolveIdx)];
                handlers.onAutoResolveConflict(cf.second.id, cf.date, cf.suggestedStartTime, cf.suggestedEndTime);
            });
        });
    } else {
        const slots = await api.getFreeSlots(state.selectedDate, duration, period);
        if (seq !== insightsReqSeq || !state.isInsightsOpen) return;

        const durOptions = [
            { m: 30, label: '30p' },
            { m: 60, label: '1 giờ' },
            { m: 90, label: '1.5g' },
            { m: 120, label: '2 giờ' },
        ];
        const periodOptions = [
            { id: 'all', label: 'Tất cả' },
            { id: 'morning', label: 'Sáng' },
            { id: 'afternoon', label: 'Chiều' },
            { id: 'evening', label: 'Tối' },
        ];

        bodyEl.innerHTML = `
            <div class="stack-10">
                <div>
                    <div class="filter-label">Thời lượng bạn cần tìm</div>
                    <div class="slot-filter-grid">
                        ${durOptions
                            .map(
                                (o) => `
                            <button type="button" data-slot-dur="${o.m}" class="${duration === o.m ? 'active' : ''}">${o.label}</button>
                        `,
                            )
                            .join('')}
                    </div>
                </div>
                <div>
                    <div class="filter-label">Khung buổi ưu tiên</div>
                    <div class="slot-filter-grid">
                        ${periodOptions
                            .map(
                                (p) => `
                            <button type="button" data-slot-period="${p.id}" class="${period === p.id ? 'active' : ''}">${p.label}</button>
                        `,
                            )
                            .join('')}
                    </div>
                </div>
            </div>

            <div class="stack-8">
                <div class="section-title-12">Gợi ý ${slots.length} khe rảnh đẹp nhất tuần này</div>
                ${
                    slots.length === 0
                        ? `<div class="slots-empty">Không tìm thấy khe rảnh phù hợp.</div>`
                        : slots
                              .map(
                                  (s, i) => `
                        <div class="free-slot-card" data-testid="free-slot-item-${i}">
                            <div>
                                <div class="section-title-12">${esc(s.weekdayLabel)}</div>
                                <div class="slot-time tabular-nums">${icon('clock', 12)}<span>${esc(s.startTime)} – ${esc(s.endTime)}</span></div>
                            </div>
                            <button type="button" class="btn-save btn-book-slot" data-book-slot="${i}">${icon('plus', 12)}<span>Đặt lịch</span></button>
                        </div>
                    `,
                              )
                              .join('')
                }
            </div>
        `;

        animateInsightsContent(bodyEl);

        bodyEl.querySelectorAll('[data-slot-dur]').forEach((btn) => {
            btn.addEventListener('click', () => handlers.onChangeSlotFilter(Number(btn.dataset.slotDur), period));
        });
        bodyEl.querySelectorAll('[data-slot-period]').forEach((btn) => {
            btn.addEventListener('click', () => handlers.onChangeSlotFilter(duration, btn.dataset.slotPeriod));
        });
        bodyEl.querySelectorAll('[data-book-slot]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const s = slots[Number(btn.dataset.bookSlot)];
                handlers.onBookFreeSlot(s.date, s.startTime, s.endTime);
            });
        });
    }
}
