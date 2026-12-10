import { api } from '../../shared/api/client.js';
import { esc, formatHoursText } from '../../shared/calendar-engine.js';
import { icon } from '../../shared/ui/icons.js';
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
                <div style="font-size:14px;font-weight:700;display:flex;align-items:center;gap:8px">
                    <span class="icon-badge-sky">${icon('sparkles', 13)}</span>
                    <span>Trợ lý Quỹ Thời Gian</span>
                </div>
                <button type="button" class="icon-btn" id="btn-close-insights" style="width:28px;height:28px">${icon('x', 14)}</button>
            </div>
            <div class="drawer-tabs">
                <div class="drawer-tabs-inner">
                    <button type="button" data-testid="insights-tab-dna" class="${tab === 'dna' ? 'active' : ''}">Time DNA tuần</button>
                    <button type="button" data-testid="insights-tab-slots" class="${tab === 'slots' ? 'active' : ''}">Tìm khe rảnh</button>
                </div>
            </div>
            <div class="drawer-body" id="insights-body">
                <div style="font-size:12px;color:var(--text-muted)">Đang phân tích từ Java Backend...</div>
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
            <div style="width:${Math.max(4, c.percent)}%;background:${esc(c.color)};height:100%" title="${esc(c.name)}: ${c.percent}%"></div>
        `,
            )
            .join('');

        const listHtml =
            dna.byCalendar.length === 0
                ? `<div style="font-size:12px;color:var(--text-muted)">Chưa có sự kiện nào trong tuần này.</div>`
                : dna.byCalendar
                      .map(
                          (c) => `
                <div style="display:flex;justify-content:space-between;align-items:center;font-size:12px">
                    <div style="display:flex;align-items:center;gap:8px;min-width:0">
                        <span style="width:9px;height:9px;border-radius:999px;background:${esc(c.color)};flex-shrink:0"></span>
                        <span style="font-weight:500">${esc(c.name)}</span>
                    </div>
                    <span class="tabular-nums" style="color:var(--text-secondary)"><strong>${formatHoursText(c.minutes)}</strong> (${c.percent}%)</span>
                </div>
            `,
                      )
                      .join('');

        const conflictsHtml =
            dna.conflicts.length === 0
                ? `<div style="padding:12px;border-radius:14px;background:rgba(5,150,105,0.1);color:var(--emerald-600);font-size:12px;font-weight:600;display:flex;align-items:center;gap:8px">${icon('checkCircle', 15)}<span>Không có xung đột khung giờ nào trong tuần này!</span></div>`
                : dna.conflicts
                      .map(
                          (cf, idx) => `
                <div class="conflict-card">
                    <div style="font-weight:700;display:flex;align-items:center;gap:6px">${icon('alertTriangle', 14)}<span>Trùng ngày ${cf.date.slice(8, 10)}/${cf.date.slice(5, 7)} (${esc(cf.overlapStart)} – ${esc(cf.overlapEnd)})</span></div>
                    <div style="font-size:11.5px">• ${esc(cf.first.title)}</div>
                    <div style="font-size:11.5px">• ${esc(cf.second.title)}</div>
                    ${
                        cf.suggestedStartTime
                            ? `
                        <button type="button" class="btn-save" style="width:100%;padding:7px 12px;font-size:11.5px;display:inline-flex;align-items:center;justify-content:center;gap:6px"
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

        bodyEl.innerHTML = `
            <div class="dna-card">
                <div style="display:flex;justify-content:space-between;align-items:flex-end">
                    <div>
                        <div style="font-size:11px;color:var(--text-muted)">Tổng giờ đã xếp trong tuần</div>
                        <div class="tabular-nums" style="font-size:22px;font-weight:700;margin-top:2px">${formatHoursText(dna.totalMinutes)}</div>
                    </div>
                    ${
                        dna.busiestDay
                            ? `
                        <div style="text-align:right">
                            <div style="font-size:10.5px;color:var(--text-muted)">Ngày bận nhất</div>
                            <div style="font-size:12px;font-weight:700;color:var(--sky-600)">${esc(dna.busiestDay.label)}</div>
                        </div>
                    `
                            : ''
                    }
                </div>
                ${dna.byCalendar.length ? `<div class="dna-bar">${barHtml}</div>` : ''}
                <div style="display:flex;flex-direction:column;gap:8px">${listHtml}</div>
            </div>

            <div style="display:flex;flex-direction:column;gap:10px">
                <div style="font-size:12.5px;font-weight:700;display:flex;justify-content:space-between">
                    <span>Radar Xung Đột &amp; Cân Bằng</span>
                    ${dna.conflicts.length ? `<span style="color:var(--rose-500);font-size:11px">${dna.conflicts.length} trùng giờ</span>` : ''}
                </div>
                ${conflictsHtml}
            </div>
        `;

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
            <div style="display:flex;flex-direction:column;gap:10px">
                <div>
                    <div style="font-size:11px;font-weight:700;color:var(--text-muted);margin-bottom:6px">Thời lượng bạn cần tìm</div>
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
                    <div style="font-size:11px;font-weight:700;color:var(--text-muted);margin-bottom:6px">Khung buổi ưu tiên</div>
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

            <div style="display:flex;flex-direction:column;gap:8px">
                <div style="font-size:12.5px;font-weight:700">Gợi ý ${slots.length} khe rảnh đẹp nhất tuần này</div>
                ${
                    slots.length === 0
                        ? `<div style="padding:24px 0;text-align:center;font-size:12px;color:var(--text-muted)">Không tìm thấy khe rảnh phù hợp.</div>`
                        : slots
                              .map(
                                  (s, i) => `
                        <div class="free-slot-card" data-testid="free-slot-item-${i}">
                            <div>
                                <div style="font-size:12.5px;font-weight:700">${esc(s.weekdayLabel)}</div>
                                <div class="tabular-nums" style="font-size:12px;font-weight:600;color:var(--sky-600);margin-top:2px;display:flex;align-items:center;gap:5px">${icon('clock', 12)}<span>${esc(s.startTime)} – ${esc(s.endTime)}</span></div>
                            </div>
                            <button type="button" class="btn-save" style="padding:6px 12px;font-size:11.5px;display:inline-flex;align-items:center;gap:4px" data-book-slot="${i}">${icon('plus', 12)}<span>Đặt lịch</span></button>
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
