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
    return sessionStorage.getItem(API_KEY_STORAGE) || '';
}

function setApiKey(key) {
    sessionStorage.setItem(API_KEY_STORAGE, key.trim());
}

function clearApiKey() {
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

function showBanner(type, text) {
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

function escapeHtml(str) {
    return String(str ?? '')
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

const uaeDateFormatter = new Intl.DateTimeFormat('en-GB', {
    timeZone: 'Asia/Dubai',
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
});

function formatUaeTime(isoUtc) {
    if (!isoUtc) return '-';
    const date = new Date(isoUtc);
    if (Number.isNaN(date.getTime())) return String(isoUtc);
    return uaeDateFormatter.format(date) + ' GST';
}

function formatUaeCell(isoUtc) {
    if (!isoUtc) return '-';
    return `<span title="UTC: ${escapeHtml(isoUtc)}">${escapeHtml(formatUaeTime(isoUtc))}</span>`;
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

function renderAssetIcon(assetType) {
    const meta = ASSET_TYPE_META[assetType] || {
        label: assetType || 'Device',
        svg: `<svg viewBox="0 0 24 24"><rect x="4" y="4" width="16" height="16" rx="2"/></svg>`
    };
    return `<span class="asset-icon-pill" title="${escapeHtml(meta.label)}" aria-label="${escapeHtml(meta.label)}">${meta.svg}</span>`;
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
    const res = await fetch(path, { ...options, headers });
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
        throw new Error(errText);
    }
    return res.json();
}
