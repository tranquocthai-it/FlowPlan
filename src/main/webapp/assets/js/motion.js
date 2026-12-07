/**
 * FlowPlan Motion Engine (GSAP 3.12 + Web Animations API Offline Fallback)
 * -------------------------------------------------------------------------
 * Cung cấp hệ thống chuyển động mượt mà, đồng bộ cho toàn bộ ứng dụng:
 * - FLIP Sliding Pill cho các cụm nút chuyển đổi (Ngày/Tuần/Tháng/Năm/Lịch biểu, Cỡ lưới, Tab Time DNA...)
 * - Chuyển cảnh giữa các chế độ xem & điều hướng kỳ lịch
 * - Lịch mini 30 ngày trượt ngang theo tháng & nảy đàn hồi khi chọn ngày
 * - Hiệu ứng kéo thả thẻ nổi theo con trỏ & hạ cánh đàn hồi khi thả lịch
 * - Bung mượt thông tin thẻ lịch trình khi rê chuột (giữ tức thì z-index: 50)
 * - Trợ lý Quỹ Thời Gian trượt ra/vào + thanh Time DNA dâng mượt + stagger khe rảnh
 * - Chuyển đổi Sáng / Tối dạng sóng tròn lan tỏa (View Transitions Circular Clip-Path)
 * - Cổng không gian thu phóng khi vào/thoát Phòng Tập Trung Sâu 3D & các hộp thoại
 */

const pillSnapshots = new Map();

export function prefersReducedMotion() {
    return typeof window !== 'undefined' &&
        window.matchMedia?.('(prefers-reduced-motion: reduce)')?.matches === true;
}

function getGsap() {
    return typeof window !== 'undefined' ? window.gsap || null : null;
}

function getExitRoot() {
    let root = document.getElementById('motion-exit-root');
    if (!root) {
        root = document.createElement('div');
        root.id = 'motion-exit-root';
        root.className = 'motion-exit-root';
        root.setAttribute('aria-hidden', 'true');
        document.body.appendChild(root);
    }
    return root;
}

/**
 * Chạy animation từ trạng thái đầu -> cuối ưu tiên bằng GSAP, tự động fallback sang WAAPI nếu mất mạng.
 */
export function tweenFromTo(target, fromVars, toVars, options = {}) {
    if (!target || prefersReducedMotion()) {
        if (options.onComplete) options.onComplete();
        return null;
    }

    const elements = (target instanceof NodeList || Array.isArray(target))
        ? Array.from(target).filter(Boolean)
        : [target];
    if (elements.length === 0) {
        if (options.onComplete) options.onComplete();
        return null;
    }

    const duration = options.duration ?? 0.26;
    const delay = options.delay ?? 0;
    const stagger = options.stagger ?? 0;
    const ease = options.ease ?? 'power3.out';
    const clearProps = options.clearProps ?? 'transform,opacity';
    const gsap = getGsap();

    if (gsap) {
        gsap.killTweensOf(elements);
        return gsap.fromTo(elements, fromVars, {
            ...toVars,
            duration,
            delay,
            stagger,
            ease,
            overwrite: 'auto',
            clearProps,
            onComplete: options.onComplete,
        });
    }

    // Fallback Web Animations API khi chạy offline không có CDN
    const bezier = ease.includes('back')
        ? 'cubic-bezier(0.34, 1.56, 0.64, 1)'
        : 'cubic-bezier(0.22, 1, 0.36, 1)';

    elements.forEach((el, idx) => {
        const kfFrom = buildWaapiFrame(fromVars);
        const kfTo = buildWaapiFrame(toVars);
        const anim = el.animate([kfFrom, kfTo], {
            duration: duration * 1000,
            delay: (delay + idx * stagger) * 1000,
            easing: bezier,
            fill: 'both',
        });
        anim.onfinish = () => {
            anim.cancel();
            if (idx === elements.length - 1 && options.onComplete) {
                options.onComplete();
            }
        };
    });
    return null;
}

function buildWaapiFrame(vars) {
    const frame = {};
    const transforms = [];
    if (vars.x !== undefined) transforms.push(`translateX(${ typeof vars.x === 'number' ? `${vars.x}px` : vars.x })`);
    if (vars.y !== undefined) transforms.push(`translateY(${ typeof vars.y === 'number' ? `${vars.y}px` : vars.y })`);
    if (vars.scale !== undefined) transforms.push(`scale(${vars.scale})`);
    if (vars.scaleX !== undefined) transforms.push(`scaleX(${vars.scaleX})`);
    if (vars.scaleY !== undefined) transforms.push(`scaleY(${vars.scaleY})`);
    if (vars.rotate !== undefined) transforms.push(`rotate(${vars.rotate}deg)`);
    if (transforms.length > 0) frame.transform = transforms.join(' ');
    if (vars.opacity !== undefined) frame.opacity = vars.opacity;
    if (vars.width !== undefined) frame.width = typeof vars.width === 'number' ? `${vars.width}px` : vars.width;
    if (vars.height !== undefined) frame.height = typeof vars.height === 'number' ? `${vars.height}px` : vars.height;
    return frame;
}

