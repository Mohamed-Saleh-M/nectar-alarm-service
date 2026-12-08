const API_KEY_STORAGE = 'nectarApiKey';
const THEME_STORAGE = 'nectarTheme';

const SVG_SUN = `<svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.93 4.93l1.41 1.41M17.66 17.66l1.41 1.41M2 12h2M20 12h2M4.93 19.07l1.41-1.41M17.66 6.34l1.41-1.41"/></svg>`;
const SVG_MOON = `<svg viewBox="0 0 24 24"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>`;

function getTheme() {
    return localStorage.getItem(THEME_STORAGE) || 'dark';
}

function applyTheme(theme) {
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem(THEME_STORAGE, theme);
    const btn = document.getElementById('themeToggleBtn');
    if (btn) {
        const isDark = theme === 'dark';
        btn.innerHTML = isDark ? SVG_SUN : SVG_MOON;
        btn.title = isDark ? 'Switch to Light Mode' : 'Switch to Dark Mode';
        btn.setAttribute('aria-label', btn.title);
    }
}

function toggleTheme() {
    applyTheme(getTheme() === 'dark' ? 'light' : 'dark');
}

applyTheme(getTheme());

function getApiKey() {
    return localStorage.getItem(API_KEY_STORAGE) || '';
}

function setApiKey(key) {
    localStorage.setItem(API_KEY_STORAGE, key.trim());
    sessionStorage.removeItem(API_KEY_STORAGE);
}

function clearApiKey() {
    localStorage.removeItem(API_KEY_STORAGE);
    sessionStorage.removeItem(API_KEY_STORAGE);
}

function requireAuth() {
    if (!getApiKey()) {
        window.location.replace('/dashboard/login.html');
        return false;
    }
    return true;
}

function logout() {
    clearApiKey();
    window.location.replace('/dashboard/login.html');
}

function setNavStatus(state, message = '') {
    const dot = document.getElementById('navStatusDot');
    if (!dot) return;
    if (state === 'error') {
        dot.classList.remove('is-ok');
        dot.classList.add('is-error');
        const reason = message || 'Connection or API error';
        dot.title = 'API connection error: ' + reason;
        dot.setAttribute('aria-label', 'API connection error: ' + reason);
    } else {
        dot.classList.remove('is-error');
        dot.classList.add('is-ok');
        dot.title = 'API connection healthy — backend reachable';
        dot.setAttribute('aria-label', 'API connection: healthy');
    }
}

function showBanner(type, text) {
    const navDot = document.getElementById('navStatusDot');
    if (navDot) {
        if (type === 'error' && text) {
            setNavStatus('error', text);
            return;
        }
        if (!type) {
            setNavStatus('ok');
        }
    }
    const el = document.getElementById('statusBanner');
    if (!el) return;
    if (!text) {
        el.className = 'banner';
        el.textContent = '';
        return;
    }
    el.className = 'banner ' + type;
    el.textContent = text;
}

function showDialogError(elementId, message) {
    const el = document.getElementById(elementId);
    if (!el) return;
    if (!message) {
        el.className = 'banner';
        el.textContent = '';
        return;
    }
    el.className = 'banner error';
    el.textContent = message;
}

function escapeHtml(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

const uaeTimeOnlyFormatter = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Asia/Dubai',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
});

const uaeDateOnlyFormatter = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Asia/Dubai',
    year: 'numeric',
    month: 'short',
    day: '2-digit'
});

function formatUaeTime(isoUtc) {
    if (!isoUtc) return '-';
    const date = new Date(isoUtc);
    if (Number.isNaN(date.getTime())) return String(isoUtc);
    return `${uaeTimeOnlyFormatter.format(date)} · ${uaeDateOnlyFormatter.format(date)} (GST)`;
}

