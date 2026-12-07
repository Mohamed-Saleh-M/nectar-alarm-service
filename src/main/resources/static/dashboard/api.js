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