/* ============================================================================
 * 1. FLIP SLIDING PILL INDICATOR (Ngày/Tuần/Tháng/Năm/Lịch biểu, Cỡ lưới, Tab...)
 * ============================================================================ */

export function capturePillState(key, container, activeSelector = 'button.active') {
    if (!container) return;
    const activeBtn = container.querySelector(activeSelector);
    if (!activeBtn) {
        pillSnapshots.delete(key);
        return;
    }
    pillSnapshots.set(key, {
        left: activeBtn.offsetLeft,
        top: activeBtn.offsetTop,
        width: activeBtn.offsetWidth,
        height: activeBtn.offsetHeight,
    });
}

export function mountSlidingPill(key, container, activeSelector = 'button.active', variantClass = '') {
    if (!container) return;
    const activeBtn = container.querySelector(activeSelector);
    if (!activeBtn) {
        container.classList.remove('has-pill-glider');
        pillSnapshots.delete(key);
        return;
    }

    let glider = container.querySelector(':scope > .pill-glider');
    if (!glider) {
        glider = document.createElement('span');
        glider.className = `pill-glider ${variantClass}`.trim();
        glider.setAttribute('aria-hidden', 'true');
        container.prepend(glider);
    }
    container.classList.add('has-pill-glider');

    const next = {
        left: activeBtn.offsetLeft,
        top: activeBtn.offsetTop,
        width: activeBtn.offsetWidth,
        height: activeBtn.offsetHeight,
    };

    glider.style.left = `${next.left}px`;
    glider.style.top = `${next.top}px`;
    glider.style.width = `${next.width}px`;
    glider.style.height = `${next.height}px`;

    const prev = pillSnapshots.get(key);
    pillSnapshots.set(key, next);

    if (!prev || prefersReducedMotion()) return;
    const dx = prev.left - next.left;
    const dy = prev.top - next.top;
    const dw = Math.abs(prev.width - next.width);
    if (Math.abs(dx) < 1 && Math.abs(dy) < 1 && dw < 1) return;

    const gsap = getGsap();
    if (gsap) {
        gsap.killTweensOf(glider);
        gsap.fromTo(
            glider,
            { x: dx, y: dy, width: prev.width, height: prev.height },
            {
                x: 0,
                y: 0,
                width: next.width,
                height: next.height,
                duration: 0.32,
                ease: 'expo.out',
                clearProps: 'transform',
            }
        );
    } else {
        const anim = glider.animate(
            [
                { transform: `translate(${dx}px, ${dy}px)`, width: `${prev.width}px`, height: `${prev.height}px` },
                { transform: 'translate(0, 0)', width: `${next.width}px`, height: `${next.height}px` },
            ],
            { duration: 300, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' }
        );
        anim.onfinish = () => anim.cancel();
    }
}

/* ============================================================================
 * 2. GHOST EXIT ANIMATION (Đóng mượt Modal / Drawer / Phòng 3D mà không giữ DOM thật)
 * ============================================================================ */

export function animateGhostExit(sourceEl, toVars = {}, duration = 0.22) {
    if (!sourceEl || prefersReducedMotion()) return;
    const rect = sourceEl.getBoundingClientRect();
    if (rect.width < 4 || rect.height < 4) return;

    const clone = sourceEl.cloneNode(true);
    clone.removeAttribute('id');
    clone.removeAttribute('data-testid');
    clone.querySelectorAll('[id]').forEach((el) => el.removeAttribute('id'));
    clone.querySelectorAll('[data-testid]').forEach((el) => el.removeAttribute('data-testid'));
    clone.querySelectorAll('video, audio, canvas').forEach((media) => {
        if (media.tagName === 'VIDEO' || media.tagName === 'AUDIO') media.remove();
    });

    Object.assign(clone.style, {
        position: 'fixed',
        left: `${rect.left}px`,
        top: `${rect.top}px`,
        width: `${rect.width}px`,
        height: `${rect.height}px`,
        margin: '0',
        pointerEvents: 'none',
        zIndex: String(toVars.zIndex ?? 88),
        transformOrigin: toVars.transformOrigin || 'center center',
    });

    const exitRoot = getExitRoot();
    exitRoot.appendChild(clone);

    const gsap = getGsap();
    const cleanTo = { ...toVars };
    delete cleanTo.zIndex;
    delete cleanTo.transformOrigin;

    if (gsap) {
        gsap.to(clone, {
            ...cleanTo,
            duration,
            ease: 'power2.inOut',
            onComplete: () => clone.remove(),
        });
    } else {
        const anim = clone.animate(
            [{ opacity: 1, transform: 'translate(0, 0) scale(1)' }, buildWaapiFrame(cleanTo)],
            { duration: duration * 1000, easing: 'cubic-bezier(0.4, 0, 0.2, 1)', fill: 'forwards' }
        );
        anim.onfinish = () => clone.remove();
    }
}

/* ============================================================================
 * 3. CHUYỂN CẢNH CHẾ ĐỘ XEM LỊCH & LỊCH MINI 30 NGÀY BÊN TRÁI
 * ============================================================================ */

export function animateHeaderTitle(titleEl, dir = 0) {
    if (!titleEl || prefersReducedMotion()) return;
    const offsetX = dir === 0 ? 0 : dir * 16;
    const offsetY = dir === 0 ? 6 : 0;
    tweenFromTo(
        titleEl,
        { opacity: 0.15, x: offsetX, y: offsetY },
        { opacity: 1, x: 0, y: 0 },
        { duration: 0.26, ease: 'power3.out' }
    );
}

export function animateWorkspaceSwitch(workspaceEl, { direction = 0, viewKey = '' } = {}) {
    if (!workspaceEl || prefersReducedMotion()) return;
    const rootView = workspaceEl.firstElementChild;
    if (!rootView) return;

    // Giữ nguyên tọa độ khung lưới giờ (day/week) để tương tác kéo chuột luôn chuẩn xác từng pixel,
    // đồng thời tạo hiệu ứng hiện mượt các thành phần bên trong.
    const isTimeGrid = viewKey === 'day' || viewKey === 'week';
    if (isTimeGrid) {
        const scrollBody = rootView.querySelector('.timegrid-scroll');
        const dailyPanel = rootView.querySelector('.daily-studio-panel');
        if (scrollBody) {
            tweenFromTo(
                scrollBody,
                { opacity: 0.2 },
                { opacity: 1 },
                { duration: 0.22, ease: 'power2.out', clearProps: 'opacity' }
            );
        }
        if (dailyPanel) {
            tweenFromTo(
                dailyPanel,
                { opacity: 0.1, x: 18 },
                { opacity: 1, x: 0 },
                { duration: 0.28, ease: 'expo.out' }
            );
        }
        return;
    }

    const slideX = direction !== 0 ? direction * 20 : 0;
    const slideY = direction === 0 ? 10 : 0;
    tweenFromTo(
        rootView,
        { opacity: 0.08, x: slideX, y: slideY },
        { opacity: 1, x: 0, y: 0 },
        { duration: 0.26, ease: 'expo.out' }
    );

    if (viewKey === 'year') {
        const cards = rootView.querySelectorAll('.year-month-card');
        tweenFromTo(
            cards,
            { opacity: 0.12, y: 10 },
            { opacity: 1, y: 0 },
            { duration: 0.28, stagger: 0.016, ease: 'power3.out' }
        );
    } else if (viewKey === 'schedule') {
        const groups = rootView.querySelectorAll('.agenda-group');
        tweenFromTo(
            groups,
            { opacity: 0.12, y: 10 },
            { opacity: 1, y: 0 },
            { duration: 0.26, stagger: 0.025, ease: 'power3.out' }
        );
    } else if (viewKey === 'tasks') {
        const rows = rootView.querySelectorAll('.task-row');
        tweenFromTo(
            rows,
            { opacity: 0.12, y: 8 },
            { opacity: 1, y: 0 },
            { duration: 0.24, stagger: 0.022, ease: 'power3.out' }
        );
    }
}

export function animateMiniCalendar(sidebarEl, { monthDir = 0, selectedDate = null, sidebarJustOpened = false } = {}) {
    if (!sidebarEl || prefersReducedMotion()) return;

    if (sidebarJustOpened) {
        tweenFromTo(
            sidebarEl,
            { opacity: 0.15, x: -22 },
            { opacity: 1, x: 0 },
            { duration: 0.28, ease: 'expo.out' }
        );
    }

    if (monthDir !== 0) {
        const grid = sidebarEl.querySelector('.mini-cal-grid');
        const title = sidebarEl.querySelector('.mini-cal-title');
        if (title) {
            tweenFromTo(
                title,
                { opacity: 0.15, x: monthDir * 14 },
                { opacity: 1, x: 0 },
                { duration: 0.25, ease: 'power3.out' }
            );
        }
        if (grid) {
            tweenFromTo(
                grid,
                { opacity: 0.12, x: monthDir * 22 },
                { opacity: 1, x: 0 },
                { duration: 0.28, ease: 'expo.out' }
            );
        }
    }

    if (selectedDate) {
        const dayBtn = sidebarEl.querySelector(`[data-mini-date="${selectedDate}"]`);
        if (dayBtn) {
            tweenFromTo(
                dayBtn,
                { scale: 0.72 },
                { scale: 1 },
                { duration: 0.34, ease: 'back.out(2.4)', clearProps: 'transform' }
            );
        }
    }
}

export function animateDropdownMenu(menuEl) {
    if (!menuEl) return;
    tweenFromTo(
        menuEl,
        { opacity: 0.08, y: -8, scale: 0.94 },
        { opacity: 1, y: 0, scale: 1 },
        { duration: 0.2, ease: 'back.out(1.7)' }
    );
}

export function animateUserMenuEnter(menuEl, triggerBtn = null) {
    if (!menuEl) return;
    menuEl.style.transformOrigin = window.innerWidth <= 640 ? 'top center' : 'top right';
    tweenFromTo(
        menuEl,
        { opacity: 0, y: -8, scale: 0.95 },
        { opacity: 1, y: 0, scale: 1 },
        { duration: 0.2, ease: 'back.out(1.4)' }
    );

    const blocks = menuEl.querySelectorAll('.user-dropdown-head, .user-session-badge, .user-logout-btn');
    if (blocks.length > 0) {
        tweenFromTo(
            blocks,
            { opacity: 0.3, y: -5 },
            { opacity: 1, y: 0 },
            { duration: 0.18, stagger: 0.025, delay: 0.015, ease: 'power3.out' }
        );
    }

    if (triggerBtn) {
        const chevron = triggerBtn.querySelector('.user-avatar-chevron');
        const badge = triggerBtn.querySelector('.user-avatar-circle');
        if (chevron) {
            tweenFromTo(
                chevron,
                { rotate: 0 },
                { rotate: 180 },
                { duration: 0.24, ease: 'expo.out' }
            );
        }
        if (badge) {
            tweenFromTo(
                badge,
                { scale: 0.88 },
                { scale: 1 },
                { duration: 0.26, ease: 'back.out(2)' }
            );
        }
    }
}

export function animateUserMenuCloseChevron(triggerBtn) {
    if (!triggerBtn) return;
    const chevron = triggerBtn.querySelector('.user-avatar-chevron');
    if (chevron) {
        tweenFromTo(
            chevron,
            { rotate: 180 },
            { rotate: 0 },
            { duration: 0.22, ease: 'expo.out' }
        );
    }
}

/* ============================================================================
 * 4. KÉO THẢ THẺ LỊCH TRÌNH & RÊ CHUỘT BUNG THÔNG TIN THẺ
 * ============================================================================ */

/**
 * Tạo bản sao thẻ nổi mượt theo con trỏ khi kéo dời sự kiện trên lưới.
 */
export function createFloatingDragCard(sourceCardEl, startX, startY) {
    if (!sourceCardEl || prefersReducedMotion()) return null;
    const rect = sourceCardEl.getBoundingClientRect();
    const preview = sourceCardEl.cloneNode(true);
    preview.removeAttribute('id');
    preview.removeAttribute('data-testid');
    preview.removeAttribute('data-gcal-event');
    preview.removeAttribute('data-card-key');
    preview.querySelectorAll('[id],[data-testid],[data-event-control]').forEach((el) => {
        el.removeAttribute('id');
        el.removeAttribute('data-testid');
    });

    preview.classList.remove('dragging');
    preview.classList.add('drag-floating-preview');

    const grabOffsetX = startX - rect.left;
    const grabOffsetY = startY - rect.top;

    Object.assign(preview.style, {
        position: 'fixed',
        left: `${rect.left}px`,
        top: `${rect.top}px`,
        width: `${rect.width}px`,
        height: `${Math.min(rect.height, 120)}px`,
        minHeight: 'auto',
        zIndex: '95',
        pointerEvents: 'none',
        margin: '0',
    });

    getExitRoot().appendChild(preview);

    const gsap = getGsap();
    let xTo = null;
    let yTo = null;
    if (gsap) {
        gsap.fromTo(
            preview,
            { scale: 1, rotate: 0, opacity: 0.92 },
            { scale: 1.03, rotate: -1.2, opacity: 0.96, duration: 0.18, ease: 'back.out(2)' }
        );
        xTo = gsap.quickTo(preview, 'x', { duration: 0.08, ease: 'power3.out' });
        yTo = gsap.quickTo(preview, 'y', { duration: 0.08, ease: 'power3.out' });
    }

    const timeSpan = preview.querySelector('.event-card-time span:nth-child(2)');

    return {
        move(clientX, clientY, timeLabel) {
            const dx = (clientX - grabOffsetX) - rect.left;
            const dy = (clientY - grabOffsetY) - rect.top;
            if (xTo && yTo) {
                xTo(dx);
                yTo(dy);
            } else {
                preview.style.transform = `translate(${dx}px, ${dy}px) scale(1.03) rotate(-1.2deg)`;
            }
            if (timeSpan && timeLabel) {
                timeSpan.textContent = timeLabel;
            }
        },
        destroy() {
            const g = getGsap();
            if (g) {
                g.to(preview, {
                    opacity: 0,
                    scale: 0.96,
                    duration: 0.14,
                    ease: 'power2.out',
                    onComplete: () => preview.remove(),
                });
            } else {
                preview.remove();
            }
        },
    };
}

/**
 * Bắn pháo giấy 3D (confetti) tỏa ra trực tiếp dọc theo 4 cạnh viền của thẻ lịch vừa thả xuống.
 * Vẽ trên một canvas cục bộ nhỏ gọn quanh thẻ nên siêu mượt 60fps, không tốn tài nguyên GPU.
 */
export function spawnCardBorderConfetti(cardEl, accentColor = '#0EA5E9') {
    if (!cardEl || prefersReducedMotion()) return;
    const rect = cardEl.getBoundingClientRect();
    if (rect.width < 12 || rect.height < 12) return;

    const pad = 96;
    const cw = Math.round(rect.width + pad * 2);
    const ch = Math.round(rect.height + pad * 2);
    const dpr = Math.min(window.devicePixelRatio || 1, 2);

    const canvas = document.createElement('canvas');
    canvas.width = cw * dpr;
    canvas.height = ch * dpr;
    Object.assign(canvas.style, {
        position: 'fixed',
        left: `${Math.round(rect.left - pad)}px`,
        top: `${Math.round(rect.top - pad)}px`,
        width: `${cw}px`,
        height: `${ch}px`,
        pointerEvents: 'none',
        zIndex: '94',
    });

    getExitRoot().appendChild(canvas);
    const ctx = canvas.getContext('2d');
    if (!ctx) {
        canvas.remove();
        return;
    }
    ctx.scale(dpr, dpr);

    const palette = [
        accentColor || '#0EA5E9',
        '#38BDF8',
        '#FBBF24',
        '#FB7185',
        '#34D399',
        '#A78BFA',
        '#F97316',
    ];

    const x0 = pad;
    const y0 = pad;
    const w = rect.width;
    const h = rect.height;
    const perim = 2 * (w + h);
    const count = 40;

    const pieces = Array.from({ length: count }, (_, i) => {
        const d = ((i + Math.random() * 0.85) / count) * perim;
        let px = x0;
        let py = y0;
        let nx = 0;
        let ny = -1;

        if (d < w) {
            // Viền trên
            px = x0 + d;
            py = y0;
            nx = ((d / w) - 0.5) * 0.9 + (Math.random() - 0.5) * 0.35;
            ny = -1;
        } else if (d < w + h) {
            // Viền phải
            const seg = d - w;
            px = x0 + w;
            py = y0 + seg;
            nx = 1;
            ny = ((seg / h) - 0.55) * 0.9 + (Math.random() - 0.5) * 0.35;
        } else if (d < 2 * w + h) {
            // Viền dưới
            const seg = d - w - h;
            px = x0 + w - seg;
            py = y0 + h;
            nx = (0.5 - (seg / w)) * 0.95 + (Math.random() - 0.5) * 0.35;
            ny = 0.85;
        } else {
            // Viền trái
            const seg = d - 2 * w - h;
            px = x0;
            py = y0 + h - seg;
            nx = -1;
            ny = (0.45 - (seg / h)) * 0.9 + (Math.random() - 0.5) * 0.35;
        }

        const len = Math.hypot(nx, ny) || 1;
        nx /= len;
        ny /= len;

        const speed = 2.6 + Math.random() * 3.5;
        return {
            x: px,
            y: py,
            vx: nx * speed,
            vy: ny * speed - (0.55 + Math.random() * 0.75),
            w: i % 5 === 0 ? 9.5 : 6 + Math.random() * 2.8,
            h: i % 5 === 0 ? 2.8 : 3.6 + Math.random() * 2,
            r: 2.2 + Math.random() * 1.3,
            shape: i % 6 === 0 ? 'dot' : 'paper',
            color: palette[i % palette.length],
            rot: Math.random() * Math.PI * 2,
            rotSpeed: (Math.random() - 0.5) * 0.28,
            tilt: Math.random() * Math.PI * 2,
            tiltSpeed: 0.18 + Math.random() * 0.22,
            wobble: Math.random() * Math.PI * 2,
            wobbleSpeed: 0.12 + Math.random() * 0.1,
            drag: 0.935 + Math.random() * 0.025,
            gravity: 0.13 + Math.random() * 0.05,
            maxLife: 0.56 + Math.random() * 0.24,
        };
    });

    const startNow = performance.now();
    let prevNow = startNow;

    const frame = (now) => {
        const elapsed = (now - startNow) / 1000;
        const dt = Math.min(0.035, Math.max(0.001, (now - prevNow) / 1000));
        prevNow = now;
        const step = dt * 60;

        ctx.clearRect(0, 0, cw, ch);
        let alive = 0;

        for (const p of pieces) {
            const tNorm = elapsed / p.maxLife;
            if (tNorm >= 1) continue;
            alive++;

            const dragPow = Math.pow(p.drag, step);
            p.vx *= dragPow;
            p.vy = p.vy * dragPow + p.gravity * step;
            p.wobble += p.wobbleSpeed * step;
            p.x += (p.vx + Math.sin(p.wobble) * 0.42) * step;
            p.y += p.vy * step;
            p.rot += p.rotSpeed * step;
            p.tilt += p.tiltSpeed * step;

            const alpha = tNorm < 0.62 ? 1 : Math.max(0, (1 - tNorm) / 0.38);
            ctx.save();
            ctx.globalAlpha = alpha;
            ctx.fillStyle = p.color;
            ctx.translate(p.x, p.y);

            if (p.shape === 'dot') {
                ctx.beginPath();
                ctx.arc(0, 0, p.r, 0, Math.PI * 2);
                ctx.fill();
            } else {
                ctx.rotate(p.rot);
                ctx.scale(1, Math.max(0.18, Math.abs(Math.cos(p.tilt))));
                ctx.fillRect(-p.w / 2, -p.h / 2, p.w, p.h);
            }
            ctx.restore();
        }

        if (alive > 0 && elapsed < 0.85) {
            requestAnimationFrame(frame);
        } else {
            canvas.remove();
        }
    };

    requestAnimationFrame(frame);
}

/**
 * Hiệu ứng hạ cánh đàn hồi nhẹ kèm pháo giấy bắn ra từ viền thẻ khi vừa kéo thả / giãn thời lượng xong.
 */
export function animateLandedCard(cardEl, accentColor = '#0EA5E9') {
    if (!cardEl || prefersReducedMotion()) return;
    cardEl.classList.add('just-landed');
    spawnCardBorderConfetti(cardEl, accentColor);
    const innerHead = cardEl.querySelector('.event-card-head');
    const innerBody = cardEl.querySelector('.event-card-body');
    if (innerHead || innerBody) {
        tweenFromTo(
            [innerHead, innerBody].filter(Boolean),
            { opacity: 0.65, y: -3 },
            { opacity: 1, y: 0 },
            { duration: 0.26, ease: 'back.out(2)' }
        );
    }
    setTimeout(() => cardEl.classList.remove('just-landed'), 650);
}

/**
 * Gắn hiệu ứng bung mượt chiều cao & nội dung ẩn khi rê chuột vào thẻ sự kiện,
 * trong khi CSS :hover vẫn nâng z-index: 50 tức thì ở frame 0.
 */
export function bindSmoothCardHover(container) {
    if (!container || prefersReducedMotion()) return;
    const gsap = getGsap();

    container.querySelectorAll('.event-card').forEach((cardEl) => {
        if (cardEl.dataset.restHeight === undefined) {
            cardEl.dataset.restHeight = cardEl.style.height || '';
            cardEl.dataset.restMinHeight = cardEl.style.minHeight || '';
        }
        let baseHeight = 0;

        cardEl.addEventListener('pointerenter', () => {
            if (cardEl.classList.contains('dragging')) return;
            const restHeightStyle = cardEl.dataset.restHeight || '';
            const restMinHeightStyle = cardEl.dataset.restMinHeight || '';
            const hiddenRows = cardEl.querySelectorAll('.hide-at-rest');
            // Đo chiều cao mở rộng sau khi CSS :hover hiển thị các dòng ẩn
            const targetHeight = cardEl.scrollHeight;
            baseHeight = parseFloat(restHeightStyle || restMinHeightStyle) || targetHeight;

            if (targetHeight > baseHeight + 4 && gsap) {
                gsap.killTweensOf(cardEl);
                gsap.fromTo(
                    cardEl,
                    { height: baseHeight },
                    {
                        height: targetHeight,
                        duration: 0.22,
                        ease: 'power3.out',
                        onComplete: () => {
                            cardEl.style.height = cardEl.dataset.restHeight || '';
                        },
                    }
                );
            }

            if (hiddenRows.length > 0) {
                tweenFromTo(
                    hiddenRows,
                    { opacity: 0.08, y: 5 },
                    { opacity: 1, y: 0 },
                    { duration: 0.2, stagger: 0.028, ease: 'power2.out' }
                );
            }
        });

        cardEl.addEventListener('pointerleave', () => {
            if (gsap) gsap.killTweensOf(cardEl);
            cardEl.style.height = cardEl.dataset.restHeight || '';
            cardEl.style.minHeight = cardEl.dataset.restMinHeight || '';
        });
    });
}

/* ============================================================================
 * 5. TRỢ LÝ QUỸ THỜI GIAN (DRAWER SLIDE + TIME DNA BAR + KHE RẢNH STAGGER)
 * ============================================================================ */

export function animateInsightsDrawerOpen(drawerEl) {
    if (!drawerEl || prefersReducedMotion()) return;
    tweenFromTo(
        drawerEl,
        { opacity: 0.1, x: 34 },
        { opacity: 1, x: 0 },
        { duration: 0.3, ease: 'expo.out' }
    );
}

export function animateInsightsContent(bodyEl) {
    if (!bodyEl || prefersReducedMotion()) return;

    // Thanh Time DNA dâng mượt từ trái sang phải
    const barSegments = bodyEl.querySelectorAll('.dna-bar > div');
    if (barSegments.length > 0) {
        barSegments.forEach((seg) => {
            seg.style.transformOrigin = 'left center';
        });
        tweenFromTo(
            barSegments,
            { scaleX: 0, opacity: 0.35 },
            { scaleX: 1, opacity: 1 },
            { duration: 0.48, stagger: 0.055, ease: 'expo.out' }
        );
    }

    // Các thẻ thống kê, xung đột, hoặc khe rảnh xuất hiện nối tiếp
    const cards = bodyEl.querySelectorAll('.dna-card, .conflict-card, .free-slot-card');
    if (cards.length > 0) {
        tweenFromTo(
            cards,
            { opacity: 0.1, y: 10 },
            { opacity: 1, y: 0 },
            { duration: 0.26, stagger: 0.032, ease: 'power3.out' }
        );
    }
}

/* ============================================================================
 * 6. CHUYỂN ĐỔI SÁNG / TỐI: MỜ DẦN MƯỢT MÀ 100% TRÊN GPU (CROSSFADE)
 * ============================================================================ */

export function animateThemeSwitch(triggerBtn, applyThemeAndRender) {
    const spinIcon = () => {
        const newBtn = document.getElementById('btn-toggle-theme');
        const svg = newBtn?.querySelector('svg');
        if (svg) {
            tweenFromTo(
                svg,
                { rotate: -90, scale: 0.72, opacity: 0.25 },
                { rotate: 0, scale: 1, opacity: 1 },
                { duration: 0.28, ease: 'power3.out' }
            );
        }
    };

    if (prefersReducedMotion() || typeof document.startViewTransition !== 'function') {
        document.documentElement.classList.add('theme-smooth-fallback');
        applyThemeAndRender();
        spinIcon();
        setTimeout(() => document.documentElement.classList.remove('theme-smooth-fallback'), 320);
        return;
    }

    document.documentElement.classList.add('theme-view-transition');
    const transition = document.startViewTransition(() => {
        applyThemeAndRender();
    });

    transition.ready
        .then(() => {
            document.documentElement.animate(
                { opacity: [0, 1] },
                {
                    duration: 320,
                    easing: 'cubic-bezier(0.4, 0, 0.2, 1)',
                    pseudoElement: '::view-transition-new(root)',
                }
            );
            spinIcon();
        })
        .catch(() => {})
        .finally(() => {
            transition.finished.finally(() => {
                document.documentElement.classList.remove('theme-view-transition');
            });
        });
}

/* ============================================================================
 * 7. PHÒNG TẬP TRUNG SÂU 3D: HÌNH TRÒN TẠI TÂM NÚT PHÓNG TO / THU NHỎ CHUYỂN CẢNH
 * ============================================================================ */

export function animateFocusRoomEnter(roomEl, triggerRect = null) {
    if (!roomEl || prefersReducedMotion()) return;

    const w = window.innerWidth;
    const h = window.innerHeight;
    const cx = triggerRect && triggerRect.width > 0 ? triggerRect.left + triggerRect.width / 2 : w / 2;
    const cy = triggerRect && triggerRect.height > 0 ? triggerRect.top + triggerRect.height / 2 : h / 2;
    const maxRadius = Math.hypot(Math.max(cx, w - cx), Math.max(cy, h - cy));

    roomEl.style.willChange = 'clip-path';
    const anim = roomEl.animate(
        {
            clipPath: [
                `circle(0px at ${cx}px ${cy}px)`,
                `circle(${maxRadius}px at ${cx}px ${cy}px)`,
            ],
        },
        {
            duration: 460,
            easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
        }
    );
    anim.onfinish = () => {
        roomEl.style.willChange = '';
        anim.cancel();
    };
}

export function animateFocusRoomExit(sourceRoomEl, triggerRect = null) {
    if (!sourceRoomEl || prefersReducedMotion()) return;

    const w = window.innerWidth;
    const h = window.innerHeight;
    const cx = triggerRect && triggerRect.width > 0 ? triggerRect.left + triggerRect.width / 2 : w / 2;
    const cy = triggerRect && triggerRect.height > 0 ? triggerRect.top + triggerRect.height / 2 : h / 2;
    const maxRadius = Math.hypot(Math.max(cx, w - cx), Math.max(cy, h - cy));

    const clone = sourceRoomEl.cloneNode(true);
    clone.removeAttribute('id');
    clone.removeAttribute('data-testid');
    clone.querySelectorAll('[id]').forEach((el) => el.removeAttribute('id'));
    clone.querySelectorAll('[data-testid]').forEach((el) => el.removeAttribute('data-testid'));
    clone.querySelectorAll('video, audio').forEach((m) => m.remove());

    const origCanvas = sourceRoomEl.querySelector('canvas');
    const cloneCanvas = clone.querySelector('canvas');
    if (origCanvas && cloneCanvas) {
        cloneCanvas.width = origCanvas.width;
        cloneCanvas.height = origCanvas.height;
        const cctx = cloneCanvas.getContext('2d');
        if (cctx) cctx.drawImage(origCanvas, 0, 0);
    }

    Object.assign(clone.style, {
        position: 'fixed',
        inset: '0',
        pointerEvents: 'none',
        zIndex: '96',
        willChange: 'clip-path',
    });

    getExitRoot().appendChild(clone);

    clone.animate(
        {
            clipPath: [
                `circle(${maxRadius}px at ${cx}px ${cy}px)`,
                `circle(0px at ${cx}px ${cy}px)`,
            ],
        },
        {
            duration: 380,
            easing: 'cubic-bezier(0.4, 0, 0.2, 1)',
            fill: 'forwards',
        }
    ).onfinish = () => clone.remove();
}

export function animateSoundPanelEnter(panelEl) {
    if (!panelEl || prefersReducedMotion()) return;
    tweenFromTo(
        panelEl,
        { opacity: 0.1, x: 24, scale: 0.98 },
        { opacity: 1, x: 0, scale: 1 },
        { duration: 0.28, ease: 'expo.out' }
    );
}

export function animateOverlayEnter(backdropEl, cardSelector) {
    if (!backdropEl || prefersReducedMotion()) return;
    tweenFromTo(
        backdropEl,
        { opacity: 0.1 },
        { opacity: 1 },
        { duration: 0.18, ease: 'power2.out', clearProps: 'opacity' }
    );
    const card = backdropEl.querySelector(cardSelector);
    if (card) {
        tweenFromTo(
            card,
            { opacity: 0.12, y: 12, scale: 0.94 },
            { opacity: 1, y: 0, scale: 1 },
            { duration: 0.24, ease: 'back.out(1.55)' }
        );
    }
}

export function animateSnackbarEnter(snackEl) {
    if (!snackEl || prefersReducedMotion()) return;
    tweenFromTo(
        snackEl,
        { y: 16, opacity: 0.08, scale: 0.95 },
        { y: 0, opacity: 1, scale: 1 },
        { duration: 0.26, ease: 'back.out(1.7)' }
    );
}
