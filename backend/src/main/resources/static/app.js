'use strict';

const state = {
    accessToken: null,
    user: null,
    courses: [],
    applications: { page: 0, size: 25, totalPages: 0, query: '', content: [] },
    selectedApplicationIds: new Set(),
    activeApplicationForNotes: null,
    refreshPromise: null
};

const $ = (id) => document.getElementById(id);
const escapeHtml = (value) => String(value ?? '').replace(/[&<>'"]/g, ch => ({'&':'&amp;','<':'&lt;','>':'&gt;',"'":'&#39;','"':'&quot;'}[ch]));
const roles = () => new Set((state.user?.roles || []).map(String));
const isAdmin = () => roles().has('ADMIN');
const canEdit = () => roles().has('MANAGER') || isAdmin();

/**
 * Коды ролей в API остаются английскими; в интерфейсе используются русские названия.
 */
function roleLabel(value) {
    return ({
        ADMIN: 'Администратор',
        MANAGER: 'Менеджер',
        VIEWER: 'Наблюдатель'
    })[value] || value;
}

/** Русские имена полей для ошибок Bean Validation. */
function fieldLabel(value) {
    return ({
        number: 'номер заявки',
        participantName: 'ФИО слушателя',
        email: 'email',
        phone: 'телефон',
        desiredStartDate: 'желаемая дата начала',
        courseId: 'учебная программа',
        status: 'статус',
        requestedHours: 'часы',
        paid: 'платная',
        tags: 'теги',
        version: 'версия'
    })[value] || value;
}

/** Приводит первую букву текста после двоеточия к нижнему регистру. */
function lowerFirst(value) {
    const text = String(value ?? '');
    return text ? text.charAt(0).toLocaleLowerCase('ru-RU') + text.slice(1) : text;
}

/**
 * Нормализует сообщения вида «поле: Ошибка» в «поле: ошибка».
 * Правило применяется и к сообщениям сервера.
 */
function normalizeAfterColon(value) {
    return String(value ?? '').replace(/:\s*([А-ЯЁA-Z])/g,
        (_, letter) => `: ${letter.toLocaleLowerCase('ru-RU')}`);
}

/**
 * Приводит ввод телефона к формату +7-999-999-99-99.
 * Если пользователь вставляет 8XXXXXXXXXX или 7XXXXXXXXXX, код страны
 * автоматически нормализуется к +7.
 */
function formatRussianPhone(value) {
    let digits = String(value ?? '').replace(/\D/g, '');

    if (digits.startsWith('8')) {
        digits = `7${digits.slice(1)}`;
    }

    if (digits.startsWith('7')) {
        digits = digits.slice(1);
    }

    digits = digits.slice(0, 10);

    let result = '+7-';
    if (!digits.length) return result;

    result += digits.slice(0, 3);
    if (digits.length > 3) result += `-${digits.slice(3, 6)}`;
    if (digits.length > 6) result += `-${digits.slice(6, 8)}`;
    if (digits.length > 8) result += `-${digits.slice(8, 10)}`;

    return result;
}

/**
 * Маска телефона:
 * - при фокусе сразу подставляет +7-;
 * - разрешает вводить только цифры и служебные клавиши;
 * - дефисы добавляет автоматически;
 * - вставленный текст очищает от букв и лишних знаков.
 */
function bindPhoneMask(input) {
    if (!input) return;

    input.addEventListener('focus', () => {
        if (!input.value) input.value = '+7-';
    });

    input.addEventListener('keydown', event => {
        const allowedKeys = new Set([
            'Backspace', 'Delete', 'ArrowLeft', 'ArrowRight',
            'Home', 'End', 'Tab', 'Enter'
        ]);

        if (event.ctrlKey || event.metaKey || allowedKeys.has(event.key) || /^\d$/.test(event.key)) {
            return;
        }

        event.preventDefault();
    });

    input.addEventListener('input', () => {
        input.value = formatRussianPhone(input.value);
    });

    input.addEventListener('blur', () => {
        if (input.value === '+7-') input.value = '';
    });
}

function toast(message, error = false) {
    const node = $('toast');
    node.textContent = message;
    node.className = `toast show${error ? ' error' : ''}`;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => node.className = 'toast', 3500);
}

/**
 * Ошибки modal dialog выводятся внутри формы, а не через общий toast.
 */
function showFormError(form, message) {
    const box = form.querySelector('[data-form-error]');
    if (!box) {
        toast(message, true);
        return;
    }
    box.textContent = message;
    box.hidden = false;
}

/** Очищает локальное сообщение об ошибке перед новой отправкой формы. */
function clearFormError(form) {
    const box = form.querySelector('[data-form-error]');
    if (!box) return;
    box.textContent = '';
    box.hidden = true;
}

async function parseError(response) {
    try {
        const body = await response.json();
        const fields = body.validationErrors
            ? Object.entries(body.validationErrors)
                .map(([key, value]) => `${fieldLabel(key)}: ${lowerFirst(value)}`)
                .join('; ')
            : '';

        const message = `${body.message || response.statusText}${fields ? ` — ${fields}` : ''}${body.correlationId ? ` [${body.correlationId}]` : ''}`;
        return normalizeAfterColon(message);
    } catch (_) {
        return `${response.status} ${response.statusText}`;
    }
}

/**
 * Общая функция HTTP-вызова обрабатывает 401 и ограничивает повторный refresh.
 * Параллельные запросы используют один refreshPromise.
 */
async function api(path, options = {}, retry = true) {
    const headers = new Headers(options.headers || {});
    if (state.accessToken) headers.set('Authorization', `Bearer ${state.accessToken}`);
    if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
    const response = await fetch(`/api${path}`, {...options, headers, credentials: 'include'});
    if (response.status === 401 && retry) {
        const refreshed = await refreshAccessToken();
        if (refreshed) return api(path, options, false);
    }
    if (!response.ok) throw new Error(await parseError(response));
    if (response.status === 204) return null;
    const type = response.headers.get('content-type') || '';
    return type.includes('application/json') ? response.json() : response;
}

async function refreshAccessToken() {
    if (!state.refreshPromise) {
        state.refreshPromise = fetch('/api/auth/refresh', {
            method: 'POST', credentials: 'include', headers: {'Content-Type':'application/json'}, body: '{}'
        }).then(async response => {
            if (!response.ok) return false;
            const result = await response.json();
            state.accessToken = result.accessToken;
            state.user = result.user;
            return true;
        }).finally(() => state.refreshPromise = null);
    }
    return state.refreshPromise;
}

async function boot() {
    bindEvents();
    if (await refreshAccessToken()) {
        await enterApplication();
    } else {
        showLogin();
    }
}

function showLogin() {
    $('app-view').hidden = true;
    $('login-view').hidden = false;
    state.accessToken = null;
    state.user = null;
}

async function enterApplication() {
    $('login-view').hidden = true;
    $('app-view').hidden = false;
    applyRoleVisibility();
    $('current-user').innerHTML = `<strong>${escapeHtml(state.user.displayName)}</strong><br>${escapeHtml(state.user.email)}<br>${escapeHtml(state.user.roles.map(roleLabel).join(', '))}`;

    if (state.user.passwordChangeRequired) {
        toast('Для продолжения необходимо сменить временный пароль', true);
        const changed = await openPasswordDialog(true);
        if (!changed) return;
    }

    /*
     * Ошибка загрузки аналитики или справочников не считается ошибкой входа.
     * Пользователь остаётся в приложении и получает отдельное уведомление.
     */
    try {
        await Promise.all([loadCourses(), loadDashboard()]);
    } catch (error) {
        console.error('[Учебный центр] Initial data loading failed', error);
        toast(`Вход выполнен, но часть данных не загрузилась: ${error.message}`, true);
    }
}

function applyRoleVisibility() {
    document.querySelectorAll('.admin-only').forEach(node => node.hidden = !isAdmin());
    document.querySelectorAll('.manager-only').forEach(node => node.hidden = !canEdit());
}

function switchTab(name) {
    document.querySelectorAll('.tab').forEach(tab => tab.classList.toggle('active', tab.id === `tab-${name}`));
    document.querySelectorAll('.nav-item').forEach(button => button.classList.toggle('active', button.dataset.tab === name));
    const titles = {
        dashboard: ['Аналитика','Сводная картина по заявкам на обучение'],
        applications: ['Заявки','Умный поиск, карточки заявок и массовые операции'],
        courses: ['Учебные программы','Единый справочник программ обучения'],
        users: ['Пользователи','Роли, блокировка и временные пароли'],
        audit: ['Журнал аудита','История действий пользователей']
    };
    [$('page-title').textContent, $('page-subtitle').textContent] = titles[name];
    if (name === 'applications') loadApplications();
    if (name === 'courses') renderCourses();
    if (name === 'users' && isAdmin()) loadUsers();
    if (name === 'audit' && isAdmin()) loadAudit();
    if (name === 'dashboard') loadDashboard();
}

async function loadDashboard() {
    try {
        const data = await api('/analytics/summary');
        const metrics = [
            ['Всего', data.total], ['Активные', data.active], ['В архиве', data.archived],
            ['Платные', data.paid], ['Средний объём, ч', data.averageHours ?? '—']
        ];
        $('metric-grid').innerHTML = metrics.map(([name,value]) => `<article class="metric card"><span class="muted">${name}</span><strong>${value}</strong></article>`).join('');
        renderBars('chart-courses', data.byCourse, null);
        renderBars('chart-status', data.byStatus, statusLabel);
        renderBars('chart-priority', data.byPriority, priorityLabel);
    } catch (error) { toast(error.message, true); }
}

function renderBars(id, values, labelFn) {
    const max = Math.max(1, ...values.map(item => item.count));
    const displayName = value => labelFn ? labelFn(value) : value;

    $(id).innerHTML = values.length
        ? values.map(item => `<div class="bar-row"><span>${escapeHtml(displayName(item.name))}</span><progress value="${item.count}" max="${max}"></progress><strong>${item.count}</strong></div>`).join('')
        : '<p class="muted">Нет данных</p>';
}

async function loadCourses() {
    try { state.courses = await api('/courses?activeOnly=false'); renderCourses(); }
    catch (error) { toast(error.message, true); }
}

function renderCourses() {
    const body = $('courses-body');
    if (!body) return;
    body.innerHTML = state.courses.map(course => `<tr>
        <td><strong>${escapeHtml(course.code)}</strong></td><td>${escapeHtml(course.name || '—')}</td>
        <td>${escapeHtml(educationTypeLabel(course.educationType))}</td><td>${course.durationHours ?? '—'}</td>
        <td><span class="badge ${course.active ? 'success' : ''}">${course.active ? 'Да' : 'Нет'}</span></td>
        <td class="admin-only"><div class="actions"><button class="secondary" data-course-edit="${course.id}">Изменить</button><button class="secondary" data-course-toggle="${course.id}">${course.active ? 'Отключить' : 'Включить'}</button></div></td>
    </tr>`).join('');
    applyRoleVisibility();
}

async function loadApplications(page = state.applications.page) {
    try {
        const q = encodeURIComponent(state.applications.query);
        const result = await api(`/applications?q=${q}&page=${page}&size=${state.applications.size}&sort=name,asc`);
        state.applications = {...state.applications, ...result};
        state.selectedApplicationIds.clear();
        renderApplications();
    } catch (error) { toast(error.message, true); }
}

function renderApplications() {
    $('applications-body').innerHTML = state.applications.content.map(application => `<tr class="${application.archived ? 'archived' : ''}">
        <td class="manager-only"><input type="checkbox" data-application-select="${application.id}"></td>
        <td><strong>${escapeHtml(application.participantName)}</strong><br><small class="muted">${escapeHtml(application.number || '')}</small></td>
        <td>${escapeHtml(application.courseCode || '—')}</td><td>${escapeHtml(statusLabel(application.status))}</td>
        <td>${application.requestedHours ?? '—'}</td><td>${application.paid ? '<span class="badge warning">Да</span>' : 'Нет'}</td>
        <td><span class="badge priority-${application.priorityLevel}">${escapeHtml(priorityLabel(application.priorityLevel))}</span></td>
        <td>${application.tags.map(tag => `<span class="badge">${escapeHtml(tag)}</span>`).join(' ') || '—'}</td>
        <td><div class="actions">
            <button class="secondary" data-application-view="${application.id}">Карточка</button>
            ${canEdit() ? `<button class="secondary" data-application-edit="${application.id}">Изменить</button><button class="secondary" data-application-notes="${application.id}">Заметки</button><button class="danger-outline" data-application-archive="${application.id}">${application.archived ? 'Восстановить' : 'В архив'}</button>` : ''}
        </div></td>
    </tr>`).join('') || '<tr><td colspan="9" class="muted">Заявки не найдены</td></tr>';
    $('applications-page').textContent = `Страница ${state.applications.page + 1} из ${Math.max(1,state.applications.totalPages)} · записей ${state.applications.totalElements}`;
    $('applications-prev').disabled = state.applications.first;
    $('applications-next').disabled = state.applications.last;
    $('select-all-applications').checked = false;
    applyRoleVisibility();
}

function applicationForm(application = null, readOnly = false) {
    const courseOptions = ['<option value="">Без программы</option>', ...state.courses.filter(c => c.active || c.id === application?.courseId).map(c => `<option value="${c.id}" ${c.id === application?.courseId ? 'selected' : ''}>${escapeHtml(c.code)}</option>`)].join('');
    return `<div class="dialog-head"><h3>${application ? (readOnly ? 'Карточка заявки' : 'Изменение заявки') : 'Новая заявка'}</h3><button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button></div>
    <div class="form-grid">
      <label>ФИО слушателя<input name="participantName" required maxlength="200" value="${escapeHtml(application?.participantName || '')}" ${readOnly?'disabled':''}></label>
      <label>Номер заявки<input name="number" maxlength="100" value="${escapeHtml(application?.number || '')}" ${readOnly?'disabled':''}></label>
      <label>Email<input name="email" type="email" maxlength="254" value="${escapeHtml(application?.email || '')}" ${readOnly?'disabled':''}></label>
      <label>Телефон<input name="phone" type="tel" inputmode="numeric" autocomplete="tel" maxlength="16" pattern="\\+7-[0-9]{3}-[0-9]{3}-[0-9]{2}-[0-9]{2}" title="Формат: +7-999-999-99-99" placeholder="+7-999-999-99-99" value="${escapeHtml(application?.phone ? formatRussianPhone(application.phone) : '')}" ${readOnly?'disabled':''}></label>
      <label>Желаемая дата начала<input name="desiredStartDate" type="date" value="${application?.desiredStartDate || ''}" ${readOnly?'disabled':''}></label>
      <label>Учебная программа<select name="courseId" ${readOnly?'disabled':''}>${courseOptions}</select></label>
      <label>Статус<select name="status" ${readOnly?'disabled':''}>${statusOptions(application?.status)}</select></label>
      <label>Объём, часов (1–999)<input name="requestedHours" type="number" min="1" max="999" step="0.5" inputmode="decimal" placeholder="Например, 72.5" value="${application?.requestedHours ?? ''}" ${readOnly?'disabled':''}></label>
      <label class="inline"><input name="paid" type="checkbox" ${application?.paid?'checked':''} ${readOnly?'disabled':''}> Платная заявка</label>
      <label class="span-2">Теги через запятую<input name="tags" maxlength="1000" value="${escapeHtml((application?.tags || []).join(', '))}" ${readOnly?'disabled':''}></label>
    </div>
    ${readOnly ? '' : '<div class="form-message error" data-form-error hidden></div><button class="primary" type="submit">Сохранить</button>'}`;
}

async function openApplication(id = null, readOnly = false) {
    const application = id ? await api(`/applications/${id}`) : null;
    const form = $('entity-form');
    form.innerHTML = applicationForm(application, readOnly);

    const phoneInput = form.elements.phone;
    if (phoneInput && !readOnly) {
        bindPhoneMask(phoneInput);
    }

    form.onsubmit = readOnly ? null : async event => {
        event.preventDefault();
        clearFormError(form);

        /*
         * reportValidity() запускает нативную browser-валидацию до похода в backend.
         * Так пользователь сразу видит проблему в конкретном поле.
         */
        if (!form.reportValidity()) return;

        const data = new FormData(form);
        const payload = {
            number: empty(data.get('number')), participantName: data.get('participantName'),
            email: empty(data.get('email')), phone: empty(data.get('phone')),
            desiredStartDate: empty(data.get('desiredStartDate')),
            courseId: empty(data.get('courseId')), status: data.get('status'),
            requestedHours: empty(data.get('requestedHours')) ? Number(data.get('requestedHours')) : null,
            paid: data.get('paid') === 'on',
            tags: String(data.get('tags') || '').split(',').map(v => v.trim()).filter(Boolean),
            version: application?.version ?? null
        };
        try {
            await api(id ? `/applications/${id}` : '/applications', {method: id ? 'PUT' : 'POST', body: JSON.stringify(payload)});
            $('entity-dialog').close(); toast('Заявка сохранена'); await Promise.all([loadApplications(), loadDashboard()]);
        } catch (error) {
            showFormError(form, error.message);
        }
    };
    $('entity-dialog').showModal();
}

async function archiveApplication(id) {
    const application = state.applications.content.find(item => item.id === id);
    const action = application?.archived ? 'восстановить' : 'переместить в архив';
    if (!confirm(`Действительно ${action} заявку?`)) return;
    try {
        await api(application.archived ? `/applications/${id}/restore` : `/applications/${id}`, {method: application.archived ? 'POST' : 'DELETE'});
        toast('Операция выполнена'); await Promise.all([loadApplications(), loadDashboard()]);
    } catch (error) { toast(error.message, true); }
}

async function openNotes(applicationId) {
    state.activeApplicationForNotes = applicationId;
    await renderNotes();
    $('notes-dialog').showModal();
}

async function renderNotes() {
    try {
        const list = await api(`/applications/${state.activeApplicationForNotes}/notes`);
        $('notes-list').innerHTML = list.map(note => `<article class="note"><div class="note-meta"><span>${escapeHtml(note.authorName)} · ${formatDate(note.createdAt)}</span><span>${note.pinned ? '📌' : ''}</span></div><p>${escapeHtml(note.body).replace(/\n/g,'<br>')}</p><div class="actions"><button class="danger-outline" data-note-delete="${note.id}">Удалить</button></div></article>`).join('') || '<p class="muted">Заметок пока нет</p>';
    } catch (error) { toast(error.message, true); }
}

async function bulkAction() {
    if (!state.selectedApplicationIds.size) return toast('Выберите хотя бы одну заявку', true);
    const action = prompt('Действие: ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG', 'ARCHIVE');
    if (!action) return;
    const payload = {ids: [...state.selectedApplicationIds], action: action.toUpperCase(), status: null, tag: null};
    if (payload.action === 'SET_STATUS') payload.status = prompt('Статус: NEW, UNDER_REVIEW, APPROVED, REJECTED, CANCELLED', 'NEW');
    if (payload.action === 'ADD_TAG' || payload.action === 'REMOVE_TAG') payload.tag = prompt('Тег');
    try {
        const result = await api('/applications/bulk', {method:'POST', body:JSON.stringify(payload)});
        toast(`Успешно: ${result.succeeded}; ошибок: ${result.failures.length}`); await Promise.all([loadApplications(), loadDashboard()]);
    } catch (error) { toast(error.message, true); }
}

async function exportCsv() {
    try {
        const response = await api(`/applications/export?q=${encodeURIComponent(state.applications.query)}`);
        const blob = await response.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a'); link.href = url; link.download = `applications-${new Date().toISOString().slice(0,10)}.csv`; link.click();
        URL.revokeObjectURL(url);
    } catch (error) { toast(error.message, true); }
}

function courseForm(course = null) {
    return `<div class="dialog-head"><h3>${course?'Изменение':'Новая'} учебная программа</h3><button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button></div>
    <label>Код<input name="code" required maxlength="50" value="${escapeHtml(course?.code || '')}"></label>
    <label>Название<input name="name" maxlength="200" value="${escapeHtml(course?.name || '')}"></label>
    <label>Форма обучения<select name="educationType">${educationTypeOptions(course?.educationType)}</select></label>
    <label>Объём, часов<input name="durationHours" type="number" min="1" max="2000" value="${course?.durationHours ?? ''}"></label>
    <label class="inline"><input name="active" type="checkbox" ${course?.active !== false?'checked':''}> Активна</label>
    <button class="primary">Сохранить</button>`;
}

async function openCourse(id = null) {
    const course = id ? state.courses.find(c => c.id === id) : null;
    const form = $('entity-form'); form.innerHTML = courseForm(course);
    form.onsubmit = async event => {
        event.preventDefault(); const data = new FormData(form);
        const payload = {code:data.get('code'), name:empty(data.get('name')), educationType:empty(data.get('educationType')), durationHours:empty(data.get('durationHours'))?Number(data.get('durationHours')):null, active:data.get('active')==='on', version:course?.version??null};
        try { await api(id?`/courses/${id}`:'/courses',{method:id?'PUT':'POST',body:JSON.stringify(payload)}); $('entity-dialog').close(); toast('Программа сохранена'); await loadCourses(); }
        catch (error) { toast(error.message,true); }
    }; $('entity-dialog').showModal();
}

async function toggleCourse(id) {
    const course = state.courses.find(c => c.id === id);
    try { await api(`/courses/${id}/active?active=${!course.active}&version=${course.version}`,{method:'PATCH'}); await loadCourses(); }
    catch (error) { toast(error.message,true); }
}

async function loadUsers() {
    try {
        const page = await api('/admin/users?page=0&size=100&sort=email,asc');
        $('users-body').innerHTML = page.content.map(user => `<tr><td>${escapeHtml(user.email)}</td><td>${escapeHtml(user.displayName)}</td><td>${user.roles.map(r=>`<span class="badge">${escapeHtml(roleLabel(r))}</span>`).join(' ')}</td><td>${user.enabled?'Да':'Нет'}</td><td>${user.passwordChangeRequired?'Да':'Нет'}</td><td><div class="actions"><button class="secondary" data-user-edit="${user.id}">Изменить</button><button class="secondary" data-user-reset="${user.id}">Сбросить пароль</button></div></td></tr>`).join('');
        state.users = page.content;
    } catch (error) { toast(error.message,true); }
}

function userForm(user = null) {
    const checked = role => user?.roles.includes(role) || (!user && role==='VIEWER');
    return `<div class="dialog-head"><h3>${user?'Изменение':'Новый'} пользователь</h3><button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button></div>
    <label>Email<input name="email" type="email" required maxlength="254" value="${escapeHtml(user?.email||'')}"></label>
    <label>Отображаемое имя<input name="displayName" required maxlength="160" value="${escapeHtml(user?.displayName||'')}"></label>
    ${user?'': '<label>Временный пароль<input name="temporaryPassword" type="password" required minlength="12" maxlength="128"></label>'}
    <fieldset><legend>Роли</legend>${['VIEWER','MANAGER','ADMIN'].map(r=>`<label class="inline"><input type="checkbox" name="roles" value="${r}" ${checked(r)?'checked':''}> ${escapeHtml(roleLabel(r))}</label>`).join('')}</fieldset>
    ${user?`<label class="inline"><input type="checkbox" name="enabled" ${user.enabled?'checked':''}> Активен</label>`:''}
    <button class="primary">Сохранить</button>`;
}

async function openUser(id = null) {
    const user = id ? state.users.find(u=>u.id===id) : null;
    const form=$('entity-form'); form.innerHTML=userForm(user);
    form.onsubmit=async event=>{event.preventDefault(); const data=new FormData(form); const payload={email:data.get('email'),displayName:data.get('displayName'),roles:data.getAll('roles'),...(user?{enabled:data.get('enabled')==='on',version:user.version}:{temporaryPassword:data.get('temporaryPassword')})};
        try{await api(id?`/admin/users/${id}`:'/admin/users',{method:id?'PUT':'POST',body:JSON.stringify(payload)});$('entity-dialog').close();toast('Пользователь сохранён');await loadUsers();}catch(error){toast(error.message,true);}};
    $('entity-dialog').showModal();
}

async function resetUserPassword(id) {
    const password=prompt('Новый временный пароль (не менее 12 символов, регистры, цифра и спецсимвол)'); if(!password)return;
    try{await api(`/admin/users/${id}/reset-password`,{method:'POST',body:JSON.stringify({temporaryPassword:password})});toast('Пароль сброшен');await loadUsers();}catch(error){toast(error.message,true);}
}

async function loadAudit() {
    try {
        const q=encodeURIComponent($('audit-search').value.trim()); const page=await api(`/admin/audit?q=${q}&page=0&size=100&sort=occurred,desc`);
        $('audit-body').innerHTML=page.content.map(item=>`<tr><td>${formatDate(item.occurredAt)}</td><td>${escapeHtml(item.actorEmail||'system')}</td><td>${escapeHtml(item.eventType)}</td><td>${escapeHtml(item.entityType||'—')}</td><td>${escapeHtml(item.summary)}</td><td><code>${escapeHtml(item.correlationId||'—')}</code></td></tr>`).join('');
    } catch(error){toast(error.message,true);}
}

function openPasswordDialog(required=false) {
    return new Promise(resolve => {
        const dialog = $('entity-dialog');
        const form = $('entity-form');

        const currentPasswordField = required
            ? ''
            : '<label>Текущий пароль<input name="current" type="password" required maxlength="128" autocomplete="current-password"></label>';

        form.innerHTML = `<div class="dialog-head"><h3>${required ? 'Установка постоянного пароля' : 'Смена пароля'}</h3>${required ? '' : '<button type="button" data-close-dialog="entity-dialog" class="icon-button">×</button>'}</div>
            ${currentPasswordField}
            <label>Новый пароль<input name="next" type="password" required minlength="12" maxlength="128" autocomplete="new-password"></label>
            <label>Повторите новый пароль<input name="confirm" type="password" required minlength="12" maxlength="128" autocomplete="new-password"></label>
            <p class="muted">Минимум 12 символов: верхний/нижний регистр, цифра и специальный символ.</p>
            <button class="primary">${required ? 'Установить пароль' : 'Изменить'}</button>`;

        let completed = false;

        const onClose = () => {
            dialog.removeEventListener('close', onClose);
            if (!completed) resolve(false);
        };
        dialog.addEventListener('close', onClose);

        form.onsubmit = async event => {
            event.preventDefault();

            const data = new FormData(form);
            const next = String(data.get('next') || '');
            const confirm = String(data.get('confirm') || '');

            if (next !== confirm) {
                toast('Новые пароли не совпадают', true);
                return;
            }

            try {
                if (required) {
                    await api('/auth/change-initial-password', {
                        method: 'POST',
                        body: JSON.stringify({newPassword: next})
                    });

                    /*
                     * Access JWT был выпущен до смены пароля и ещё содержит
                     * passwordChangeRequired=true. Refresh-cookie ротируется, после чего
                     * клиент получает новый access JWT с актуальным значением из БД.
                     */
                    const refreshed = await refreshAccessToken();
                    if (!refreshed) {
                        completed = true;
                        dialog.close();
                        showLogin();
                        toast('Пароль изменён, но сессию не удалось обновить. Войдите новым паролем.', true);
                        resolve(false);
                        return;
                    }

                    state.user.passwordChangeRequired = false;
                    completed = true;
                    dialog.close();
                    toast('Постоянный пароль установлен');
                    resolve(true);
                    return;
                }

                await api('/auth/change-password', {
                    method: 'POST',
                    body: JSON.stringify({
                        currentPassword: data.get('current'),
                        newPassword: next
                    })
                });

                completed = true;
                dialog.close();
                toast('Пароль изменён. Выполните вход заново.');
                resolve(true);
                await logout();
            } catch (error) {
                toast(error.message, true);
            }
        };

        dialog.showModal();
    });
}

async function logout() {
    try { await fetch('/api/auth/logout',{method:'POST',credentials:'include',headers:{'Content-Type':'application/json'},body:'{}'}); } catch (_) {}
    showLogin();
}

function bindEvents() {
    $('login-form').addEventListener('submit', async event => {
        event.preventDefault();

        const form = $('login-form');
        const button = form.querySelector('button[type="submit"]');
        const errorNode = $('login-error');

        errorNode.hidden = true;
        button.disabled = true;
        const originalCaption = button.textContent;
        button.textContent = 'Входим…';

        try {
            const response = await fetch('/api/auth/login', {
                method: 'POST',
                credentials: 'include',
                headers: {'Content-Type':'application/json'},
                body: JSON.stringify({
                    email: $('login-email').value,
                    password: $('login-password').value,
                    clientType: 'WEB'
                })
            });

            if (!response.ok) {
                throw new Error(await parseError(response));
            }

            const result = await response.json();
            state.accessToken = result.accessToken;
            state.user = result.user;
            $('login-password').value = '';

            await enterApplication();
        } catch (error) {
            /*
             * Если ошибка возникает после успешного HTTP login, экран входа снова
             * открывается и сообщение выводится в видимой форме.
             */
            console.error('[Учебный центр] Login flow failed', error);
            showLogin();
            errorNode.textContent = error.message || 'Не удалось выполнить вход';
            errorNode.hidden = false;
        } finally {
            button.disabled = false;
            button.textContent = originalCaption;
        }
    });
    $('navigation').addEventListener('click',event=>{const button=event.target.closest('[data-tab]');if(button&&!button.hidden)switchTab(button.dataset.tab);});
    $('logout').addEventListener('click',logout); $('change-password').addEventListener('click',()=>openPasswordDialog(false));
    $('search-applications').addEventListener('click',()=>{state.applications.query=$('application-search').value.trim();state.applications.page=0;loadApplications(0);});
    $('application-search').addEventListener('keydown',event=>{if(event.key==='Enter')$('search-applications').click();});
    $('applications-prev').addEventListener('click',()=>loadApplications(state.applications.page-1)); $('applications-next').addEventListener('click',()=>loadApplications(state.applications.page+1));
    $('add-application').addEventListener('click',()=>openApplication()); $('bulk-action').addEventListener('click',bulkAction); $('export-csv').addEventListener('click',exportCsv);
    $('import-csv').addEventListener('click',()=>{$('csv-result').textContent='';$('csv-apply').disabled=true;$('csv-dialog').showModal();});
    $('add-course').addEventListener('click',()=>openCourse()); $('add-user').addEventListener('click',()=>openUser()); $('search-audit').addEventListener('click',loadAudit);
    $('applications-body').addEventListener('click',event=>handleApplicationTableClick(event));
    $('applications-body').addEventListener('change',event=>{const checkbox=event.target.closest('[data-application-select]');if(checkbox){checkbox.checked?state.selectedApplicationIds.add(checkbox.dataset.applicationSelect):state.selectedApplicationIds.delete(checkbox.dataset.applicationSelect);}});
    $('select-all-applications').addEventListener('change',event=>{document.querySelectorAll('[data-application-select]').forEach(cb=>{cb.checked=event.target.checked;event.target.checked?state.selectedApplicationIds.add(cb.dataset.applicationSelect):state.selectedApplicationIds.delete(cb.dataset.applicationSelect);});});
    $('courses-body').addEventListener('click',event=>{const edit=event.target.closest('[data-course-edit]');const toggle=event.target.closest('[data-course-toggle]');if(edit)openCourse(edit.dataset.courseEdit);if(toggle)toggleCourse(toggle.dataset.courseToggle);});
    $('users-body').addEventListener('click',event=>{const edit=event.target.closest('[data-user-edit]');const reset=event.target.closest('[data-user-reset]');if(edit)openUser(edit.dataset.userEdit);if(reset)resetUserPassword(reset.dataset.userReset);});
    $('note-form').addEventListener('submit',async event=>{event.preventDefault();try{await api(`/applications/${state.activeApplicationForNotes}/notes`,{method:'POST',body:JSON.stringify({body:$('note-body').value,pinned:$('note-pinned').checked,version:null})});$('note-body').value='';$('note-pinned').checked=false;await renderNotes();}catch(error){toast(error.message,true);}});
    $('notes-list').addEventListener('click',async event=>{const button=event.target.closest('[data-note-delete]');if(button&&confirm('Удалить заметку?')){try{await api(`/applications/${state.activeApplicationForNotes}/notes/${button.dataset.noteDelete}`,{method:'DELETE'});await renderNotes();}catch(error){toast(error.message,true);}}});
    $('csv-preview').addEventListener('click',()=>runCsv(false)); $('csv-apply').addEventListener('click',()=>runCsv(true));
    document.body.addEventListener('click',event=>{const close=event.target.closest('[data-close-dialog]');if(close)$(close.dataset.closeDialog).close();});
}

function handleApplicationTableClick(event) {
    const view=event.target.closest('[data-application-view]'), edit=event.target.closest('[data-application-edit]'), notes=event.target.closest('[data-application-notes]'), archive=event.target.closest('[data-application-archive]');
    if(view)openApplication(view.dataset.applicationView,true); if(edit)openApplication(edit.dataset.applicationEdit,false); if(notes)openNotes(notes.dataset.applicationNotes); if(archive)archiveApplication(archive.dataset.applicationArchive);
}

async function runCsv(apply) {
    const file=$('csv-file').files[0]; if(!file)return toast('Выберите CSV-файл',true);
    const form=new FormData();form.append('file',file);
    try{const result=await api(`/applications/import/${apply?'apply':'preview'}?mode=${$('csv-mode').value}`,{method:'POST',body:form});$('csv-result').textContent=JSON.stringify(result,null,2);$('csv-apply').disabled=apply?true:result.invalidRows>0;if(apply){toast('Импорт завершён');await Promise.all([loadApplications(),loadDashboard()]);}}catch(error){toast(error.message,true);$('csv-result').textContent=error.message;}
}

function statusOptions(selected='NEW'){return ['NEW','UNDER_REVIEW','APPROVED','REJECTED','CANCELLED'].map(v=>`<option value="${v}" ${v===selected?'selected':''}>${statusLabel(v)}</option>`).join('');}
function statusLabel(value){return ({NEW:'Новая',UNDER_REVIEW:'На рассмотрении',APPROVED:'Одобрена',REJECTED:'Отклонена',CANCELLED:'Отменена'})[value]||value;}
function priorityLabel(value){return ({NOT_APPLICABLE:'Не рассчитывается',LOW:'Низкий',MEDIUM:'Средний',HIGH:'Высокий',CRITICAL:'Критический'})[value]||value;}
function educationTypeOptions(selected){return `<option value="" ${!selected?'selected':''}>Не указана</option>`+['FULL_TIME','PART_TIME','ONLINE'].map(v=>`<option value="${v}" ${v===selected?'selected':''}>${educationTypeLabel(v)}</option>`).join('');}
function educationTypeLabel(value){return ({FULL_TIME:'Очная',PART_TIME:'Очно-заочная',ONLINE:'Онлайн'})[value]||'Не указана';}
function formatDate(value){return value?new Intl.DateTimeFormat('ru-RU',{dateStyle:'short',timeStyle:'short'}).format(new Date(value)):'—';}
function empty(value){const normalized=String(value??'').trim();return normalized||null;}

boot().catch(error => {
    console.error('[Учебный центр] Boot failed', error);
    showLogin();
    toast(error.message || 'Не удалось инициализировать приложение', true);
});