function formatUaeCell(isoUtc) {
    if (!isoUtc) return '-';
    const date = new Date(isoUtc);
    if (Number.isNaN(date.getTime())) return escapeHtml(String(isoUtc));
    const timeStr = uaeTimeOnlyFormatter.format(date);
    const dateStr = uaeDateOnlyFormatter.format(date);
    return `<div class="time-cell" title="GST (UTC+4) | UTC: ${escapeHtml(isoUtc)}">
        <div class="time-main">${escapeHtml(timeStr)}</div>
        <div class="time-sub">${escapeHtml(dateStr)}</div>
    </div>`;
}

function formatUaeClock(date = new Date()) {
    return uaeTimeOnlyFormatter.format(date);
}

function formatRelativeTime(isoUtc) {
    if (!isoUtc) return '-';
    const then = new Date(isoUtc).getTime();
    if (Number.isNaN(then)) return String(isoUtc);
    const diffMs = Date.now() - then;
    const absMinutes = Math.floor(Math.abs(diffMs) / 60000);
    const hours = Math.floor(absMinutes / 60);
    const days = Math.floor(hours / 24);
    let label;
    if (absMinutes < 1) {
        return 'Just now';
    } else if (absMinutes < 60) {
        label = `${absMinutes}m`;
    } else if (hours < 24) {
        label = `${hours}h ${absMinutes % 60}m`;
    } else {
        label = `${days}d ${hours % 24}h`;
    }
    return diffMs >= 0 ? `${label} ago` : `in ${label}`;
}

const ASSET_TYPE_META = {
    TEMPERATURE_SENSOR: {
        label: 'Temperature Sensor',
        svg: `<svg viewBox="0 0 24 24"><path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4.5 4.5 0 1 0 5 0z"/></svg>`
    },
    WATER_LEAK_SENSOR: {
        label: 'Water Leak Sensor',
        svg: `<svg viewBox="0 0 24 24"><path d="M12 2.69l5.66 5.66a8 8 0 1 1-11.31 0z"/></svg>`
    },
    FCU_CONTROLLER: {
        label: 'FCU Controller',
        svg: `<svg viewBox="0 0 24 24"><path d="M12 12c0-3 2.5-5.5 5-5.5s4 1.5 4 3.5-2 3.5-4.5 3.5H12zm0 0c3 0 5.5 2.5 5.5 5s-1.5 4-3.5 4-3.5-2-3.5-4.5V12zm0 0c0 3-2.5 5.5-5 5.5S3 16 3 14s2-3.5 4.5-3.5H12zm0 0c-3 0-5.5-2.5-5.5-5S8 3 10 3s3.5 2 3.5 4.5V12z"/><circle cx="12" cy="12" r="1.5"/></svg>`
    }
};

function renderAssetIcon(assetType, sizeClass = 'asset-icon-pill') {
    const meta = ASSET_TYPE_META[assetType] || {
        label: assetType || 'Device',
        svg: `<svg viewBox="0 0 24 24"><rect x="4" y="4" width="16" height="16" rx="2"/></svg>`
    };
    return `<span class="${escapeHtml(sizeClass)}" title="${escapeHtml(meta.label)}" aria-label="${escapeHtml(meta.label)}">${meta.svg}</span>`;
}

const METRIC_SYMBOLS = {
    temperature: `<svg viewBox="0 0 24 24"><path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4.5 4.5 0 1 0 5 0z"/></svg>`,
    battery: `<svg viewBox="0 0 24 24"><rect x="2" y="7" width="16" height="10" rx="2"/><line x1="22" y1="11" x2="22" y2="13"/><line x1="6" y1="10" x2="6" y2="14"/><line x1="10" y1="10" x2="10" y2="14"/></svg>`,
    leak: `<svg viewBox="0 0 24 24"><path d="M12 2.69l5.66 5.66a8 8 0 1 1-11.31 0z"/></svg>`,
    fan_state: `<svg viewBox="0 0 24 24"><path d="M12 12c0-3 2.5-5.5 5-5.5s4 1.5 4 3.5-2 3.5-4.5 3.5H12zm0 0c3 0 5.5 2.5 5.5 5s-1.5 4-3.5 4-3.5-2-3.5-4.5V12zm0 0c0 3-2.5 5.5-5 5.5S3 16 3 14s2-3.5 4.5-3.5H12zm0 0c-3 0-5.5-2.5-5.5-5S8 3 10 3s3.5 2 3.5 4.5V12z"/><circle cx="12" cy="12" r="1.5"/></svg>`,
    fault_code: `<svg viewBox="0 0 24 24"><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>`,
    setpoint: `<svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="3"/></svg>`
};

