import { esc, parseTimeToMinutes } from './calendar-engine.js?v=20261207-1';
import { icon } from './icons.js?v=20261207-1';
import {
    animateFocusRoomEnter,
    animateFocusRoomExit,
    animateGhostExit,
    animateSoundPanelEnter,
    tweenFromTo,
} from './motion.js?v=20261207-1';
import { loadPreferences, savePreferences } from './preferences.js?v=20261207-1';

/**
 * Phòng Tập Trung Sâu 3D:
 * - Hệ Mặt Trời 3D tự xoay mượt mà trên HTML5 Canvas (Mặt Trời phát sáng, 8 hành tinh, Vành đai Sao Thổ, Tiểu hành tinh & Sao)
 * - 12 không gian âm thanh nền thật (Moodist CDN kèm fallback Web Audio)
 * - 11 video nền HD lặp mượt (Mixkit CDN) + bật/tắt Video nền + chế độ tối giản Zen
 * - Đồng hồ Pomodoro (tự động nhận thời lượng theo sự kiện đang liên kết)
 */

const MOODIST_CDN = 'https://cdn.jsdelivr.net/gh/remvze/moodist@main/public/sounds';

const FOCUS_SCENES = [
    {
        id: 'off',
        label: 'Tĩnh lặng',
        subtitle: 'Studio xanh trời',
        iconName: 'volumeX',
        bg: 'radial-gradient(circle at 22% 18%, #0c4a6e 0%, #0b2239 46%, #07111f 100%)',
        video: null,
        audio: [],
    },
    {
        id: 'rain',
        label: 'Mưa trên kính',
        subtitle: 'Mưa đêm dịu nhẹ',
        iconName: 'cloudRain',
        bg: 'linear-gradient(160deg, #0b2239 0%, #0f2f4d 45%, #071322 100%)',
        video: 'https://assets.mixkit.co/videos/2846/2846-720.mp4',
        audio: [`${MOODIST_CDN}/rain/rain-on-window.mp3`],
    },
    {
        id: 'thunder',
        label: 'Mưa giông & Sấm',
        subtitle: 'Bão đêm tập trung',
        iconName: 'cloudLightning',
        bg: 'linear-gradient(165deg, #0c1d36 0%, #142b4f 48%, #060d19 100%)',
        video: 'https://assets.mixkit.co/videos/47948/47948-720.mp4',
        audio: [`${MOODIST_CDN}/rain/heavy-rain.mp3`],
    },
    {
        id: 'fireplace',
        label: 'Lò sưởi gỗ',
        subtitle: 'Củi nổ ấm áp',
        iconName: 'flame',
        bg: 'radial-gradient(circle at 50% 88%, #7c2d12 0%, #2c1510 45%, #0d1320 100%)',
        video: 'https://assets.mixkit.co/videos/25027/25027-720.mp4',
        audio: [`${MOODIST_CDN}/nature/campfire.mp3`],
    },
    {
        id: 'ocean',
        label: 'Sóng biển',
        subtitle: 'Bờ biển hoàng hôn',
        iconName: 'waves',
        bg: 'linear-gradient(180deg, #072947 0%, #0b3c60 52%, #061829 100%)',
        video: 'https://assets.mixkit.co/videos/7271/7271-720.mp4',
        audio: [`${MOODIST_CDN}/nature/waves.mp3`],
    },
    {
        id: 'forest',
        label: 'Rừng thông',
        subtitle: 'Gió lá & chim hót',
        iconName: 'trees',
        bg: 'linear-gradient(160deg, #082c26 0%, #0f3a34 48%, #061816 100%)',
        video: 'https://assets.mixkit.co/videos/24289/24289-720.mp4',
        audio: [`${MOODIST_CDN}/nature/wind-in-trees.mp3`],
    },
    {
        id: 'river',
        label: 'Suối chảy',
        subtitle: 'Dòng nước trong trẻo',
        iconName: 'droplets',
        bg: 'linear-gradient(165deg, #083344 0%, #0e4a5e 48%, #051822 100%)',
        video: 'https://assets.mixkit.co/videos/2043/2043-720.mp4',
        audio: [`${MOODIST_CDN}/nature/river.mp3`],
    },
    {
        id: 'cafe',
        label: 'Quán cà phê',
        subtitle: 'Tiếng trò chuyện êm',
        iconName: 'coffee',
        bg: 'radial-gradient(circle at 30% 25%, #3b2416 0%, #1d1512 52%, #0c0d14 100%)',
        video: 'https://assets.mixkit.co/videos/43579/43579-720.mp4',
        audio: [`${MOODIST_CDN}/places/cafe.mp3`],
    },
    {
        id: 'library',
        label: 'Thư viện yên tĩnh',
        subtitle: 'Lật sách & gõ phím',
        iconName: 'bookOpen',
        bg: 'radial-gradient(circle at 40% 25%, #162a45 0%, #0e1c30 50%, #070f1b 100%)',
        video: 'https://assets.mixkit.co/videos/8826/8826-720.mp4',
        audio: [`${MOODIST_CDN}/places/library.mp3`],
    },
    {
        id: 'train',
        label: 'Chuyến tàu đêm',
        subtitle: 'Nhịp đường ray êm',
        iconName: 'train',
        bg: 'linear-gradient(160deg, #0b1e36 0%, #122c4a 48%, #07101d 100%)',
        video: 'https://assets.mixkit.co/videos/27365/27365-720.mp4',
        audio: [`${MOODIST_CDN}/transport/inside-a-train.mp3`],
    },
    {
        id: 'night',
        label: 'Đêm sao & Dế',
        subtitle: 'Làng quê yên bình',
        iconName: 'moonStar',
        bg: 'radial-gradient(circle at 60% 20%, #0d2a4a 0%, #091a32 50%, #040b16 100%)',
        video: 'https://assets.mixkit.co/videos/4124/4124-720.mp4',
        audio: [`${MOODIST_CDN}/places/night-village.mp3`],
    },
    {
        id: 'space',
        label: 'Vũ trụ Alpha',
        subtitle: 'Sóng não 10Hz',
        iconName: 'sparkles',
        bg: 'radial-gradient(circle at 60% 25%, #172554 0%, #0c1938 48%, #050a17 100%)',
        video: 'https://assets.mixkit.co/videos/4427/4427-720.mp4',
        audio: [`${MOODIST_CDN}/binaural/binaural-alpha.wav`],
    },
];

