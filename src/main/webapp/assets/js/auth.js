import { api } from './api.js?v=20261207-26';
import { esc, getLiveClockState } from './calendar-engine.js?v=20261207-1';
import { icon } from './icons.js?v=20261207-25';
import { prefersReducedMotion } from './motion.js?v=20261207-22';

export function getUserInitials(fullName = '') {
    const parts = String(fullName).trim().split(/\s+/).filter(Boolean);
    if (parts.length === 0) return 'FP';
    if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
    return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

function buildClockTicksSvg() {
    let out = '';
    for (let i = 0; i < 12; i++) {
        const angle = i * 30;
        const isMajor = i % 3 === 0;
        const y1 = isMajor ? -33 : -33;
        const y2 = isMajor ? -27.5 : -29.5;
        const cls = isMajor ? 'illus-tick-major' : 'illus-tick-minor';
        out += `<line x1="0" y1="${y1}" x2="0" y2="${y2}" class="${cls}" transform="rotate(${angle})" />`;
    }
    return out;
}

const REGISTER_TILES = [
    { x: 106, y: 130, scatterX: -48, scatterY: -36, accent: '#0EA5E9', kind: 'step-name' },
    { x: 168, y: 130, scatterX: 0, scatterY: -52, accent: '', barW: 24, barColor: '#38BDF8' },
    { x: 230, y: 130, scatterX: 52, scatterY: -34, accent: '#7C3AED', kind: 'step-email' },
    { x: 106, y: 178, scatterX: -56, scatterY: 4, accent: '', barW: 18, barColor: '#10B981' },
    { x: 168, y: 178, scatterX: 0, scatterY: 16, accent: '#F97316', kind: 'plus-core' },
    { x: 230, y: 178, scatterX: 56, scatterY: 6, accent: '', barW: 26, barColor: '#0EA5E9' },
    { x: 106, y: 226, scatterX: -46, scatterY: 44, accent: '#10B981', kind: 'step-pwd' },
    { x: 168, y: 226, scatterX: 2, scatterY: 52, accent: '', barW: 20, barColor: '#FB7185' },
    { x: 230, y: 226, scatterX: 48, scatterY: 42, accent: '#0284C7', kind: 'step-confirm' },
];

function buildRegisterTilesSvg() {
    return REGISTER_TILES.map((t, idx) => {
        if (t.accent) {
            let symbol = '';
            if (t.kind === 'plus-core') {
                symbol = `<g class="illus-plus-icon" transform="translate(${t.x + 27}, ${t.y + 19})">
                    <line x1="-6" y1="0" x2="6" y2="0" stroke="#FFFFFF" stroke-width="2.6" stroke-linecap="round" />
                    <line x1="0" y1="-6" x2="0" y2="6" stroke="#FFFFFF" stroke-width="2.6" stroke-linecap="round" />
                </g>`;
            } else {
                symbol = `<path class="illus-tile-check" d="M${t.x + 21} ${t.y + 19.5} l4 4 l8 -8.5" fill="none" stroke="#FFFFFF" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" />`;
            }
            return `
                <g class="illus-reg-tile is-accent" data-tile-idx="${idx}" data-tile-kind="${t.kind || ''}">
                    <rect x="${t.x}" y="${t.y}" width="54" height="38" rx="11" fill="${t.accent}" />
                    ${symbol}
                </g>
            `;
        }
        return `
            <g class="illus-reg-tile" data-tile-idx="${idx}">
                <rect x="${t.x}" y="${t.y}" width="54" height="38" rx="11" class="illus-slot-rect" />
                <circle cx="${t.x + 14}" cy="${t.y + 14}" r="3.2" fill="${t.barColor}" />
                <rect x="${t.x + 11}" y="${t.y + 24}" width="${t.barW}" height="5" rx="2.5" class="illus-bar-muted" />
            </g>
        `;
    }).join('');
}

export function renderAuthScreen(rootEl, { isDark, onToggleTheme, onAuthSuccess, defaultBaseDate }) {
    let mode = 'login';
    let showPassword = false;
    let isSubmitting = false;
    let clockBonusTurns = 0;
    let manualHourOffset = 0;

    const initialClock = getLiveClockState();
    const baseDate = defaultBaseDate || initialClock.dateStr;

    rootEl.innerHTML = `
        <div class="auth-screen" data-testid="auth-screen">
            <svg class="auth-bg-blueprint" viewBox="0 0 1440 900" preserveAspectRatio="xMidYMid slice" fill="none" aria-hidden="true">
                <defs>
                    <pattern id="auth-bp-grid" width="60" height="60" patternUnits="userSpaceOnUse">
                        <path d="M 60 0 L 0 0 0 60" class="auth-bp-line" />
                    </pattern>
                    <pattern id="auth-bp-cross" width="180" height="180" patternUnits="userSpaceOnUse">
                        <path d="M85.5 90 H94.5 M90 85.5 V94.5" class="auth-bp-plus" />
                    </pattern>
                </defs>

                <rect width="1440" height="900" fill="url(#auth-bp-grid)" />
                <rect width="1440" height="900" fill="url(#auth-bp-cross)" />

                <!-- Vòng cung thước đo thời gian mờ phía nền xa -->
                <circle cx="720" cy="450" r="555" class="auth-bp-orbit-dashed" />
                <circle cx="720" cy="450" r="650" class="auth-bp-orbit-solid" />

                <!-- Các khung phác thảo lịch trình mảnh ở 4 góc biên màn hình -->
                <g class="auth-bp-float auth-bp-float-a">
                    <rect x="86" y="104" width="152" height="58" rx="13" class="auth-bp-card" />
                    <circle cx="106" cy="126" r="3.2" fill="#0EA5E9" fill-opacity="0.55" />
                    <rect x="116" y="123" width="76" height="5" rx="2.5" class="auth-bp-bar" />
                    <rect x="116" y="136" width="46" height="4" rx="2" class="auth-bp-bar-faint" />
                </g>

                <g class="auth-bp-float auth-bp-float-b">
                    <rect x="98" y="692" width="136" height="94" rx="14" class="auth-bp-card" />
                    <line x1="98" y1="720" x2="234" y2="720" class="auth-bp-card-line" />
                    <rect x="114" y="704" width="38" height="4.5" rx="2.25" class="auth-bp-bar" />
                    <rect x="114" y="734" width="24" height="16" rx="4" class="auth-bp-bar-faint" />
                    <rect x="146" y="734" width="24" height="16" rx="4" class="auth-bp-tile-sky" />
                    <rect x="178" y="734" width="24" height="16" rx="4" class="auth-bp-bar-faint" />
                    <rect x="114" y="757" width="24" height="16" rx="4" class="auth-bp-bar-faint" />
                    <rect x="146" y="757" width="24" height="16" rx="4" class="auth-bp-bar-faint" />
                </g>

                <g class="auth-bp-float auth-bp-float-c" transform="translate(1292, 148)">
                    <circle cx="0" cy="0" r="44" class="auth-bp-card" />
                    <circle cx="0" cy="0" r="35" class="auth-bp-orbit-dashed" />
                    <line x1="0" y1="0" x2="0" y2="-20" class="auth-bp-hand" />
                    <line x1="0" y1="0" x2="16" y2="10" class="auth-bp-hand" />
                    <circle cx="0" cy="0" r="2.6" fill="#0EA5E9" fill-opacity="0.55" />
                </g>

                <g class="auth-bp-float auth-bp-float-d">
                    <rect x="1194" y="712" width="156" height="58" rx="13" class="auth-bp-card" />
                    <circle cx="1214" cy="734" r="3.2" fill="#7C3AED" fill-opacity="0.55" />
                    <rect x="1224" y="731" width="84" height="5" rx="2.5" class="auth-bp-bar" />
                    <rect x="1224" y="744" width="52" height="4" rx="2" class="auth-bp-bar-faint" />
                </g>
            </svg>

            <div class="auth-card" data-mode="login">
                <div class="auth-showcase" id="auth-showcase">
                    <svg class="auth-pane-decor" viewBox="0 0 460 536" preserveAspectRatio="none" fill="none" aria-hidden="true">
                        <defs>
                            <pattern id="auth-showcase-dots" width="20" height="20" patternUnits="userSpaceOnUse">
                                <circle cx="10" cy="10" r="1" class="auth-decor-dot" />
                            </pattern>
                        </defs>
                        <rect width="460" height="536" fill="url(#auth-showcase-dots)" />
                        <path d="M14 23 V14 H23 M437 14 H446 V23 M14 513 V522 H23 M437 522 H446 V513" class="auth-corner-bracket" />
                    </svg>

                    <div class="auth-brand-minimal">
                        <span class="auth-brand-logo">${icon('calendarSchedule', 19)}</span>
                        <div class="auth-brand-meta">
                            <span class="auth-brand-title">FlowPlan</span>
                            <span class="auth-brand-tag">Studio Lịch trình &amp; Tập trung</span>
                        </div>
                    </div>

                    <div class="auth-illus-stage" id="auth-illus-stage" title="Chạm để tương tác với lịch trình">
                        <svg class="auth-illus-svg" id="auth-illus-svg" viewBox="0 0 400 350" fill="none" xmlns="http://www.w3.org/2000/svg" role="img" aria-label="Minh họa tương tác Lịch trình &amp; Thời gian">
                            <!-- Tầng 0: Vòng quỹ đạo thời gian kiến trúc -->
                            <g id="illus-layer-orbit" class="illus-orbit-group">
                                <circle cx="196" cy="176" r="142" class="illus-orbit-dashed" />
                                <circle cx="196" cy="176" r="110" class="illus-orbit-solid" />
                                <circle cx="196" cy="34" r="4" class="illus-orbit-node" />
                                <circle cx="338" cy="176" r="4" class="illus-orbit-node" />
                                <circle cx="196" cy="318" r="4" class="illus-orbit-node" />
                                <circle cx="54" cy="176" r="4" class="illus-orbit-node" />
                            </g>

                            <!-- Tầng 1: Bảng Lịch Lật Trung Tâm (Flip-Calendar) -->
                            <g id="illus-layer-calendar">
                                <rect x="92" y="72" width="216" height="218" rx="24" class="illus-board-shadow" />
                                <rect x="86" y="64" width="216" height="218" rx="24" class="illus-board-base" />

                                <!-- Đầu cuốn lịch màu xanh Sky đặc trưng -->
                                <path d="M86 88 A24 24 0 0 1 110 64 H278 A24 24 0 0 1 302 88 V112 H86 Z" class="illus-board-header" />
                                <rect x="108" y="84" width="52" height="7" rx="3.5" fill="#FFFFFF" />
                                <rect x="108" y="95" width="28" height="5" rx="2.5" fill="#BAE6FD" />
                                <circle cx="250" cy="89" r="4" fill="#FFFFFF" />
                                <circle cx="264" cy="89" r="4" fill="#7DD3FC" />
                                <circle cx="278" cy="89" r="4" fill="#7DD3FC" />

                                <!-- 4 Khoen gáy lịch (Calendar Binding Rings) -->
                                <g class="illus-rings">
                                    <circle cx="126" cy="73" r="4.5" fill="#0369A1" />
                                    <rect x="122.5" y="50" width="7" height="23" rx="3.5" class="illus-ring-bar" />
                                    <circle cx="170" cy="73" r="4.5" fill="#0369A1" />
                                    <rect x="166.5" y="50" width="7" height="23" rx="3.5" class="illus-ring-bar" />
                                    <circle cx="218" cy="73" r="4.5" fill="#0369A1" />
                                    <rect x="214.5" y="50" width="7" height="23" rx="3.5" class="illus-ring-bar" />
                                    <circle cx="262" cy="73" r="4.5" fill="#0369A1" />
                                    <rect x="258.5" y="50" width="7" height="23" rx="3.5" class="illus-ring-bar" />
                                </g>

                                <!-- Cảnh A (Đăng nhập): Dòng thời gian & các khối lịch trình (Timeline Bars) -->
                                <g id="illus-scene-login">
                                    <line x1="112" y1="126" x2="112" y2="266" class="illus-axis-line" />
                                    <circle cx="112" cy="146" r="3" fill="#0EA5E9" />
                                    <circle cx="112" cy="195" r="3" fill="#7C3AED" />
                                    <circle cx="112" cy="244" r="3" fill="#10B981" />

                                    <!-- Khối lịch 1 -->
                                    <g class="illus-login-bar" data-bar-idx="0">
                                        <rect x="124" y="128" width="160" height="36" rx="11" class="illus-slot-rect" />
                                        <rect x="131" y="135" width="6" height="22" rx="3" fill="#0EA5E9" />
                                        <rect x="145" y="138" width="84" height="6.5" rx="3.25" class="illus-bar-strong" />
                                        <rect x="145" y="149" width="46" height="5" rx="2.5" class="illus-bar-muted" />
                                        <circle cx="266" cy="146" r="9" fill="#0EA5E9" />
                                        <path d="M262 146.2 l2.8 2.8 l5.5 -5.8" stroke="#FFFFFF" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round" />
                                    </g>

                                    <!-- Khối lịch 2 -->
                                    <g class="illus-login-bar" data-bar-idx="1">
                                        <rect x="124" y="177" width="160" height="36" rx="11" class="illus-slot-rect is-highlight-violet" />
                                        <rect x="131" y="184" width="6" height="22" rx="3" fill="#7C3AED" />
                                        <rect x="145" y="187" width="94" height="6.5" rx="3.25" class="illus-bar-strong" />
                                        <rect x="145" y="198" width="54" height="5" rx="2.5" class="illus-bar-muted" />
                                        <rect x="252" y="189" width="22" height="12" rx="6" fill="#7C3AED" />
                                    </g>

                                    <!-- Khối lịch 3 -->
                                    <g class="illus-login-bar" data-bar-idx="2">
                                        <rect x="124" y="226" width="136" height="36" rx="11" class="illus-slot-rect" />
                                        <rect x="131" y="233" width="6" height="22" rx="3" fill="#10B981" />
                                        <rect x="145" y="236" width="68" height="6.5" rx="3.25" class="illus-bar-strong" />
                                        <rect x="145" y="247" width="38" height="5" rx="2.5" class="illus-bar-muted" />
                                    </g>

                                    <!-- Vạch quét thời gian thực màu cam (Signature Now-Line) -->
                                    <g id="illus-now-laser" class="illus-now-laser">
                                        <line x1="100" y1="170" x2="292" y2="170" stroke="#F97316" stroke-width="2.2" />
                                        <circle cx="100" cy="170" r="4.5" fill="#F97316" />
                                        <rect x="268" y="164" width="24" height="12" rx="6" fill="#F97316" />
                                    </g>
                                </g>

                                <!-- Cảnh B (Đăng ký): Lưới 3x3 Ô Lịch Lắp Ghép Tương Tác -->
                                <g id="illus-scene-register" class="is-scene-hidden">
                                    ${buildRegisterTilesSvg()}
                                </g>

                                <!-- Tờ giấy lịch lật 3D khi chuyển chế độ -->
                                <path id="illus-flip-sheet" class="illus-flip-sheet"
                                      d="M87 112 H301 V258 A23 23 0 0 1 278 281 H110 A23 23 0 0 1 87 258 Z" />
                            </g>

                            <!-- Tầng 2: Đồng hồ Kim Chuẩn Xác (Quỹ đạo tương tác) -->
                            <g id="illus-clock-widget" class="illus-clock-widget" transform="translate(298, 254)">
                                <circle cx="3" cy="5" r="43" class="illus-board-shadow" />
                                <circle cx="0" cy="0" r="43" class="illus-clock-face" />
                                <circle cx="0" cy="0" r="36" class="illus-clock-ring" />
                                ${buildClockTicksSvg()}
                                <g id="illus-clock-hands">
                                    <line id="illus-hand-hour" x1="0" y1="4" x2="0" y2="-18" class="illus-hand-hour" />
                                    <line id="illus-hand-min" x1="0" y1="5" x2="0" y2="-26" class="illus-hand-min" />
                                    <line id="illus-hand-sec" x1="0" y1="7" x2="0" y2="-29" class="illus-hand-sec" />
                                    <circle cx="0" cy="0" r="4" fill="#F97316" />
                                    <circle cx="0" cy="0" r="1.6" fill="#FFFFFF" />
                                </g>
                            </g>

                            <!-- Tầng 3: Các Huy Hiệu Vệ Tinh (Chuông Nhắc Hẹn / Hoàn Thành / Khóa Bảo Mật) -->
                            <g id="illus-sat-bell" class="illus-satellite" transform="translate(308, 92)">
                                <rect x="-20" y="-18" width="44" height="44" rx="14" class="illus-board-shadow" />
                                <rect x="-22" y="-22" width="44" height="44" rx="14" class="illus-sat-card" />
                                <g id="illus-bell-glyph">
                                    <path d="M-7 4 C-7 -4 -5 -9 0 -9 C5 -9 7 -4 7 4 L9 6 H-9 Z" fill="#F97316" />
                                    <circle cx="0" cy="9.5" r="2.3" fill="#F97316" />
                                    <path d="M-12 -8 A14 14 0 0 1 -8 -14" stroke="#F97316" stroke-width="2" stroke-linecap="round" />
                                    <path d="M12 -8 A14 14 0 0 0 8 -14" stroke="#F97316" stroke-width="2" stroke-linecap="round" />
                                </g>
                            </g>

                            <g id="illus-sat-check" class="illus-satellite" transform="translate(76, 242)">
                                <rect x="-18" y="-16" width="40" height="40" rx="13" class="illus-board-shadow" />
                                <rect x="-20" y="-20" width="40" height="40" rx="13" fill="#10B981" />
                                <path d="M-7 0.5 l4.8 4.8 l9.5 -10" stroke="#FFFFFF" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round" />
                            </g>

                            <g id="illus-sat-lock" class="illus-satellite" transform="translate(72, 118)">
                                <rect x="-18" y="-16" width="40" height="40" rx="13" class="illus-board-shadow" />
                                <rect x="-20" y="-20" width="40" height="40" rx="13" fill="#7C3AED" />
                                <path id="illus-lock-shackle" d="M-5 -2 V-6 A5 5 0 0 1 5 -6 V-2" stroke="#FFFFFF" stroke-width="2.3" stroke-linecap="round" />
                                <rect x="-8" y="-2" width="16" height="12" rx="3.5" fill="#FFFFFF" />
                                <circle cx="0" cy="4" r="1.8" fill="#7C3AED" />
                            </g>
                        </svg>
                    </div>

                    <div class="auth-showcase-footer">
                        <div class="auth-slogan-block" id="auth-slogan-block">
                            <div class="auth-slogan-title" id="auth-slogan-title">Sắp xếp lịch trình, giữ trọn sự tập trung.</div>
                            <div class="auth-slogan-sub" id="auth-slogan-sub">Lịch trình trực quan • Gõ nhanh tiếng Việt • Phòng 3D</div>
                        </div>

                        <div class="auth-stage-dots" aria-hidden="true">
                            <button type="button" class="auth-stage-dot active" data-auth-tab="login" tabindex="-1"></button>
                            <button type="button" class="auth-stage-dot" data-auth-tab="register" tabindex="-1"></button>
                        </div>
                    </div>
                </div>

                <div class="auth-form-pane">
                    <svg class="auth-pane-decor auth-form-decor" viewBox="0 0 440 536" preserveAspectRatio="none" fill="none" aria-hidden="true">
                        <defs>
                            <pattern id="auth-form-dots" width="22" height="22" patternUnits="userSpaceOnUse">
                                <circle cx="11" cy="11" r="0.95" class="auth-decor-dot-soft" />
                            </pattern>
                        </defs>
                        <rect x="250" y="0" width="190" height="150" fill="url(#auth-form-dots)" />
                        <rect x="0" y="410" width="170" height="126" fill="url(#auth-form-dots)" />

                        <!-- Vòng cung thước thời gian chìm góc trên phải của Form -->
                        <circle cx="440" cy="0" r="106" class="auth-form-arc-solid" />
                        <circle cx="440" cy="0" r="142" class="auth-form-arc-dashed" />
                        <circle cx="334" cy="0" r="2.2" class="auth-form-arc-node" />
                        <circle cx="365" cy="75" r="2.2" class="auth-form-arc-node" />
                        <circle cx="440" cy="106" r="2.2" class="auth-form-arc-node" />

                        <!-- Thước chia vạch lịch trình siêu mảnh góc dưới phải & dưới trái -->
                        <g class="auth-form-ruler">
                            <line x1="336" y1="518" x2="336" y2="510" />
                            <line x1="346" y1="518" x2="346" y2="513" />
                            <line x1="356" y1="518" x2="356" y2="513" />
                            <line x1="366" y1="518" x2="366" y2="510" />
                            <line x1="376" y1="518" x2="376" y2="513" />
                            <line x1="386" y1="518" x2="386" y2="513" />
                            <line x1="396" y1="518" x2="396" y2="510" />
                            <line x1="406" y1="518" x2="406" y2="513" />
                            <line x1="416" y1="518" x2="416" y2="508" />
                        </g>
                        <path d="M16 24 V16 H24 M416 520 H424 V512" class="auth-corner-bracket" />
                    </svg>

                    <div class="auth-form-top">
                        <div class="auth-tabs" role="tablist">
                            <span class="auth-tab-glider" id="auth-tab-glider" aria-hidden="true"></span>
                            <button type="button" class="auth-tab-btn active" data-auth-tab="login" data-testid="auth-tab-login">
                                Đăng nhập
                            </button>
                            <button type="button" class="auth-tab-btn" data-auth-tab="register" data-testid="auth-tab-register">
                                Đăng ký
                            </button>
                        </div>
                        <button type="button" class="auth-theme-btn" id="btn-auth-theme" title="Chuyển chế độ Sáng/Tối">
                            ${isDark ? icon('sun', 16) : icon('moon', 16)}
                        </button>
                    </div>

                    <div class="auth-heading">
                        <div class="auth-heading-accent" aria-hidden="true">
                            <span class="auth-accent-bar"></span>
                            <span class="auth-accent-dot"></span>
                        </div>
                        <h2 id="auth-heading-title">Đăng nhập</h2>
                    </div>

                    <div id="auth-error-slot" class="auth-error-slot"></div>

                    <form id="auth-form" class="auth-form" novalidate>
                        <div class="auth-collapse-field is-collapsed" id="wrap-auth-fullname">
                            <div class="auth-collapse-inner">
                                <label class="auth-field">
                                    <span class="auth-label">Họ và tên</span>
                                    <div class="auth-input-wrap">
                                        <span class="auth-input-icon">${icon('user', 16)}</span>
                                        <input type="text" id="auth-fullname" data-testid="auth-fullname"
                                               placeholder="Trần Quốc Thái" autocomplete="name" disabled />
                                    </div>
                                </label>
                            </div>
                        </div>

                        <label class="auth-field">
                            <span class="auth-label">Email</span>
                            <div class="auth-input-wrap">
                                <span class="auth-input-icon">${icon('mail', 16)}</span>
                                <input type="email" id="auth-email" data-testid="auth-email"
                                       placeholder="ban@email.com" autocomplete="email" required />
                            </div>
                        </label>

                        <label class="auth-field">
                            <span class="auth-label">Mật khẩu</span>
                            <div class="auth-input-wrap">
                                <span class="auth-input-icon">${icon('lock', 16)}</span>
                                <input type="password" id="auth-password" data-testid="auth-password"
                                       placeholder="Nhập mật khẩu" autocomplete="current-password" required />
                                <button type="button" class="auth-eye-btn" id="btn-toggle-pwd" title="Hiện mật khẩu">
                                    ${icon('eye', 16)}
                                </button>
                            </div>
                        </label>

                        <div class="auth-collapse-field is-collapsed" id="wrap-auth-confirm">
                            <div class="auth-collapse-inner">
                                <label class="auth-field">
                                    <span class="auth-label">Nhập lại mật khẩu</span>
                                    <div class="auth-input-wrap">
                                        <span class="auth-input-icon">${icon('lock', 16)}</span>
                                        <input type="password" id="auth-confirm" data-testid="auth-confirm"
                                               placeholder="Xác nhận mật khẩu" autocomplete="new-password" disabled />
                                    </div>
                                </label>
                            </div>
                        </div>

                        <label class="auth-remember-row">
                            <input type="checkbox" id="auth-remember" class="auth-check-native" checked />
                            <span class="auth-check-box" aria-hidden="true">${icon('check', 12)}</span>
                            <span class="auth-remember-text">Lưu phiên 90 ngày</span>
                        </label>

                        <button type="submit" class="auth-submit-btn" id="btn-auth-submit" data-testid="auth-submit">
                            <span class="auth-submit-label" id="auth-submit-label">Đăng nhập</span>
                            <span class="auth-submit-arrow" id="auth-submit-arrow">${icon('arrowRight', 16)}</span>
                        </button>
                    </form>

                    <div class="auth-switch-hint" id="auth-switch-hint">
                        <span>Chưa có tài khoản?</span>
                        <button type="button" data-auth-tab="register">Đăng ký</button>
                    </div>
                </div>
            </div>
        </div>
    `;

    const cardEl = rootEl.querySelector('.auth-card');
    const showcaseEl = rootEl.querySelector('#auth-showcase');
    const illusStage = rootEl.querySelector('#auth-illus-stage');
    const orbitGroup = rootEl.querySelector('#illus-layer-orbit');
    const calGroup = rootEl.querySelector('#illus-layer-calendar');
    const sceneLogin = rootEl.querySelector('#illus-scene-login');
    const sceneRegister = rootEl.querySelector('#illus-scene-register');
    const flipSheet = rootEl.querySelector('#illus-flip-sheet');
    const nowLaser = rootEl.querySelector('#illus-now-laser');
    const clockWidget = rootEl.querySelector('#illus-clock-widget');
    const handHour = rootEl.querySelector('#illus-hand-hour');
    const handMin = rootEl.querySelector('#illus-hand-min');
    const handSec = rootEl.querySelector('#illus-hand-sec');
    const satBell = rootEl.querySelector('#illus-sat-bell');
    const bellGlyph = rootEl.querySelector('#illus-bell-glyph');
    const satCheck = rootEl.querySelector('#illus-sat-check');
    const satLock = rootEl.querySelector('#illus-sat-lock');
    const lockShackle = rootEl.querySelector('#illus-lock-shackle');
    const stageDots = rootEl.querySelectorAll('.auth-stage-dot');
    const sloganBlock = rootEl.querySelector('#auth-slogan-block');
    const sloganTitle = rootEl.querySelector('#auth-slogan-title');
    const sloganSub = rootEl.querySelector('#auth-slogan-sub');

    const gliderEl = rootEl.querySelector('#auth-tab-glider');
    const tabLoginBtn = rootEl.querySelector('[data-testid="auth-tab-login"]');
    const tabRegisterBtn = rootEl.querySelector('[data-testid="auth-tab-register"]');
    const themeBtn = rootEl.querySelector('#btn-auth-theme');
    const headingEl = rootEl.querySelector('#auth-heading-title');
    const errorSlot = rootEl.querySelector('#auth-error-slot');
    const wrapFullname = rootEl.querySelector('#wrap-auth-fullname');
    const wrapConfirm = rootEl.querySelector('#wrap-auth-confirm');
    const inputFullname = rootEl.querySelector('#auth-fullname');
    const inputEmail = rootEl.querySelector('#auth-email');
    const inputPassword = rootEl.querySelector('#auth-password');
    const inputConfirm = rootEl.querySelector('#auth-confirm');
    const inputRemember = rootEl.querySelector('#auth-remember');
    const eyeBtn = rootEl.querySelector('#btn-toggle-pwd');
    const submitBtn = rootEl.querySelector('#btn-auth-submit');
    const submitLabel = rootEl.querySelector('#auth-submit-label');
    const submitArrow = rootEl.querySelector('#auth-submit-arrow');
    const switchHint = rootEl.querySelector('#auth-switch-hint');

    let clockBasePos = { x: 298, y: 254 };
    let bellBasePos = { x: 308, y: 92 };
    let checkBasePos = { x: 76, y: 242 };
    let lockBasePos = { x: 72, y: 118 };
    let parallaxX = 0;
    let parallaxY = 0;

    const applyLayerPositions = () => {
        calGroup.style.transform = `translate(${(parallaxX * 5).toFixed(2)}px, ${(parallaxY * 5).toFixed(2)}px)`;
        orbitGroup.style.transform = `translate(${(-parallaxX * 3).toFixed(2)}px, ${(-parallaxY * 3).toFixed(2)}px) rotate(${mode === 'register' ? 22 : 0}deg)`;
        clockWidget.setAttribute(
            'transform',
            `translate(${(clockBasePos.x + parallaxX * 10).toFixed(2)}, ${(clockBasePos.y + parallaxY * 10).toFixed(2)})`
        );
        satBell.setAttribute(
            'transform',
            `translate(${(bellBasePos.x + parallaxX * 8).toFixed(2)}, ${(bellBasePos.y - parallaxY * 7).toFixed(2)})`
        );
        satCheck.setAttribute(
            'transform',
            `translate(${(checkBasePos.x - parallaxX * 8).toFixed(2)}, ${(checkBasePos.y + parallaxY * 8).toFixed(2)})`
        );
        satLock.setAttribute(
            'transform',
            `translate(${(lockBasePos.x - parallaxX * 7).toFixed(2)}, ${(lockBasePos.y - parallaxY * 6).toFixed(2)})`
        );
    };

    const updateClockHands = () => {
        const now = new Date();
        const secs = now.getSeconds();
        const mins = now.getMinutes() + secs / 60;
        const hrs = ((now.getHours() + manualHourOffset) % 12) + mins / 60;
        const modeOffsetDeg = mode === 'register' ? 360 * clockBonusTurns - 115 : 360 * clockBonusTurns;
        handHour.style.transform = `rotate(${(hrs * 30 + modeOffsetDeg).toFixed(1)}deg)`;
        handMin.style.transform = `rotate(${(mins * 6 + modeOffsetDeg * 1.5).toFixed(1)}deg)`;
        handSec.style.transform = `rotate(${(secs * 6).toFixed(1)}deg)`;
    };

    updateClockHands();
    const clockTimer = setInterval(() => {
        if (!rootEl.contains(cardEl)) {
            clearInterval(clockTimer);
            return;
        }
        updateClockHands();
    }, 1000);

    const ringBell = () => {
        if (prefersReducedMotion() || typeof bellGlyph?.animate !== 'function') return;
        bellGlyph.animate(
            [
                { transform: 'rotate(0deg)' },
                { transform: 'rotate(16deg)' },
                { transform: 'rotate(-14deg)' },
                { transform: 'rotate(10deg)' },
                { transform: 'rotate(-6deg)' },
                { transform: 'rotate(0deg)' },
            ],
            { duration: 520, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' }
        );
    };

    const pulseElement = (el, scalePeak = 1.12) => {
        if (!el || prefersReducedMotion() || typeof el.animate !== 'function') return;
        el.animate(
            [
                { transform: 'scale(1)' },
                { transform: `scale(${scalePeak})` },
                { transform: 'scale(1)' },
            ],
            { duration: 300, easing: 'cubic-bezier(0.34, 1.56, 0.64, 1)' }
        );
    };

    const tweenSatellitesToMode = (isRegister) => {
        const targetClock = isRegister ? { x: 92, y: 256 } : { x: 298, y: 254 };
        const targetBell = isRegister ? { x: 308, y: 242 } : { x: 308, y: 92 };
        const targetCheck = isRegister ? { x: 308, y: 98 } : { x: 76, y: 242 };
        const targetLock = isRegister ? { x: 74, y: 132 } : { x: 72, y: 118 };

        if (prefersReducedMotion()) {
            clockBasePos = targetClock;
            bellBasePos = targetBell;
            checkBasePos = targetCheck;
            lockBasePos = targetLock;
            applyLayerPositions();
            return;
        }

        const startClock = { ...clockBasePos };
        const startBell = { ...bellBasePos };
        const startCheck = { ...checkBasePos };
        const startLock = { ...lockBasePos };
        const startTs = performance.now();
        const dur = 460;

        const step = (now) => {
            const raw = Math.min(1, (now - startTs) / dur);
            // Đường cong đàn hồi nhẹ (spring overshoot) cho quỹ đạo vệ tinh
            const c1 = 1.35;
            const c3 = c1 + 1;
            const eased = 1 + c3 * Math.pow(raw - 1, 3) + c1 * Math.pow(raw - 1, 2);
            const arcLift = Math.sin(raw * Math.PI) * -18;

            clockBasePos = {
                x: startClock.x + (targetClock.x - startClock.x) * eased,
                y: startClock.y + (targetClock.y - startClock.y) * eased + arcLift,
            };
            bellBasePos = {
                x: startBell.x + (targetBell.x - startBell.x) * eased,
                y: startBell.y + (targetBell.y - startBell.y) * eased,
            };
            checkBasePos = {
                x: startCheck.x + (targetCheck.x - startCheck.x) * eased,
                y: startCheck.y + (targetCheck.y - startCheck.y) * eased - arcLift * 0.6,
            };
            lockBasePos = {
                x: startLock.x + (targetLock.x - startLock.x) * eased,
                y: startLock.y + (targetLock.y - startLock.y) * eased,
            };
            applyLayerPositions();

            if (raw < 1) {
                requestAnimationFrame(step);
            }
        };
        requestAnimationFrame(step);
    };

    const animateCalendarMorph = (isRegister) => {
        if (!prefersReducedMotion() && typeof flipSheet?.animate === 'function') {
            flipSheet.animate(
                [
                    { opacity: 0, transform: 'scaleY(0.05)' },
                    { opacity: 0.92, transform: 'scaleY(1)', offset: 0.42 },
                    { opacity: 0, transform: 'scaleY(0.08)' },
                ],
                { duration: 360, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' }
            );
        }

        sceneLogin.classList.toggle('is-scene-hidden', isRegister);
        sceneRegister.classList.toggle('is-scene-hidden', !isRegister);

        if (prefersReducedMotion()) return;

        if (isRegister) {
            sceneRegister.querySelectorAll('.illus-reg-tile').forEach((tileEl, idx) => {
                const spec = REGISTER_TILES[idx];
                if (typeof tileEl.animate === 'function') {
                    tileEl.animate(
                        [
                            {
                                opacity: 0,
                                transform: `translate(${spec.scatterX}px, ${spec.scatterY}px) scale(0.65)`,
                            },
                            {
                                opacity: 1,
                                transform: 'translate(0px, 0px) scale(1)',
                            },
                        ],
                        {
                            duration: 420,
                            delay: 40 + idx * 32,
                            easing: 'cubic-bezier(0.34, 1.56, 0.64, 1)',
                            fill: 'both',
                        }
                    );
                }
            });
            const plusIcon = sceneRegister.querySelector('.illus-plus-icon');
            if (typeof plusIcon?.animate === 'function') {
                plusIcon.animate(
                    [
                        { transform: 'translate(195px, 197px) rotate(-180deg) scale(0.4)' },
                        { transform: 'translate(195px, 197px) rotate(0deg) scale(1)' },
                    ],
                    { duration: 480, delay: 140, easing: 'cubic-bezier(0.34, 1.56, 0.64, 1)' }
                );
            }
        } else {
            sceneLogin.querySelectorAll('.illus-login-bar').forEach((barEl, idx) => {
                if (typeof barEl.animate === 'function') {
                    barEl.animate(
                        [
                            { opacity: 0, transform: 'translateX(-28px) scaleX(0.9)' },
                            { opacity: 1, transform: 'translateX(0px) scaleX(1)' },
                        ],
                        {
                            duration: 360,
                            delay: 45 + idx * 55,
                            easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
                            fill: 'both',
                        }
                    );
                }
            });
            if (typeof nowLaser?.animate === 'function') {
                nowLaser.animate(
                    [
                        { opacity: 0, transform: 'translateY(-36px)' },
                        { opacity: 1, transform: 'translateY(0px)' },
                    ],
                    { duration: 440, delay: 90, easing: 'cubic-bezier(0.22, 1, 0.36, 1)', fill: 'both' }
                );
            }
        }
    };

    const syncFormProgressToIllustration = () => {
        const hasName = inputFullname.value.trim().length >= 2;
        const hasEmail = inputEmail.value.trim().includes('@');
        const hasPwd = inputPassword.value.length >= 6;
        const hasConfirm = hasPwd && inputConfirm.value === inputPassword.value;

        const map = {
            'step-name': hasName,
            'step-email': hasEmail,
            'step-pwd': hasPwd,
            'step-confirm': hasConfirm,
        };
        Object.entries(map).forEach(([kind, done]) => {
            const tile = sceneRegister.querySelector(`[data-tile-kind="${kind}"]`);
            if (tile) {
                const wasDone = tile.classList.contains('is-complete');
                tile.classList.toggle('is-complete', done);
                if (!wasDone && done) {
                    pulseElement(tile.firstElementChild, 1.08);
                }
            }
        });

        if (mode === 'login') {
            const laserOffset = (hasEmail ? 16 : 0) + (inputPassword.value.length > 0 ? 32 : 0);
            nowLaser.style.transform = `translateY(${laserOffset}px)`;
        }
    };

    const renderError = (msg) => {
        if (!msg) {
            errorSlot.innerHTML = '';
            return;
        }
        errorSlot.innerHTML = `
            <div class="auth-error-banner" data-testid="auth-error">
                <span class="auth-error-icon">${icon('alertTriangle', 15)}</span>
                <span>${esc(msg)}</span>
            </div>
        `;
        const banner = errorSlot.firstElementChild;
        if (banner && !prefersReducedMotion() && typeof banner.animate === 'function') {
            banner.animate(
                [
                    { opacity: 0, transform: 'translateY(-6px)' },
                    { opacity: 1, transform: 'translateY(0)' },
                ],
                { duration: 200, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' }
            );
        }
    };

    const switchMode = (nextMode) => {
        if (nextMode === mode || isSubmitting) return;
        const dir = nextMode === 'register' ? 1 : -1;
        mode = nextMode;
        const isRegister = mode === 'register';

        cardEl.dataset.mode = mode;
        gliderEl.style.transform = isRegister ? 'translateX(100%)' : 'translateX(0%)';
        tabLoginBtn.classList.toggle('active', !isRegister);
        tabRegisterBtn.classList.toggle('active', isRegister);
        stageDots.forEach((d) => d.classList.toggle('active', d.dataset.authTab === mode));

        wrapFullname.classList.toggle('is-collapsed', !isRegister);
        wrapConfirm.classList.toggle('is-collapsed', !isRegister);
        inputFullname.disabled = !isRegister;
        inputConfirm.disabled = !isRegister;
        inputPassword.placeholder = isRegister ? 'Tối thiểu 6 ký tự' : 'Nhập mật khẩu';
        inputPassword.autocomplete = isRegister ? 'new-password' : 'current-password';

        renderError('');

        headingEl.textContent = isRegister ? 'Tạo tài khoản' : 'Đăng nhập';
        submitLabel.textContent = isRegister ? 'Tạo tài khoản' : 'Đăng nhập';
        sloganTitle.textContent = isRegister
            ? 'Khởi tạo không gian thời gian của riêng bạn.'
            : 'Sắp xếp lịch trình, giữ trọn sự tập trung.';
        sloganSub.textContent = isRegister
            ? '5 bộ lịch màu • Thống kê Time DNA • Lưu phiên 90 ngày'
            : 'Lịch trình trực quan • Gõ nhanh tiếng Việt • Phòng 3D';
        switchHint.innerHTML = isRegister
            ? '<span>Đã có tài khoản?</span> <button type="button" data-auth-tab="login">Đăng nhập</button>'
            : '<span>Chưa có tài khoản?</span> <button type="button" data-auth-tab="register">Đăng ký</button>';

        if (!prefersReducedMotion()) {
            [headingEl, submitLabel, sloganBlock].forEach((el) => {
                if (typeof el?.animate === 'function') {
                    el.animate(
                        [
                            { opacity: 0, transform: `translateX(${dir * 14}px)` },
                            { opacity: 1, transform: 'translateX(0)' },
                        ],
                        { duration: 240, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' }
                    );
                }
            });
        }

        clockBonusTurns += dir;
        updateClockHands();
        animateCalendarMorph(isRegister);
        tweenSatellitesToMode(isRegister);
        ringBell();
        syncFormProgressToIllustration();
    };

    // Tương tác rê chuột Parallax 3D trên hình minh họa
    showcaseEl.addEventListener('pointermove', (e) => {
        if (prefersReducedMotion()) return;
        const rect = showcaseEl.getBoundingClientRect();
        if (rect.width < 10 || rect.height < 10) return;
        parallaxX = ((e.clientX - rect.left) / rect.width - 0.5) * 2;
        parallaxY = ((e.clientY - rect.top) / rect.height - 0.5) * 2;
        applyLayerPositions();
    });

    showcaseEl.addEventListener('pointerleave', () => {
        parallaxX = 0;
        parallaxY = 0;
        applyLayerPositions();
    });

    // Chạm trực tiếp vào hình minh họa -> Quay kim đồng hồ, rung chuông & tạo sóng tương tác trên lịch
    illusStage.addEventListener('click', () => {
        manualHourOffset = (manualHourOffset + 2) % 12;
        updateClockHands();
        ringBell();
        animateCalendarMorph(mode === 'register');
    });

    cardEl.addEventListener('click', (e) => {
        const tabTrigger = e.target.closest('[data-auth-tab]');
        if (tabTrigger) {
            switchMode(tabTrigger.dataset.authTab);
        }
    });

    [inputFullname, inputEmail, inputPassword, inputConfirm].forEach((inp) => {
        inp.addEventListener('input', syncFormProgressToIllustration);
    });

    inputPassword.addEventListener('focus', () => {
        lockShackle.setAttribute('transform', 'translate(0, 0)');
        pulseElement(satLock.querySelector('rect:nth-child(2)'), 1.1);
    });

    themeBtn.addEventListener('click', (e) => {
        isDark = onToggleTheme(e.currentTarget);
        themeBtn.innerHTML = isDark ? icon('sun', 16) : icon('moon', 16);
    });

    eyeBtn.addEventListener('click', () => {
        showPassword = !showPassword;
        const nextType = showPassword ? 'text' : 'password';
        inputPassword.type = nextType;
        inputConfirm.type = nextType;
        eyeBtn.title = showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu';
        eyeBtn.innerHTML = icon(showPassword ? 'eyeOff' : 'eye', 16);
        // Còng ổ khóa trên hình minh họa mở/đóng đồng bộ khi bấm nút Mắt
        lockShackle.setAttribute('transform', showPassword ? 'translate(0, -3.2)' : 'translate(0, 0)');
    });

    rootEl.querySelector('#auth-form').addEventListener('submit', async (e) => {
        e.preventDefault();
        if (isSubmitting) return;
        const isRegister = mode === 'register';
        const fullName = inputFullname.value.trim();
        const email = inputEmail.value.trim();
        const password = inputPassword.value;
        const confirm = inputConfirm.value;
        const rememberMe = Boolean(inputRemember.checked);

        renderError('');

        if (isRegister && password !== confirm) {
            renderError('Mật khẩu xác nhận chưa khớp.');
            return;
        }

        isSubmitting = true;
        submitBtn.disabled = true;
        submitLabel.textContent = 'Đang xử lý...';
        submitArrow.style.display = 'none';
        ringBell();

        try {
            const res = isRegister
                ? await api.registerAccount(fullName, email, password, rememberMe, baseDate)
                : await api.loginAccount(email, password, rememberMe);
            clearInterval(clockTimer);
            onAuthSuccess(res.user, isRegister);
        } catch (err) {
            isSubmitting = false;
            submitBtn.disabled = false;
            submitLabel.textContent = isRegister ? 'Tạo tài khoản' : 'Đăng nhập';
            submitArrow.style.display = 'inline-flex';
            renderError(err?.message || 'Không thể xác thực tài khoản. Vui lòng thử lại.');
        }
    });
}
