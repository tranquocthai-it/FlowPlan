import { api } from '../../shared/api/client.js';
import { esc, getLiveClockState, getRecurrenceLabel } from '../../shared/calendar-engine.js';
import { closeActiveCustomSelect, upgradeCustomSelects } from '../../shared/ui/custom-select.js';
import { icon } from '../../shared/ui/icons.js';
import { animateGhostExit, animateOverlayEnter, tweenFromTo } from '../../shared/ui/motion.js';

/** Gõ nhanh tiếng Việt: phân tích câu qua `POST /api/v1/assistant/parse`, xem trước rồi tạo sự kiện. */
const MAGIC_EXAMPLES = [
    'Họp nhóm thiết kế ngày mai 14h-15h30 tại Phòng B2 lặp hàng tuần',
    'Chạy bộ buổi chiều 17h30 45p mỗi ngày ở Công viên Thống Nhất',
    'Workshop sản phẩm từ 05/12 đến 07/12 09h-11h30',
    'Nộp báo cáo cuối kỳ thứ 6 10h',
];

let wasMagicModalOpen = false;

export function renderMagicModal(root, state, handlers) {
    if (!state.isMagicOpen) {
        closeActiveCustomSelect(false);
        if (wasMagicModalOpen) {
            const card = root.querySelector('.magic-card');
            if (card) animateGhostExit(card, { opacity: 0, scale: 0.95, y: -8, zIndex: 72 }, 0.18);
            wasMagicModalOpen = false;
        }
        root.innerHTML = '';
        return;
    }

    if (wasMagicModalOpen && root.querySelector('[data-testid="magic-schedule-modal"]')) {
        return;
    }

    wasMagicModalOpen = true;
    let currentParsed = null;
    let hadPreview = false;
    let selectedMagicCalId = state.calendars[0]?.id || 'cal-personal';
    // BUG-02: theo gợi ý của server cho tới khi người dùng tự chọn bộ lịch
    let userPickedCal = false;

    root.innerHTML = `
        <div class="backdrop backdrop-top" id="magic-backdrop">
            <div class="magic-card" data-testid="magic-schedule-modal">
                <form id="magic-form">
                    <div class="magic-input-row">
                        <div class="brand-icon brand-icon-36">${icon('sparkles', 18)}</div>
                        <input type="text" data-testid="magic-schedule-input"
                               placeholder='Gõ tiếng Việt tự nhiên, VD: "Họp nhóm ngày mai 14h-15h30 tại Phòng B2 lặp hàng tuần"' />
                        <button type="button" class="icon-btn" id="btn-magic-close">${icon('x', 15)}</button>
                    </div>
                    <div id="magic-body-area"></div>
                </form>
            </div>
        </div>
    `;

    animateOverlayEnter(root.querySelector('#magic-backdrop'), '.magic-card');

    const inputEl = root.querySelector('[data-testid="magic-schedule-input"]');
    const bodyArea = root.querySelector('#magic-body-area');

    const renderExamples = () => {
        hadPreview = false;
        bodyArea.innerHTML = `
            <div class="magic-examples">
                <div class="magic-examples-title">Thử chọn nhanh một câu lệnh tiếng Việt mẫu:</div>
                ${MAGIC_EXAMPLES.map(
                    (ex, i) => `
                    <button type="button" data-magic-ex="${i}" class="magic-example">
                        ${esc(ex)}
                    </button>
                `,
                ).join('')}
            </div>
        `;
        bodyArea.querySelectorAll('[data-magic-ex]').forEach((btn) => {
            btn.addEventListener('click', () => {
                inputEl.value = MAGIC_EXAMPLES[Number(btn.dataset.magicEx)];
                inputEl.dispatchEvent(new Event('input'));
            });
        });
    };

    const renderPreview = (parsed) => {
        closeActiveCustomSelect(false);
        currentParsed = parsed;
        if (!userPickedCal && state.calendars.some((c) => c.id === parsed.suggestedCalendarId)) {
            selectedMagicCalId = parsed.suggestedCalendarId;
        }
        const conflictHtml = parsed.conflict
            ? `<div class="conflict-card conflict-card-inline">${icon('alertTriangle', 15)}<span>Trùng khung giờ với <strong>&ldquo;${esc(parsed.conflict.title)}&rdquo;</strong> (${esc(parsed.conflict.startTime)} – ${esc(parsed.conflict.endTime)})</span></div>`
            : `<div class="magic-free-note">${icon('checkCircle', 15)}<span>Khung giờ trống — sẵn sàng xếp lên lịch!</span></div>`;

        bodyArea.innerHTML = `
            <div class="magic-preview-box" data-testid="magic-parsed-preview">
                <div class="magic-preview-head">
                    <div class="list-main">
                        <div class="magic-kind">
                            ${parsed.kind === 'task' ? 'Nhận diện: Việc cần làm (Task)' : 'Nhận diện: Sự kiện lịch'}
                        </div>
                        <div class="magic-title">${esc(parsed.title)}</div>
                    </div>
                    <select id="magic-cal-select" class="field-select" data-fp-min-width="192">
                        ${state.calendars
                            .map(
                                (c) => `
                            <option value="${esc(c.id)}" data-dot="${esc(c.color)}" ${selectedMagicCalId === c.id ? 'selected' : ''}>${esc(c.name)}</option>
                        `,
                            )
                            .join('')}
                    </select>
                </div>
                <div class="chip-row tabular-nums">
                    <span class="info-chip info-chip-icon">${icon('calendar', 13)}<span>${esc(parsed.startDate)}${parsed.endDate > parsed.startDate ? ` → ${esc(parsed.endDate)}` : ''}</span></span>
                    <span class="info-chip info-chip-icon">${icon('clock', 13)}<span>${esc(parsed.startTime)} – ${esc(parsed.endTime)}</span></span>
                    ${parsed.recurrence && parsed.recurrence !== 'none' ? `<span class="info-chip info-chip-icon">${icon('repeat', 13)}<span>${esc(getRecurrenceLabel(parsed.recurrence, parsed.startDate))}</span></span>` : ''}
                    ${parsed.location ? `<span class="info-chip info-chip-icon">${icon('mapPin', 13)}<span>${esc(parsed.location)}</span></span>` : ''}
                </div>
                ${conflictHtml}
                <div class="magic-submit-row">
                    <button type="submit" class="btn-save btn-icon-text" data-testid="btn-magic-submit"><span>Xếp lên lịch ngay</span>${icon('arrowRight', 14)}</button>
                </div>
            </div>
        `;
        const calSelectEl = bodyArea.querySelector('#magic-cal-select');
        calSelectEl?.addEventListener('change', () => {
            selectedMagicCalId = calSelectEl.value;
            userPickedCal = true;
        });
        upgradeCustomSelects(bodyArea);
        if (!hadPreview) {
            hadPreview = true;
            tweenFromTo(
                bodyArea.querySelector('.magic-preview-box'),
                { opacity: 0.15, y: 8 },
                { opacity: 1, y: 0 },
                { duration: 0.22, ease: 'power3.out' },
            );
        }
    };

    renderExamples();
    setTimeout(() => inputEl.focus(), 20);

    let reqSeq = 0;
    inputEl.addEventListener('input', async () => {
        const val = inputEl.value.trim();
        if (!val) {
            currentParsed = null;
            renderExamples();
            return;
        }
        const seq = ++reqSeq;
        try {
            const parsed = await api.parseNaturalSchedule(val, getLiveClockState().dateStr, state.selectedDate);
            if (seq === reqSeq) renderPreview(parsed);
        } catch {
            // Bỏ qua lỗi mạng thoáng qua khi đang gõ
        }
    });

    root.querySelector('#magic-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        if (!currentParsed || !currentParsed.title) return;
        const selectedCal = root.querySelector('#magic-cal-select')?.value || state.calendars[0]?.id || 'cal-personal';
        const targetCal = currentParsed.kind === 'task' ? 'cal-tasks' : selectedCal;
        await handlers.onCreateMagicItem({
            kind: currentParsed.kind,
            title: currentParsed.title,
            calendarId: targetCal,
            allDay: false,
            startDate: currentParsed.startDate,
            endDate: currentParsed.endDate,
            startTime: currentParsed.startTime,
            endTime: currentParsed.endTime,
            recurrence: currentParsed.recurrence || 'none',
            location: currentParsed.location || '',
            videoLink: '',
            guests: [],
            reminders: [15],
            availability: 'busy',
            visibility: 'default',
            description: '',
            completed: false,
        });
    });

    root.querySelector('#magic-backdrop').addEventListener('click', (e) => {
        if (e.target.id === 'magic-backdrop') handlers.onCloseMagic();
    });
    root.querySelector('#btn-magic-close').addEventListener('click', handlers.onCloseMagic);
}
