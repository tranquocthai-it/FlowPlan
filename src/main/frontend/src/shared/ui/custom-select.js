import { esc } from '../../shared/calendar-engine.js';
import { icon } from '../../shared/ui/icons.js';
import { prefersReducedMotion } from '../../shared/ui/motion.js';
import { dyn, setHtml } from './dom.js';

/** Ô chọn tùy biến `fp-select` dùng chung cho các hộp thoại (thay `<select>` gốc, menu nổi trong portal). */
let activeFpSelect = null;
let fpGlobalBound = false;

function getSelectPortal() {
    let portal = document.getElementById('fp-select-portal');
    if (!portal) {
        portal = document.createElement('div');
        portal.id = 'fp-select-portal';
        portal.className = 'fp-select-portal';
        document.body.appendChild(portal);
    }
    return portal;
}

export function closeActiveCustomSelect(animate = true) {
    if (activeFpSelect) {
        activeFpSelect.close(animate);
    }
}

function ensureCustomSelectGlobals() {
    if (fpGlobalBound || typeof window === 'undefined') return;
    fpGlobalBound = true;

    document.addEventListener('pointerdown', (e) => {
        if (!activeFpSelect) return;
        if (activeFpSelect.wrapper.contains(e.target) || activeFpSelect.menuEl.contains(e.target)) {
            return;
        }
        activeFpSelect.close(true);
    });

    window.addEventListener(
        'keydown',
        (e) => {
            if (!activeFpSelect) return;
            if (e.key === 'Escape') {
                e.preventDefault();
                e.stopPropagation();
                const btn = activeFpSelect.triggerBtn;
                activeFpSelect.close(true);
                btn?.focus();
                return;
            }
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
                e.preventDefault();
                activeFpSelect.moveFocus(e.key === 'ArrowDown' ? 1 : -1);
                return;
            }
            if (e.key === 'Enter' || e.key === ' ') {
                if (document.activeElement && activeFpSelect.menuEl.contains(document.activeElement)) {
                    e.preventDefault();
                    document.activeElement.click();
                }
            }
        },
        true,
    );

    window.addEventListener('resize', () => closeActiveCustomSelect(false));
    document.addEventListener(
        'scroll',
        (e) => {
            if (activeFpSelect && !activeFpSelect.menuEl.contains(e.target)) {
                closeActiveCustomSelect(false);
            }
        },
        true,
    );
}