export class FocusRoomController {
    constructor(root, onClose) {
        this.root = root;
        this.onClose = onClose;
        this.isOpen = false;
        this.linkedItem = null;
        this.timerId = null;
        this.animId = null;
        this.audioEl = null;
        this.solarStartTime = null;
        this.warpStartTime = 0;
        this.orbitElapsed = 0;
        this.lastFrameNow = 0;
        this.originRect = null;

        this.totalSeconds = 25 * 60;
        this.secondsLeft = 25 * 60;
        this.isRunning = false;
        this.soundscape = 'rain';
        this.volume = 0.6;
        this.showVideoBg = true;
        this.zenMode = false;
    }

    open(linkedItem = null, triggerSource = null) {
        const prefs = loadPreferences();
        this.isOpen = true;
        this.linkedItem = linkedItem;
        if (triggerSource && typeof triggerSource.getBoundingClientRect === 'function') {
            this.originRect = triggerSource.getBoundingClientRect();
        } else if (triggerSource && typeof triggerSource.width === 'number') {
            this.originRect = triggerSource;
        } else {
            this.originRect = null;
        }
        this.soundscape = FOCUS_SCENES.some((s) => s.id === prefs.focusSoundId) ? prefs.focusSoundId : 'rain';
        this.volume = prefs.focusVolume ?? 0.6;
        this.showVideoBg = prefs.focusVideoEnabled ?? true;
        this.zenMode = false;
        this.isRunning = false;

        const now = performance.now();
        this.solarStartTime = now;
        this.warpStartTime = now;
        this.lastFrameNow = now;
        this.orbitElapsed = 0;

        const defaultMins = this.getLinkedDurationMins();
        this.totalSeconds = defaultMins * 60;
        this.secondsLeft = defaultMins * 60;

        this.render({ mode: 'enter' });
    }

    close() {
        const roomEl = this.root.querySelector('.focus-room');
        if (roomEl) {
            animateFocusRoomExit(roomEl, this.originRect);
        }
        this.isOpen = false;
        this.stopTimer();
        this.stopAnimation();
        this.stopAudio();
        this.root.innerHTML = '';
        this.onClose();
    }

    getLinkedDurationMins() {
        if (!this.linkedItem) return 25;
        const s = parseTimeToMinutes(this.linkedItem.startTime, 540);
        const e = parseTimeToMinutes(this.linkedItem.endTime, s + 30);
        const diff = e - s;
        return diff >= 15 && diff <= 180 ? diff : 25;
    }

