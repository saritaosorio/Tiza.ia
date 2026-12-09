/* ==============================================================
   Tiza.ia - Cliente web (JavaScript nativo, sin frameworks)
   ============================================================== */
(() => {
    'use strict';

    // ---------------------------------------------------------------
    // Configuración y estado
    // ---------------------------------------------------------------

    const STORAGE_KEYS = {
        token: 'tiza.token',
        email: 'tiza.email',
        plan: 'tiza.plan',
        rol: 'tiza.rol',
        institucion: 'tiza.institucion'
    };

    const PLAN_LABELS = {
        BASICO: 'Plan Básico',
        AVANZADO: 'Plan Avanzado'
    };

    const MAX_TEXTAREA_HEIGHT = 220;

    const state = {
        authMode: 'login',      // 'login' | 'register'
        consultas: [],          // historial, más reciente primero
        activeId: null,         // consulta seleccionada en el historial
        pending: false,         // hay una consulta en curso
        viewId: 0               // cambia cada vez que se limpia/cambia la vista del chat
    };

    // ---------------------------------------------------------------
    // Referencias al DOM
    // ---------------------------------------------------------------

    const $ = (id) => document.getElementById(id);

    const el = {
        authView: $('auth-view'),
        appView: $('app-view'),

        tabLogin: $('tab-login'),
        tabRegister: $('tab-register'),
        authTitle: $('auth-title'),
        authSubtitle: $('auth-subtitle'),
        authForm: $('auth-form'),
        authEmail: $('auth-email'),
        authPassword: $('auth-password'),
        authInstitucion: $('auth-institucion'),
        fieldInstitucion: $('field-institucion'),
        authError: $('auth-error'),
        authSubmit: $('auth-submit'),

        sidebar: $('sidebar'),
        sidebarOpen: $('sidebar-open'),
        sidebarClose: $('sidebar-close'),
        sidebarBackdrop: $('sidebar-backdrop'),
        profileAvatar: $('profile-avatar'),
        profileEmail: $('profile-email'),
        profileInstitution: $('profile-institution'),
        profilePlan: $('profile-plan'),
        newQueryBtn: $('new-query-btn'),
        historyList: $('history-list'),
        historyStatus: $('history-status'),
        logoutBtn: $('logout-btn'),

        chatScroll: $('chat-scroll'),
        welcome: $('welcome'),
        messages: $('messages'),
        promptForm: $('prompt-form'),
        promptInput: $('prompt-input'),
        sendBtn: $('send-btn')
    };

    // ---------------------------------------------------------------
    // Sesión (localStorage + JWT)
    // ---------------------------------------------------------------

    function storageGet(key) {
        try {
            return localStorage.getItem(key);
        } catch (e) {
            return null;
        }
    }

    function storageSet(key, value) {
        try {
            if (value === null || value === undefined) {
                localStorage.removeItem(key);
            } else {
                localStorage.setItem(key, String(value));
            }
        } catch (e) {
            /* almacenamiento no disponible (modo privado estricto): la sesión dura lo que la pestaña */
        }
    }

    function saveSession(auth) {
        storageSet(STORAGE_KEYS.token, auth.token);
        storageSet(STORAGE_KEYS.email, auth.email);
        storageSet(STORAGE_KEYS.plan, auth.plan);
        storageSet(STORAGE_KEYS.rol, auth.rol);
        storageSet(STORAGE_KEYS.institucion, auth.institucion);
    }

    function clearSession() {
        Object.values(STORAGE_KEYS).forEach((key) => storageSet(key, null));
    }

    function getSession() {
        const token = storageGet(STORAGE_KEYS.token);
        if (!token || isTokenExpired(token)) {
            return null;
        }
        return {
            token,
            email: storageGet(STORAGE_KEYS.email) || '',
            plan: storageGet(STORAGE_KEYS.plan) || 'BASICO',
            rol: storageGet(STORAGE_KEYS.rol) || '',
            institucion: storageGet(STORAGE_KEYS.institucion) || ''
        };
    }

    /** Lee el claim "exp" del JWT (sin verificar la firma: eso lo hace el servidor). */
    function isTokenExpired(token) {
        try {
            const payload = token.split('.')[1];
            const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
            const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
            const claims = JSON.parse(atob(padded));
            return typeof claims.exp === 'number' && claims.exp * 1000 <= Date.now();
        } catch (e) {
            return true;
        }
    }

    // ---------------------------------------------------------------
    // Cliente HTTP (fetch)
    // ---------------------------------------------------------------

    class ApiError extends Error {
        constructor(status, message) {
            super(message);
            this.status = status;
        }
    }

    async function api(path, { method = 'GET', body, auth = true } = {}) {
        const headers = { Accept: 'application/json' };
        if (body !== undefined) {
            headers['Content-Type'] = 'application/json';
        }
        if (auth) {
            const token = storageGet(STORAGE_KEYS.token);
            if (token) {
                headers.Authorization = `Bearer ${token}`;
            }
        }

        let response;
        try {
            response = await fetch(path, {
                method,
                headers,
                body: body !== undefined ? JSON.stringify(body) : undefined
            });
        } catch (e) {
            throw new ApiError(0, 'No fue posible conectar con el servidor. Verifique su conexión e intente de nuevo.');
        }

        const data = await readJson(response);

        if (!response.ok) {
            if (response.status === 401 && auth) {
                logout('Su sesión expiró. Inicie sesión de nuevo para continuar.');
            }
            throw new ApiError(response.status, errorMessage(data, response.status));
        }
        return data;
    }

    async function readJson(response) {
        const text = await response.text();
        if (!text) {
            return null;
        }
        try {
            return JSON.parse(text);
        } catch (e) {
            return null;
        }
    }

    /** Extrae un mensaje legible de una respuesta RFC 7807 (ProblemDetail). */
    function errorMessage(data, status) {
        if (data && data.errors && typeof data.errors === 'object') {
            const fieldErrors = Object.values(data.errors).filter(Boolean);
            if (fieldErrors.length) {
                return fieldErrors.join('. ');
            }
        }
        if (data && data.detail) {
            return data.detail;
        }
        switch (status) {
            case 400: return 'La solicitud no es válida.';
            case 401: return 'Se requiere iniciar sesión.';
            case 403: return 'No tiene permisos para esta acción.';
            case 409: return 'El recurso ya existe.';
            case 502: return 'El asistente de IA no está disponible en este momento.';
            default: return 'Ocurrió un error inesperado. Intente de nuevo.';
        }
    }

    // ---------------------------------------------------------------
    // Utilidades
    // ---------------------------------------------------------------

    function escapeHtml(text) {
        return String(text)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#39;');
    }

    /** LocalDateTime de Spring ("2026-11-29T10:15:30.123456") -> Date en hora local. */
    function parseDate(value) {
        if (!value) {
            return null;
        }
        const normalized = String(value).replace(/(\.\d{3})\d+/, '$1');
        const date = new Date(normalized);
        return Number.isNaN(date.getTime()) ? null : date;
    }

    const fullDateFormat = new Intl.DateTimeFormat('es-CO', { dateStyle: 'medium', timeStyle: 'short' });
    const timeFormat = new Intl.DateTimeFormat('es-CO', { hour: 'numeric', minute: '2-digit' });
    const shortDateFormat = new Intl.DateTimeFormat('es-CO', { day: 'numeric', month: 'short', year: 'numeric' });

    function formatFull(value) {
        const date = parseDate(value);
        return date ? fullDateFormat.format(date) : '';
    }

    function formatHistoryDate(value) {
        const date = parseDate(value);
        if (!date) {
            return '';
        }
        const today = new Date();
        const sameDay = date.getFullYear() === today.getFullYear()
            && date.getMonth() === today.getMonth()
            && date.getDate() === today.getDate();
        return sameDay ? `Hoy, ${timeFormat.format(date)}` : shortDateFormat.format(date);
    }

    /**
     * Convierte el Markdown básico que devuelve Gemini en HTML seguro.
     * Todo el texto se escapa ANTES de aplicar el formato, y solo se insertan
     * etiquetas fijas sin atributos, por lo que no hay vía de inyección de HTML.
     */
    function renderMarkdown(source) {
        const lines = escapeHtml(source.replace(/\r\n?/g, '\n')).split('\n');
        const html = [];
        let paragraph = [];
        let listType = null;
        let listItems = [];

        const inline = (text) => text
            .replace(/`([^`]+)`/g, '<code>$1</code>')
            .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
            .replace(/__(.+?)__/g, '<strong>$1</strong>')
            .replace(/(^|[^*\w])\*(?!\s)(.+?)\*(?!\*)/g, '$1<em>$2</em>');

        const flushParagraph = () => {
            if (paragraph.length) {
                html.push(`<p>${paragraph.map(inline).join('<br>')}</p>`);
                paragraph = [];
            }
        };

        const flushList = () => {
            if (listType) {
                html.push(`<${listType}>${listItems.map((item) => `<li>${inline(item)}</li>`).join('')}</${listType}>`);
                listType = null;
                listItems = [];
            }
        };

        for (const rawLine of lines) {
            const line = rawLine.trimEnd();
            let match;

            if (!line.trim()) {
                flushParagraph();
                flushList();
                continue;
            }

            if ((match = line.match(/^\s{0,3}(#{1,6})\s+(.*)$/))) {
                flushParagraph();
                flushList();
                const level = match[1].length <= 2 ? 3 : match[1].length === 3 ? 4 : 5;
                html.push(`<h${level}>${inline(match[2])}</h${level}>`);
                continue;
            }

            if (/^\s{0,3}([-*_])(\s*\1){2,}\s*$/.test(line)) {
                flushParagraph();
                flushList();
                html.push('<hr>');
                continue;
            }

            if ((match = line.match(/^\s*[-*+•]\s+(.*)$/))) {
                flushParagraph();
                if (listType !== 'ul') {
                    flushList();
                    listType = 'ul';
                }
                listItems.push(match[1]);
                continue;
            }

            if ((match = line.match(/^\s*\d+[.)]\s+(.*)$/))) {
                flushParagraph();
                if (listType !== 'ol') {
                    flushList();
                    listType = 'ol';
                }
                listItems.push(match[1]);
                continue;
            }

            // Línea de continuación de un elemento de lista (sangrada)
            if (listType && /^\s{2,}\S/.test(rawLine)) {
                listItems[listItems.length - 1] += ` ${line.trim()}`;
                continue;
            }

            flushList();
            paragraph.push(line.trim());
        }

        flushParagraph();
        flushList();
        return html.join('');
    }

    // ---------------------------------------------------------------
    // Vista de autenticación
    // ---------------------------------------------------------------

    function setAuthMode(mode) {
        state.authMode = mode;
        const isRegister = mode === 'register';

        el.tabLogin.classList.toggle('is-active', !isRegister);
        el.tabRegister.classList.toggle('is-active', isRegister);
        el.tabLogin.setAttribute('aria-selected', String(!isRegister));
        el.tabRegister.setAttribute('aria-selected', String(isRegister));

        el.fieldInstitucion.hidden = !isRegister;
        el.authInstitucion.required = isRegister;
        el.authPassword.autocomplete = isRegister ? 'new-password' : 'current-password';

        el.authTitle.textContent = isRegister ? 'Cree su cuenta' : 'Bienvenido de nuevo';
        el.authSubtitle.textContent = isRegister
            ? 'Regístrese con los datos de su institución educativa.'
            : 'Ingrese para continuar con sus consultas jurídicas.';
        el.authSubmit.textContent = isRegister ? 'Crear cuenta' : 'Iniciar sesión';

        hideAuthError();
    }

    function showAuthError(message) {
        el.authError.textContent = message;
        el.authError.hidden = false;
    }

    function hideAuthError() {
        el.authError.textContent = '';
        el.authError.hidden = true;
    }

    function validateAuthForm(email, password, institucion) {
        if (!email) {
            return 'Ingrese su correo electrónico.';
        }
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            return 'Ingrese un correo electrónico válido.';
        }
        if (!password) {
            return 'Ingrese su contraseña.';
        }
        if (state.authMode === 'register') {
            if (password.length < 8 || password.length > 72) {
                return 'La contraseña debe tener entre 8 y 72 caracteres.';
            }
            if (!institucion) {
                return 'Ingrese el nombre de su institución educativa.';
            }
        }
        return null;
    }

    async function handleAuthSubmit(event) {
        event.preventDefault();
        hideAuthError();

        const email = el.authEmail.value.trim();
        const password = el.authPassword.value;
        const institucion = el.authInstitucion.value.trim();

        const validationError = validateAuthForm(email, password, institucion);
        if (validationError) {
            showAuthError(validationError);
            return;
        }

        const isRegister = state.authMode === 'register';
        const body = isRegister ? { email, password, institucion } : { email, password };
        const originalLabel = el.authSubmit.textContent;

        el.authSubmit.disabled = true;
        el.authSubmit.textContent = isRegister ? 'Creando cuenta…' : 'Ingresando…';

        try {
            const auth = await api(`/api/auth/${isRegister ? 'register' : 'login'}`, {
                method: 'POST',
                body,
                auth: false
            });
            saveSession(auth);
            el.authForm.reset();
            enterApp();
        } catch (error) {
            showAuthError(error.message);
        } finally {
            el.authSubmit.disabled = false;
            el.authSubmit.textContent = originalLabel;
        }
    }

    function showAuthView(message) {
        el.appView.hidden = true;
        el.authView.hidden = false;
        setAuthMode('login');
        if (message) {
            showAuthError(message);
        }
        el.authEmail.focus();
    }

    // ---------------------------------------------------------------
    // Aplicación principal
    // ---------------------------------------------------------------

    function enterApp() {
        const session = getSession();
        if (!session) {
            showAuthView();
            return;
        }
        el.authView.hidden = true;
        el.appView.hidden = false;
        renderProfile(session);
        startNewQuery();
        loadHistory();
    }

    function logout(message) {
        clearSession();
        state.consultas = [];
        state.activeId = null;
        state.pending = false;
        state.viewId += 1;
        el.historyList.replaceChildren();
        el.messages.replaceChildren();
        el.promptInput.value = '';
        closeSidebar();
        showAuthView(message);
    }

    function renderProfile(session) {
        el.profileEmail.textContent = session.email;
        el.profileEmail.title = session.email;
        el.profileInstitution.textContent = session.institucion || 'Institución no registrada';
        el.profileInstitution.title = session.institucion || '';
        el.profileAvatar.textContent = (session.email || '?').charAt(0);
        el.profilePlan.textContent = PLAN_LABELS[session.plan] || `Plan ${session.plan}`;
        el.profilePlan.classList.toggle('badge--advanced', session.plan === 'AVANZADO');
    }

    // ---------- Sidebar móvil ----------

    function openSidebar() {
        el.appView.classList.add('sidebar-open');
        el.sidebarBackdrop.hidden = false;
        el.sidebarOpen.setAttribute('aria-expanded', 'true');
    }

    function closeSidebar() {
        el.appView.classList.remove('sidebar-open');
        el.sidebarBackdrop.hidden = true;
        el.sidebarOpen.setAttribute('aria-expanded', 'false');
    }

    // ---------- Historial ----------

    async function loadHistory() {
        el.historyStatus.textContent = 'Cargando historial…';
        el.historyStatus.hidden = false;
        try {
            const consultas = await api('/api/consultas');
            state.consultas = Array.isArray(consultas) ? consultas : [];
            renderHistory();
        } catch (error) {
            if (error.status !== 401) {
                el.historyStatus.textContent = 'No fue posible cargar el historial.';
                el.historyStatus.hidden = false;
            }
        }
    }

    function renderHistory() {
        el.historyList.replaceChildren();

        if (!state.consultas.length) {
            el.historyStatus.textContent = 'Aún no tiene consultas. ¡Haga la primera!';
            el.historyStatus.hidden = false;
            return;
        }
        el.historyStatus.hidden = true;

        const fragment = document.createDocumentFragment();
        for (const consulta of state.consultas) {
            const li = document.createElement('li');
            const button = document.createElement('button');
            button.type = 'button';
            button.className = 'history__item';
            button.dataset.id = String(consulta.id);
            if (consulta.id === state.activeId) {
                button.classList.add('is-active');
                button.setAttribute('aria-current', 'true');
            }

            const prompt = document.createElement('span');
            prompt.className = 'history__prompt';
            prompt.textContent = consulta.prompt;

            const date = document.createElement('span');
            date.className = 'history__date';
            date.textContent = formatHistoryDate(consulta.fechaCreacion);

            button.title = consulta.prompt;
            button.append(prompt, date);
            li.append(button);
            fragment.append(li);
        }
        el.historyList.append(fragment);
    }

    function showConsulta(id) {
        const consulta = state.consultas.find((c) => c.id === id);
        if (!consulta) {
            return;
        }
        resetChatView();
        state.activeId = id;
        el.welcome.hidden = true;
        appendUserMessage(consulta.prompt, consulta.fechaCreacion);
        appendAiMessage(consulta.respuesta, consulta.fechaCreacion);
        renderHistory();
        el.chatScroll.scrollTop = 0;
        closeSidebar();
    }

    // ---------- Chat ----------

    /** Limpia el feed. Cualquier respuesta en curso ya no se pintará en esta vista. */
    function resetChatView() {
        state.viewId += 1;
        state.pending = false;
        el.messages.replaceChildren();
        updateSendButton();
    }

    function startNewQuery() {
        resetChatView();
        state.activeId = null;
        el.welcome.hidden = false;
        el.promptInput.value = '';
        autoResize();
        updateSendButton();
        renderHistory();
        closeSidebar();
        el.chatScroll.scrollTop = 0;
        el.promptInput.focus();
    }

    function createMessage(kind) {
        const wrapper = document.createElement('article');
        wrapper.className = `message message--${kind}`;

        const avatar = document.createElement('div');
        avatar.className = 'message__avatar';
        avatar.setAttribute('aria-hidden', 'true');

        const body = document.createElement('div');
        body.className = 'message__body';

        const meta = document.createElement('div');
        meta.className = 'message__meta';

        const bubble = document.createElement('div');
        bubble.className = 'message__bubble';

        body.append(meta, bubble);
        wrapper.append(avatar, body);
        return { wrapper, avatar, meta, bubble };
    }

    function appendUserMessage(text, fecha) {
        const { wrapper, avatar, meta, bubble } = createMessage('user');
        const email = storageGet(STORAGE_KEYS.email) || '';
        avatar.textContent = email.charAt(0).toUpperCase() || 'U';
        meta.textContent = fecha ? `Usted · ${formatFull(fecha)}` : 'Usted';
        bubble.textContent = text;
        el.messages.append(wrapper);
        return wrapper;
    }

    function appendAiMessage(text, fecha) {
        const { wrapper, meta, bubble } = createMessage('ai');
        meta.textContent = fecha ? `Tiza.ia · ${formatFull(fecha)}` : 'Tiza.ia';
        bubble.innerHTML = renderMarkdown(text || '');
        el.messages.append(wrapper);
        return wrapper;
    }

    function appendErrorMessage(text) {
        const { wrapper, meta, bubble } = createMessage('ai');
        wrapper.classList.add('message--error');
        meta.textContent = 'Tiza.ia';
        bubble.textContent = text;
        el.messages.append(wrapper);
        return wrapper;
    }

    function appendLoading() {
        const { wrapper, meta, bubble } = createMessage('ai');
        meta.textContent = 'Tiza.ia';
        bubble.setAttribute('role', 'status');

        const loading = document.createElement('span');
        loading.className = 'loading';
        const dots = document.createElement('span');
        dots.className = 'loading__dots';
        dots.setAttribute('aria-hidden', 'true');
        dots.append(document.createElement('span'), document.createElement('span'), document.createElement('span'));
        const label = document.createElement('span');
        label.textContent = 'Consultando normativa jurídica...';
        loading.append(dots, label);

        bubble.append(loading);
        el.messages.append(wrapper);
        return wrapper;
    }

    function scrollToBottom() {
        el.chatScroll.scrollTop = el.chatScroll.scrollHeight;
    }

    async function sendPrompt(rawPrompt) {
        const prompt = rawPrompt.trim();
        if (!prompt || state.pending) {
            return;
        }

        const viewId = state.viewId;
        const token = storageGet(STORAGE_KEYS.token);

        state.pending = true;
        el.welcome.hidden = true;
        el.promptInput.value = '';
        autoResize();
        updateSendButton();

        appendUserMessage(prompt, null);
        const loading = appendLoading();
        scrollToBottom();

        try {
            const consulta = await api('/api/chat', { method: 'POST', body: { prompt } });

            // La sesión cambió (logout) mientras se esperaba: descartar.
            if (storageGet(STORAGE_KEYS.token) !== token) {
                return;
            }

            state.consultas.unshift(consulta);

            if (viewId === state.viewId) {
                loading.remove();
                state.activeId = consulta.id;
                appendAiMessage(consulta.respuesta, consulta.fechaCreacion);
                scrollToBottom();
            }
            renderHistory();
        } catch (error) {
            if (viewId === state.viewId && error.status !== 401) {
                loading.remove();
                appendErrorMessage(error.message);
                scrollToBottom();
            }
        } finally {
            if (viewId === state.viewId) {
                state.pending = false;
                updateSendButton();
                el.promptInput.focus();
            }
        }
    }

    // ---------- Caja de consulta ----------

    function autoResize() {
        const input = el.promptInput;
        input.style.height = 'auto';
        input.style.height = `${Math.min(input.scrollHeight, MAX_TEXTAREA_HEIGHT)}px`;
    }

    function updateSendButton() {
        el.sendBtn.disabled = state.pending || !el.promptInput.value.trim();
    }

    // ---------------------------------------------------------------
    // Eventos
    // ---------------------------------------------------------------

    function bindEvents() {
        // Autenticación
        el.tabLogin.addEventListener('click', () => setAuthMode('login'));
        el.tabRegister.addEventListener('click', () => setAuthMode('register'));
        el.authForm.addEventListener('submit', handleAuthSubmit);

        // Sidebar
        el.newQueryBtn.addEventListener('click', startNewQuery);
        el.logoutBtn.addEventListener('click', () => logout());
        el.sidebarOpen.addEventListener('click', openSidebar);
        el.sidebarClose.addEventListener('click', closeSidebar);
        el.sidebarBackdrop.addEventListener('click', closeSidebar);

        el.historyList.addEventListener('click', (event) => {
            const item = event.target.closest('.history__item');
            if (item) {
                showConsulta(Number(item.dataset.id));
            }
        });

        // Sugerencias de la bienvenida
        el.welcome.addEventListener('click', (event) => {
            const suggestion = event.target.closest('.suggestion');
            if (suggestion) {
                sendPrompt(suggestion.dataset.prompt);
            }
        });

        // Caja de consulta
        el.promptInput.addEventListener('input', () => {
            autoResize();
            updateSendButton();
        });

        el.promptInput.addEventListener('keydown', (event) => {
            if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
                event.preventDefault();
                sendPrompt(el.promptInput.value);
            }
        });

        el.promptForm.addEventListener('submit', (event) => {
            event.preventDefault();
            sendPrompt(el.promptInput.value);
        });

        document.addEventListener('keydown', (event) => {
            if (event.key === 'Escape' && el.appView.classList.contains('sidebar-open')) {
                closeSidebar();
            }
        });
    }

    // ---------------------------------------------------------------
    // Arranque
    // ---------------------------------------------------------------

    function init() {
        bindEvents();
        if (getSession()) {
            enterApp();
        } else {
            clearSession();
            showAuthView();
        }
    }

    init();
})();