function renderMetricSymbol(metric) {
    const label = formatMetricLabel(metric);
    const svg = METRIC_SYMBOLS[metric] || `<svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="4"/></svg>`;
    return `<span class="metric-symbol" title="${escapeHtml(label)}" aria-label="${escapeHtml(label)}">${svg}</span>`;
}

function formatEnumLabel(value) {
    if (!value) return '-';
    return String(value)
        .split('_')
        .filter(Boolean)
        .map(part => part.charAt(0).toUpperCase() + part.slice(1).toLowerCase())
        .join(' ');
}

function formatMetricLabel(metric) {
    const labels = {
        temperature: 'Temperature',
        battery: 'Battery',
        leak: 'Leak Status',
        fan_state: 'Fan',
        fault_code: 'Fault Status',
        setpoint: 'Setpoint'
    };
    return labels[metric] || metric;
}

function formatReadingBadge(reading) {
    const m = reading.metric;
    const v = reading.value;
    const unit = reading.unit ? ' ' + reading.unit : '';

    if (m === 'leak') {
        return v >= 1
            ? `<span class="badge s-ACTIVE">LEAK</span>`
            : `<span class="badge s-CLEARED">DRY</span>`;
    }
    if (m === 'fan_state') {
        return v >= 1
            ? `<span class="badge s-CLEARED">ON</span>`
            : `<span class="badge s-DISABLED">OFF</span>`;
    }
    if (m === 'fault_code') {
        return v === 0
            ? `<span class="badge s-CLEARED">NORMAL</span>`
            : `<span class="badge s-ACTIVE">FAULT #${escapeHtml(v)}</span>`;
    }
    if (m === 'temperature') {
        const cls = v > 28 ? 's-IN_PROGRESS' : 's-ASSIGNED';
        return `<span class="badge ${cls}">${escapeHtml(v)}${escapeHtml(unit)}</span>`;
    }
    if (m === 'battery') {
        const isLow = (reading.unit === '%' && v < 20) || (reading.unit === 'V' && v < 3.0);
        return `<span class="badge ${isLow ? 's-ACTIVE' : 's-CLEARED'}">${escapeHtml(v)}${escapeHtml(unit)}</span>`;
    }
    return `<span class="badge s-ASSIGNED">${escapeHtml(v)}${escapeHtml(unit)}</span>`;
}

async function apiFetch(path, options = {}, { redirectOn401 = true } = {}) {
    const headers = { ...(options.headers || {}), 'X-API-Key': getApiKey() };
    let res;
    try {
        res = await fetch(path, { ...options, headers });
    } catch (err) {
        const msg = err?.message || 'Failed to fetch';
        setNavStatus('error', msg);
        throw err;
    }
    if (res.status === 401 && redirectOn401) {
        clearApiKey();
        window.location.replace('/dashboard/login.html');
        throw new Error('Session expired or invalid API key');
    }
    if (!res.ok) {
        let errText = res.status + ' ' + res.statusText;
        try {
            const body = await res.json();
            if (body && body.message) errText = body.message;
        } catch (_) {}
        setNavStatus('error', errText);
        throw new Error(errText);
    }
    setNavStatus('ok');
    if (res.status === 204) {
        return null;
    }
    return res.json();
}