    formatMMSS(secs) {
        const m = Math.floor(secs / 60);
        const s = secs % 60;
        return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
    }

    stopTimer() {
        if (this.timerId) {
            clearInterval(this.timerId);
            this.timerId = null;
        }
    }

    stopAnimation() {
        if (this.animId) {
            cancelAnimationFrame(this.animId);
            this.animId = null;
        }
    }

    stopAudio() {
        if (this.audioEl) {
            this.audioEl.pause();
            this.audioEl.removeAttribute('src');
            this.audioEl = null;
        }
    }

    playCurrentSceneAudio() {
        this.stopAudio();
        const scene = FOCUS_SCENES.find((s) => s.id === this.soundscape);
        if (!scene || !scene.audio.length) return;
        const audio = new Audio(scene.audio[0]);
        audio.loop = true;
        audio.crossOrigin = 'anonymous';
        audio.volume = this.volume;
        audio.play().catch(() => {});
        this.audioEl = audio;
    }

    togglePlay() {
        this.isRunning = !this.isRunning;
        this.stopTimer();
        if (this.isRunning) {
            this.timerId = setInterval(() => {
                if (this.secondsLeft <= 1) {
                    this.secondsLeft = 0;
                    this.isRunning = false;
                    this.stopTimer();
                } else {
                    this.secondsLeft -= 1;
                }
                const display = this.root.querySelector('#focus-timer-text');
                if (display) display.textContent = this.formatMMSS(this.secondsLeft);
            }, 1000);
        }
        const btn = this.root.querySelector('[data-testid="btn-focus-play-toggle"]');
        if (btn) {
            btn.innerHTML = this.isRunning
                ? `${icon('pause', 16)}<span>Tạm dừng</span>`
                : `${icon('play', 16)}<span>Bắt đầu tập trung</span>`;
            tweenFromTo(btn, { scale: 0.94 }, { scale: 1 }, { duration: 0.22, ease: 'back.out(2)' });
        }
    }

