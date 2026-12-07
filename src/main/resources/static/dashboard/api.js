const API_KEY_STORAGE = 'nectarApiKey';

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
