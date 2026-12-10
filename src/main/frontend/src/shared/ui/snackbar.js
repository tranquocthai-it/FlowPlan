import { esc } from '../calendar-engine.js';
import { icon } from './icons.js';
import { animateGhostExit, animateSnackbarEnter } from './motion.js';

/** Thông báo nhỏ ở cuối màn hình, có nút Hoàn tác khi truyền `undoCallback`. */
let snackTimer = null;

function root() {
    return document.getElementById('snackbar-root');
}

export function showSnackbar(message, undoCallback = null) {
    if (snackTimer) clearTimeout(snackTimer);

    const lower = message.toLowerCase();
    let variant = 'success';
    let iconName = 'checkCircle';
    if (undoCallback || lower.includes('xóa')) {
        variant = 'trash';
        iconName = 'trash';
    } else if (lower.includes('xếp nhanh')) {
        variant = 'magic';
        iconName = 'sparkles';
    } else if (lower.includes('nhân bản')) {
        variant = 'info';
        iconName = 'copy';
    } else if (lower.includes('cập nhật lịch')) {
        variant = 'schedule';
        iconName = 'clock';
    }

    const formattedMsg = esc(message).replace(
        /\b(\d{2}:\d{2}\s*[–-]\s*\d{2}:\d{2})\b/g,
        '<span class="snackbar-time-chip tabular-nums">$1</span>',
    );

    const dismissToast = () => {
        if (snackTimer) {
            clearTimeout(snackTimer);
            snackTimer = null;
        }
        const cur = root().querySelector('.snackbar');
        if (cur) animateGhostExit(cur, { opacity: 0, y: 10, scale: 0.96, zIndex: 92 }, 0.16);
        root().innerHTML = '';
    };

    root().innerHTML = `
        <div class="snackbar-anchor">
            <div class="snackbar" data-testid="gcal-snackbar" data-variant="${variant}">
                <span class="snackbar-badge">${icon(iconName, 16)}</span>
                <span class="snackbar-message">${formattedMsg}</span>
                ${undoCallback ? `<button type="button" class="snackbar-undo-btn" id="btn-snackbar-undo">Hoàn tác</button>` : ''}
                <button type="button" class="snackbar-close-btn" id="btn-snackbar-close" aria-label="Đóng thông báo">${icon('x', 14)}</button>
                <span class="snackbar-progress" aria-hidden="true"></span>
            </div>
        </div>
    `;

    const snackEl = root().querySelector('.snackbar');
    animateSnackbarEnter(snackEl);

    if (undoCallback) {
        root()
            .querySelector('#btn-snackbar-undo')
            .addEventListener('click', async () => {
                if (snackTimer) clearTimeout(snackTimer);
                await undoCallback();
                root().innerHTML = '';
            });
    }
    root().querySelector('#btn-snackbar-close').addEventListener('click', dismissToast);

    snackTimer = setTimeout(dismissToast, 3800);
}