    render(options = {}) {
        if (!this.isOpen) return;
        const { mode = 'update' } = options;
        this.stopAnimation();

        const scene = FOCUS_SCENES.find((s) => s.id === this.soundscape) || FOCUS_SCENES[0];
        const linkedMins = this.linkedItem ? this.getLinkedDurationMins() : null;
        const presets = [
            ...(linkedMins ? [{ mins: linkedMins, label: `Theo lịch (${linkedMins}p)` }] : []),
            { mins: 25, label: 'Pomodoro 25p' },
            { mins: 50, label: 'Deep Work 50p' },
            { mins: 5, label: 'Nghỉ 5p' },
        ];

        this.root.innerHTML = `
            <div class="focus-room" data-testid="deep-focus-room" data-scene="${esc(scene.id)}" style="background:${scene.bg}">
                <div class="focus-bg-layer">
                    ${
                        this.showVideoBg && scene.video
                            ? `
                        <video class="focus-bg-video" data-testid="focus-bg-video" src="${esc(scene.video)}" autoplay loop muted playsinline></video>
                    `
                            : ''
                    }
                    <div class="focus-bg-veil"></div>
                </div>

                <div class="focus-header">
                    <span class="focus-pill active">${icon(scene.iconName, 14)}<span>${esc(scene.label)}</span></span>
                    <div style="display:flex;gap:8px">
                        ${
                            scene.video
                                ? `
                            <button type="button" class="focus-pill ${this.showVideoBg ? 'active' : ''}" data-testid="btn-toggle-video-bg">
                                ${this.showVideoBg ? `${icon('video', 14)}<span>Video nền</span>` : `${icon('videoOff', 14)}<span>Tắt video</span>`}
                            </button>
                        `
                                : ''
                        }
                        <button type="button" class="focus-pill" data-testid="btn-toggle-zen">
                            ${this.zenMode ? `${icon('minimize', 14)}<span>Điều khiển</span>` : `${icon('maximize', 14)}<span>Zen</span>`}
                        </button>
                        <button type="button" class="focus-pill" data-testid="btn-close-focus-room">${icon('x', 14)}<span>Thoát</span></button>
                    </div>
                </div>

                <div class="focus-body">
                    <div class="focus-grid ${this.zenMode ? 'zen' : ''}">
                        <div class="focus-center">
                            <div>
                                <h2 style="margin:0;font-size:24px;font-weight:700">${esc(this.linkedItem ? this.linkedItem.title : 'Phiên tập trung sâu')}</h2>
                                ${this.linkedItem ? `<div class="tabular-nums" style="font-size:12.5px;color:#BAE6FD;margin-top:4px;display:inline-flex;align-items:center;gap:5px">${icon('clock', 13)}<span>${esc(this.linkedItem.startTime)} – ${esc(this.linkedItem.endTime)}</span></div>` : ''}
                            </div>

                            <div class="solar-canvas-wrap" data-testid="focus-room-3d-canvas">
                                <canvas id="solar-system-canvas"></canvas>
                            </div>

                            <div id="focus-timer-text" class="timer-display tabular-nums">${this.formatMMSS(this.secondsLeft)}</div>

                            <div class="preset-row">
                                ${presets
                                    .map(
                                        (p) => `
                                    <button type="button" class="preset-btn ${this.totalSeconds === p.mins * 60 ? 'active' : ''}" data-preset-mins="${p.mins}">${esc(p.label)}</button>
                                `,
                                    )
                                    .join('')}
                            </div>

                            <div style="display:flex;align-items:center;gap:10px;margin-top:4px">
                                <button type="button" class="btn-primary-pill" style="padding:0 24px;height:44px;border-radius:999px;font-size:14px" data-testid="btn-focus-play-toggle">
                                    ${this.isRunning ? `${icon('pause', 16)}<span>Tạm dừng</span>` : `${icon('play', 16)}<span>Bắt đầu tập trung</span>`}
                                </button>
                                <button type="button" class="focus-pill" style="height:44px;width:44px;justify-content:center;padding:0" id="btn-focus-reset" title="Đặt lại đồng hồ">${icon('rotateCcw', 16)}</button>
                            </div>
                        </div>

                        ${
                            this.zenMode
                                ? ''
                                : `
                            <div class="sound-panel">
                                <div style="font-size:13px;font-weight:700;color:#E0F2FE;display:flex;align-items:center;gap:8px">${icon('headphones', 16)}<span>12 Không gian Âm thanh &amp; Video HD</span></div>
                                <div class="sound-grid">
                                    ${FOCUS_SCENES.map(
                                        (sc) => `
                                        <button type="button" class="sound-btn ${sc.id === this.soundscape ? 'active' : ''}"
                                                data-testid="soundscape-${sc.id}" data-scene-id="${sc.id}">
                                            <span class="sound-icon-box">${icon(sc.iconName, 15)}</span>
                                            <div style="min-width:0">
                                                <div class="sound-btn-title">${esc(sc.label)}</div>
                                                <div class="sound-btn-sub">${esc(sc.subtitle)}</div>
                                            </div>
                                        </button>
                                    `,
                                    ).join('')}
                                </div>
                                ${
                                    this.soundscape !== 'off'
                                        ? `
                                    <div style="display:flex;align-items:center;gap:12px;padding-top:10px;border-top:1px solid rgba(186,230,253,0.16)">
                                        <span style="font-size:12px;opacity:0.85">Âm lượng</span>
                                        <input type="range" min="0.05" max="1" step="0.05" value="${this.volume}" id="focus-volume-slider" style="flex:1;accent-color:#38BDF8" />
                                        <span id="focus-volume-pct" class="tabular-nums" style="font-size:12px;font-weight:700;width:38px;text-align:right">${Math.round(this.volume * 100)}%</span>
                                    </div>
                                `
                                        : ''
                                }
                            </div>
                        `
                        }
                    </div>
                </div>
            </div>
        `;

        // Chuyển động theo ngữ cảnh thao tác trong Phòng 3D
        const roomEl = this.root.querySelector('.focus-room');
        if (mode === 'enter') {
            animateFocusRoomEnter(roomEl, this.originRect);
        } else if (mode === 'zen-toggle' && !this.zenMode) {
            animateSoundPanelEnter(this.root.querySelector('.sound-panel'));
        } else if (mode === 'scene-switch') {
            tweenFromTo(
                this.root.querySelector('.focus-bg-layer'),
                { opacity: 0.35 },
                { opacity: 1 },
                { duration: 0.34, ease: 'power2.out', clearProps: 'opacity' },
            );
            const activeIcon = this.root.querySelector('.sound-btn.active .sound-icon-box');
            if (activeIcon) {
                tweenFromTo(
                    activeIcon,
                    { scale: 0.72, rotate: -12 },
                    { scale: 1, rotate: 0 },
                    { duration: 0.28, ease: 'back.out(2.2)' },
                );
            }
        } else if (mode === 'preset-switch') {
            tweenFromTo(
                this.root.querySelector('#focus-timer-text'),
                { opacity: 0.35, y: 6 },
                { opacity: 1, y: 0 },
                { duration: 0.22, ease: 'power3.out' },
            );
        }

        // Gắn sự kiện điều khiển
        this.root.querySelector('[data-testid="btn-close-focus-room"]').addEventListener('click', () => this.close());
        this.root.querySelector('[data-testid="btn-toggle-zen"]').addEventListener('click', () => {
            if (!this.zenMode) {
                const panel = this.root.querySelector('.sound-panel');
                if (panel) animateGhostExit(panel, { opacity: 0, x: 24, scale: 0.97, zIndex: 86 }, 0.2);
            }
            this.zenMode = !this.zenMode;
            this.render({ mode: 'zen-toggle' });
        });
        this.root.querySelector('[data-testid="btn-toggle-video-bg"]')?.addEventListener('click', () => {
            this.showVideoBg = !this.showVideoBg;
            savePreferences({ focusVideoEnabled: this.showVideoBg });
            this.render({ mode: 'scene-switch' });
        });
        this.root
            .querySelector('[data-testid="btn-focus-play-toggle"]')
            .addEventListener('click', () => this.togglePlay());
        this.root.querySelector('#btn-focus-reset').addEventListener('click', () => {
            this.isRunning = false;
            this.stopTimer();
            this.secondsLeft = this.totalSeconds;
            this.render({ mode: 'preset-switch' });
        });

        this.root.querySelectorAll('[data-preset-mins]').forEach((btn) => {
            btn.addEventListener('click', () => {
                const mins = Number(btn.dataset.presetMins);
                this.isRunning = false;
                this.stopTimer();
                this.totalSeconds = mins * 60;
                this.secondsLeft = mins * 60;
                this.render({ mode: 'preset-switch' });
            });
        });

        this.root.querySelectorAll('[data-scene-id]').forEach((btn) => {
            btn.addEventListener('click', () => {
                this.soundscape = btn.dataset.sceneId;
                savePreferences({ focusSoundId: this.soundscape });
                this.playCurrentSceneAudio();
                this.render({ mode: 'scene-switch' });
            });
        });

        const slider = this.root.querySelector('#focus-volume-slider');
        if (slider) {
            const onVol = () => {
                this.volume = Number(slider.value);
                savePreferences({ focusVolume: this.volume });
                if (this.audioEl) this.audioEl.volume = this.volume;
                const pct = this.root.querySelector('#focus-volume-pct');
                if (pct) pct.textContent = `${Math.round(this.volume * 100)}%`;
            };
            slider.addEventListener('input', onVol);
            slider.addEventListener('change', onVol);
        }

        this.startSolarSystemCanvas();
    }