export function upgradeCustomSelects(container) {
    if (!container) return;
    ensureCustomSelectGlobals();

    container.querySelectorAll('select.field-select').forEach((selectEl) => {
        if (selectEl.closest('.fp-select')) return;

        const wrapper = document.createElement('div');
        wrapper.className = 'fp-select';
        if (selectEl.classList.contains('fp-grow')) {
            wrapper.classList.add('fp-grow');
        }
        if (selectEl.style.flex) {
            wrapper.style.flex = selectEl.style.flex;
            selectEl.style.flex = '';
        }
        if (selectEl.style.width) {
            wrapper.style.width = selectEl.style.width;
            selectEl.style.width = '';
        }

        selectEl.parentNode.insertBefore(wrapper, selectEl);
        wrapper.appendChild(selectEl);
        selectEl.classList.add('fp-select-native');
        selectEl.tabIndex = -1;

        const triggerBtn = document.createElement('button');
        triggerBtn.type = 'button';
        triggerBtn.className = 'fp-select-trigger';
        triggerBtn.setAttribute('aria-haspopup', 'listbox');
        triggerBtn.setAttribute('aria-expanded', 'false');
        wrapper.appendChild(triggerBtn);

        const leadIcon = selectEl.dataset.fpIcon || '';

        const syncTriggerUI = () => {
            const opt = selectEl.options[selectEl.selectedIndex] || selectEl.options[0];
            const label = opt ? opt.textContent.trim() : '';
            const dotColor = opt?.dataset?.dot || '';
            const leadHtml = dotColor
                ? `<span class="fp-select-dot" ${dyn({ background: dotColor })}></span>`
                : leadIcon
                  ? `<span class="fp-select-lead-icon">${icon(leadIcon, 13)}</span>`
                  : '';

            setHtml(
                triggerBtn,
                `
                ${leadHtml}
                <span class="fp-select-label">${esc(label)}</span>
                <span class="fp-select-chevron">${icon('chevronDown', 14)}</span>
            `,
            );
        };

        syncTriggerUI();
        selectEl.addEventListener('change', syncTriggerUI);

        const openMenu = () => {
            if (activeFpSelect?.wrapper === wrapper) {
                activeFpSelect.close(true);
                return;
            }
            closeActiveCustomSelect(false);

            const portal = getSelectPortal();
            const menuEl = document.createElement('div');
            menuEl.className = 'fp-select-menu';
            menuEl.setAttribute('role', 'listbox');

            const optionsArr = Array.from(selectEl.options);
            setHtml(
                menuEl,
                optionsArr
                    .map((opt, idx) => {
                        const isSelected = idx === selectEl.selectedIndex;
                        const dotColor = opt.dataset.dot || '';
                        return `
                    <button type="button"
                            role="option"
                            class="fp-select-option ${isSelected ? 'is-selected' : ''}"
                            data-opt-idx="${idx}"
                            aria-selected="${isSelected}">
                        ${dotColor ? `<span class="fp-select-dot" ${dyn({ background: dotColor })}></span>` : ''}
                        <span class="fp-select-opt-text">${esc(opt.textContent.trim())}</span>
                        <span class="fp-select-check">${isSelected ? icon('check', 14) : ''}</span>
                    </button>
                `;
                    })
                    .join(''),
            );

            portal.appendChild(menuEl);
            wrapper.classList.add('is-open');
            triggerBtn.setAttribute('aria-expanded', 'true');

            const rect = triggerBtn.getBoundingClientRect();
            const minW = Math.max(rect.width, Number(selectEl.dataset.fpMinWidth || 184));
            menuEl.style.minWidth = `${Math.round(minW)}px`;
            menuEl.style.maxWidth = `${Math.min(340, window.innerWidth - 24)}px`;

            const menuRect = menuEl.getBoundingClientRect();
            const spaceBelow = window.innerHeight - rect.bottom;
            const openUpward = spaceBelow < menuRect.height + 14 && rect.top > menuRect.height + 14;

            let left = rect.left;
            if (left + menuRect.width > window.innerWidth - 12) {
                left = Math.max(12, rect.right - menuRect.width);
            }
            const top = openUpward
                ? Math.max(12, rect.top - menuRect.height - 6)
                : Math.min(window.innerHeight - menuRect.height - 12, rect.bottom + 6);

            menuEl.style.left = `${Math.round(left)}px`;
            menuEl.style.top = `${Math.round(top)}px`;
            menuEl.style.transformOrigin = openUpward ? 'bottom center' : 'top center';

            const selectedBtn = menuEl.querySelector('.fp-select-option.is-selected');
            if (selectedBtn) {
                selectedBtn.scrollIntoView({ block: 'nearest' });
            }

            if (!prefersReducedMotion() && typeof menuEl.animate === 'function') {
                menuEl.animate(
                    [
                        { opacity: 0, transform: `translateY(${openUpward ? 6 : -6}px) scale(0.95)` },
                        { opacity: 1, transform: 'translateY(0) scale(1)' },
                    ],
                    { duration: 185, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' },
                );
            }

            let focusIdx = Math.max(0, selectEl.selectedIndex);
            const optBtns = Array.from(menuEl.querySelectorAll('.fp-select-option'));

            const close = (animate = true) => {
                if (!activeFpSelect || activeFpSelect.menuEl !== menuEl) return;
                activeFpSelect = null;
                wrapper.classList.remove('is-open');
                triggerBtn.setAttribute('aria-expanded', 'false');

                if (animate && !prefersReducedMotion() && typeof menuEl.animate === 'function') {
                    menuEl.style.pointerEvents = 'none';
                    const anim = menuEl.animate(
                        [
                            { opacity: 1, transform: 'translateY(0) scale(1)' },
                            { opacity: 0, transform: `translateY(${openUpward ? 4 : -4}px) scale(0.96)` },
                        ],
                        { duration: 135, easing: 'cubic-bezier(0.4, 0, 0.2, 1)', fill: 'forwards' },
                    );
                    anim.onfinish = () => menuEl.remove();
                } else {
                    menuEl.remove();
                }
            };

            const moveFocus = (delta) => {
                if (optBtns.length === 0) return;
                focusIdx = (focusIdx + delta + optBtns.length) % optBtns.length;
                optBtns.forEach((b, i) => b.classList.toggle('is-focused', i === focusIdx));
                optBtns[focusIdx].focus();
                optBtns[focusIdx].scrollIntoView({ block: 'nearest' });
            };

            menuEl.addEventListener('click', (e) => {
                const btn = e.target.closest('[data-opt-idx]');
                if (!btn) return;
                e.stopPropagation();
                const pickedIdx = Number(btn.dataset.optIdx);
                if (!Number.isNaN(pickedIdx) && selectEl.selectedIndex !== pickedIdx) {
                    selectEl.selectedIndex = pickedIdx;
                    selectEl.dispatchEvent(new Event('input', { bubbles: true }));
                    selectEl.dispatchEvent(new Event('change', { bubbles: true }));
                }
                syncTriggerUI();
                close(true);
            });

            activeFpSelect = { wrapper, triggerBtn, menuEl, selectEl, close, moveFocus };
        };

        triggerBtn.addEventListener('click', (e) => {
            e.preventDefault();
            e.stopPropagation();
            openMenu();
        });

        triggerBtn.addEventListener('keydown', (e) => {
            if (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Enter' || e.key === ' ') {
                e.preventDefault();
                if (!activeFpSelect || activeFpSelect.wrapper !== wrapper) {
                    openMenu();
                }
            }
        });
    });
}