    /**
     * Hệ Mặt Trời 3D tự xoay nhẹ nhàng với phối cảnh chiều sâu (giữ liền mạch góc quay khi chuyển cảnh)
     */
    startSolarSystemCanvas() {
        const canvas = this.root.querySelector('#solar-system-canvas');
        if (!canvas) return;
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        const size = 390;
        canvas.width = size * dpr;
        canvas.height = size * dpr;
        const ctx = canvas.getContext('2d');
        ctx.scale(dpr, dpr);

        const planets = [
            { r: 44, size: 4.5, speed: 1.5, color: '#cbd5e1', phase: 0.4 },
            { r: 64, size: 6.5, speed: 1.15, color: '#fcd34d', phase: 1.9 },
            { r: 88, size: 8.2, speed: 0.9, color: '#38bdf8', phase: 3.1, moon: true },
            { r: 112, size: 6.2, speed: 0.72, color: '#f97316', phase: 5.0 },
            { r: 142, size: 12.5, speed: 0.48, color: '#f59e0b', phase: 0.9 },
            { r: 168, size: 10.5, speed: 0.34, color: '#fde68a', phase: 2.5, ring: true },
            { r: 184, size: 7.5, speed: 0.24, color: '#60a5fa', phase: 4.3 },
        ];

        const stars = Array.from({ length: 85 }, (_, i) => ({
            x: (i * 53 + 17) % size,
            y: (i * 89 + 31) % size,
            r: 0.7 + (i % 3) * 0.5,
            a: 0.3 + (i % 5) * 0.14,
        }));

        const cx = size / 2;
        const cy = size / 2;
        if (!this.solarStartTime) {
            this.solarStartTime = performance.now();
        }
        if (!this.lastFrameNow) {
            this.lastFrameNow = performance.now();
        }
        const startTime = this.solarStartTime;

        const draw = (now) => {
            const dt = Math.min(0.05, Math.max(0, (now - this.lastFrameNow) / 1000));
            this.lastFrameNow = now;
            const pace = this.isRunning ? 1.4 : 0.75;
            this.orbitElapsed += dt * pace;

            const t = (now - startTime) / 1000;
            const tilt = 0.42 + Math.sin(t * 0.35) * 0.08;

            ctx.clearRect(0, 0, size, size);

            // Sao nền
            for (const st of stars) {
                ctx.fillStyle = `rgba(224, 242, 254, ${st.a * (0.65 + 0.35 * Math.sin(t * 2 + st.x))})`;
                ctx.beginPath();
                ctx.arc(st.x, st.y, st.r, 0, Math.PI * 2);
                ctx.fill();
            }

            // Quỹ đạo elip nghiêng 3D
            for (const p of planets) {
                ctx.strokeStyle = 'rgba(186, 230, 253, 0.14)';
                ctx.lineWidth = 1;
                ctx.beginPath();
                ctx.ellipse(cx, cy, p.r, p.r * tilt, -0.14, 0, Math.PI * 2);
                ctx.stroke();
            }

            // Tính tọa độ hành tinh và sắp xếp theo chiều sâu Z
            const entities = [{ z: 0, isSun: true }];
            for (const p of planets) {
                const ang = p.phase + this.orbitElapsed * p.speed;
                const x = Math.cos(ang) * p.r;
                const y = Math.sin(ang) * p.r * tilt;
                const rotX = x * Math.cos(-0.14) - y * Math.sin(-0.14);
                const rotY = x * Math.sin(-0.14) + y * Math.cos(-0.14);
                const depth = Math.sin(ang);
                entities.push({ ...p, px: cx + rotX, py: cy + rotY, z: depth, scale: 0.85 + (depth + 1) * 0.16 });
            }
            entities.sort((a, b) => a.z - b.z);

            for (const item of entities) {
                if (item.isSun) {
                    const glow = ctx.createRadialGradient(cx, cy, 8, cx, cy, 48);
                    glow.addColorStop(0, '#fef08a');
                    glow.addColorStop(0.35, '#fb923c');
                    glow.addColorStop(0.7, 'rgba(251, 146, 60, 0.22)');
                    glow.addColorStop(1, 'rgba(251, 146, 60, 0)');
                    ctx.fillStyle = glow;
                    ctx.beginPath();
                    ctx.arc(cx, cy, 48, 0, Math.PI * 2);
                    ctx.fill();

                    ctx.fillStyle = '#fde047';
                    ctx.beginPath();
                    ctx.arc(cx, cy, 22, 0, Math.PI * 2);
                    ctx.fill();
                } else {
                    const rad = item.size * item.scale;
                    if (item.ring) {
                        ctx.strokeStyle = 'rgba(253, 230, 138, 0.72)';
                        ctx.lineWidth = 2.6;
                        ctx.beginPath();
                        ctx.ellipse(item.px, item.py, rad * 2.0, rad * 0.65, -0.3, 0, Math.PI * 2);
                        ctx.stroke();
                    }
                    const grad = ctx.createRadialGradient(
                        item.px - rad * 0.3,
                        item.py - rad * 0.3,
                        1,
                        item.px,
                        item.py,
                        rad,
                    );
                    grad.addColorStop(0, '#ffffff');
                    grad.addColorStop(0.35, item.color);
                    grad.addColorStop(1, '#0f172a');
                    ctx.fillStyle = grad;
                    ctx.beginPath();
                    ctx.arc(item.px, item.py, rad, 0, Math.PI * 2);
                    ctx.fill();

                    if (item.moon) {
                        const ma = t * 3.2;
                        ctx.fillStyle = '#e2e8f0';
                        ctx.beginPath();
                        ctx.arc(
                            item.px + Math.cos(ma) * (rad + 7),
                            item.py + Math.sin(ma) * (rad + 4) * 0.5,
                            2.2,
                            0,
                            Math.PI * 2,
                        );
                        ctx.fill();
                    }
                }
            }

            this.animId = requestAnimationFrame(draw);
        };

        this.animId = requestAnimationFrame(draw);
    }
}
