let currentUser = null;
let categories = [];

const $ = (id) => document.getElementById(id);

function showToast(msg, isError = false) {
    const t = $('toast');
    t.textContent = msg;
    t.className = isError ? 'toast error' : 'toast';
    setTimeout(() => t.classList.add('hidden'), 3200);
}

async function api(url, options = {}) {
    const res = await fetch(url, {
        headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
        ...options
    });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        throw new Error(data.error || `Request failed (${res.status})`);
    }
    return data;
}

function escapeHtml(str) {
    return String(str ?? '').replace(/[&<>"']/g, (c) => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
}

// --- Init & Health ---
async function init() {
    try {
        const health = await api('/api/health');
        if (!health.dbConnected) {
            $('dbBanner').textContent = `Database not connected: ${health.dbMessage}. Import sql/schema.sql and start MySQL.`;
            $('dbBanner').classList.remove('hidden');
            return;
        }
        await loadMe();
        await loadCategories();
        await Promise.all([loadServices(), loadTopRated(), loadActivity()]);
    } catch (err) {
        $('dbBanner').textContent = err.message;
        $('dbBanner').classList.remove('hidden');
    }
}

async function loadMe() {
    const data = await api('/api/auth/me');
    currentUser = data.authenticated ? data.user : null;
    renderAuth();
}

function renderAuth() {
    const area = $('authArea');
    const ordersBtn = $('tabOrdersBtn');
    const adminBtn = $('tabAdminBtn');

    if (currentUser) {
        area.innerHTML = `
            <span class="user-chip">${escapeHtml(currentUser.fullName)} (${escapeHtml(currentUser.role)})</span>
            <button class="btn btn-outline" id="logoutBtn">Logout</button>
        `;
        $('logoutBtn').onclick = logout;
        ordersBtn.classList.remove('hidden');
        if (currentUser.role === 'ADMIN') {
            adminBtn.classList.remove('hidden');
        } else {
            adminBtn.classList.add('hidden');
        }
    } else {
        area.innerHTML = `
            <button class="btn btn-outline" id="openLoginBtn">Sign In</button>
            <button class="btn btn-primary" id="openRegisterBtn">Register</button>
        `;
        $('openLoginBtn').onclick = () => openAuthModal('login');
        $('openRegisterBtn').onclick = () => openAuthModal('register');
        ordersBtn.classList.add('hidden');
        adminBtn.classList.add('hidden');
    }
}

async function logout() {
    await api('/api/auth/logout', { method: 'POST' });
    currentUser = null;
    renderAuth();
    switchTab('explore');
    showToast('Signed out.');
}

// --- Categories & Services ---
async function loadCategories() {
    const data = await api('/api/categories');
    categories = data.categories || [];
    const filterSel = $('filterCategory');
    const adminSel = $('svcCategoryId');
    filterSel.innerHTML = '<option value="">All Categories</option>';
    adminSel.innerHTML = '';
    categories.forEach((c) => {
        filterSel.innerHTML += `<option value="${escapeHtml(c.name)}">${escapeHtml(c.name)}</option>`;
        adminSel.innerHTML += `<option value="${c.id}">${escapeHtml(c.name)}</option>`;
    });
}

async function loadServices() {
    const params = new URLSearchParams();
    if ($('searchQuery').value.trim()) params.set('q', $('searchQuery').value.trim());
    if ($('filterCategory').value) params.set('category', $('filterCategory').value);
    if ($('filterLocation').value.trim()) params.set('location', $('filterLocation').value.trim());
    if ($('filterMinCost').value) params.set('minCost', $('filterMinCost').value);
    if ($('filterMaxCost').value) params.set('maxCost', $('filterMaxCost').value);
    if ($('filterTier').value) params.set('qualityTier', $('filterTier').value);

    const data = await api('/api/services?' + params.toString());
    renderServices(data.services || []);
    loadActivity();
}

function renderServices(list) {
    $('serviceCount').textContent = list.length;
    const grid = $('servicesGrid');
    if (!list.length) {
        grid.innerHTML = '<div class="panel">No services matched your criteria.</div>';
        return;
    }
    const isAdmin = currentUser && currentUser.role === 'ADMIN';
    grid.innerHTML = list.map((s) => `
        <div class="service-card">
            <div>
                <div class="card-top">
                    <span class="cat-badge">${escapeHtml(s.categoryName)}</span>
                    <span class="tier-badge tier-${escapeHtml(s.qualityTier)}">${escapeHtml(s.qualityTier)}</span>
                </div>
                <div class="service-title">${escapeHtml(s.title)}</div>
                <p class="service-desc">${escapeHtml(s.description || '')}</p>
            </div>
            <div class="service-meta">
                <div><strong>Provider:</strong> ${escapeHtml(s.providerName)} (${escapeHtml(s.providerContact)})</div>
                <div><strong>Location:</strong> ${escapeHtml(s.location)} &bull; <strong>Rating:</strong> &#9733; ${Number(s.avgRating).toFixed(1)} (${s.ratingCount})</div>
                <div class="price">&#8377;${Number(s.cost).toFixed(2)}</div>
            </div>
            <div class="card-actions">
                <button class="btn btn-primary btn-sm" onclick="placeOrder(${s.id}, 'ORDER')">Order</button>
                <button class="btn btn-outline btn-sm" onclick="placeOrder(${s.id}, 'CONTACT_REQUEST')">Contact Provider</button>
                <button class="btn btn-ghost btn-sm" onclick="openDetail(${s.id})">Feedback &amp; Rate</button>
                ${isAdmin ? `
                    <button class="btn btn-outline btn-sm" onclick="editService(${s.id})">Edit</button>
                    <button class="btn btn-danger btn-sm" onclick="deleteService(${s.id})">Delete</button>
                ` : ''}
            </div>
        </div>
    `).join('');
}

async function loadTopRated() {
    const data = await api('/api/services/top-rated?limit=5');
    const items = data.services || [];
    $('topRatedList').innerHTML = items.length ? items.map((s) => `
        <div class="top-item" onclick="openDetail(${s.id})">
            <div><strong>${escapeHtml(s.title)}</strong> <span style="color:var(--muted)">(${escapeHtml(s.providerName)})</span></div>
            <div>&#9733; ${Number(s.avgRating).toFixed(1)} (${s.ratingCount}) &bull; &#8377;${Number(s.cost).toFixed(0)}</div>
        </div>
    `).join('') : '<div style="color:var(--muted);font-size:13px;">No services yet.</div>';
}

async function loadActivity() {
    const data = await api('/api/activity');
    const list = data.activities || [];
    $('activityList').innerHTML = list.length
        ? list.map((a) => `<li>${escapeHtml(a)}</li>`).join('')
        : '<li>No recent activity yet.</li>';
}

// --- Autocomplete (Trie) ---
let acTimer = null;
$('searchQuery').addEventListener('input', () => {
    clearTimeout(acTimer);
    const q = $('searchQuery').value.trim();
    if (!q) {
        $('autocompleteList').classList.add('hidden');
        return;
    }
    acTimer = setTimeout(async () => {
        try {
            const data = await api('/api/services/autocomplete?q=' + encodeURIComponent(q));
            const suggestions = data.suggestions || [];
            if (!suggestions.length) {
                $('autocompleteList').classList.add('hidden');
                return;
            }
            $('autocompleteList').innerHTML = suggestions.map((s) => `
                <div class="autocomplete-item" onclick="selectSuggestion('${escapeHtml(s.title).replace(/'/g, "\\'")}')">
                    <span>${escapeHtml(s.title)}</span>
                    <span style="color:var(--muted)">${escapeHtml(s.categoryName)}</span>
                </div>
            `).join('');
            $('autocompleteList').classList.remove('hidden');
        } catch {}
    }, 150);
});

window.selectSuggestion = (title) => {
    $('searchQuery').value = title;
    $('autocompleteList').classList.add('hidden');
    loadServices();
};

document.addEventListener('click', (e) => {
    if (!e.target.closest('.autocomplete-wrap')) {
        $('autocompleteList').classList.add('hidden');
    }
});

// --- Orders ---
window.placeOrder = async (serviceId, orderType) => {
    if (!currentUser) {
        openAuthModal('login');
        showToast('Please sign in to place an order or contact a provider.', true);
        return;
    }
    const notes = prompt(orderType === 'ORDER' ? 'Enter preferred date/address notes:' : 'Enter your message for the service provider:');
    if (notes === null) return;
    try {
        await api('/api/orders', {
            method: 'POST',
            body: JSON.stringify({ serviceId, orderType, notes })
        });
        showToast(orderType === 'ORDER' ? 'Service order placed!' : 'Contact request sent!');
        loadActivity();
    } catch (err) {
        showToast(err.message, true);
    }
};

async function loadMyOrders() {
    const data = await api('/api/orders/my');
    const orders = data.orders || [];
    $('myOrdersList').innerHTML = renderOrdersTable(orders, false);
}

function renderOrdersTable(orders, isAdmin) {
    if (!orders.length) return '<p style="color:var(--muted);padding:10px 0;">No orders found.</p>';
    return `<table>
        <thead>
            <tr><th>ID</th>${isAdmin ? '<th>Customer</th>' : ''}<th>Service</th><th>Provider</th><th>Type</th><th>Notes</th><th>Status</th><th>Created</th>${isAdmin ? '<th>Action</th>' : ''}</tr>
        </thead>
        <tbody>
            ${orders.map((o) => `<tr>
                <td>#${o.id}</td>
                ${isAdmin ? `<td>${escapeHtml(o.userName)}</td>` : ''}
                <td>${escapeHtml(o.serviceTitle)}</td>
                <td>${escapeHtml(o.providerName)} (${escapeHtml(o.providerContact)})</td>
                <td>${escapeHtml(o.orderType)}</td>
                <td>${escapeHtml(o.notes || '-')}</td>
                <td><strong>${escapeHtml(o.status)}</strong></td>
                <td>${escapeHtml(o.createdAt)}</td>
                ${isAdmin ? `<td>
                    <select onchange="updateOrderStatus(${o.id}, this.value)">
                        ${['PENDING','CONFIRMED','COMPLETED','CANCELLED'].map(st => `<option value="${st}" ${st === o.status ? 'selected' : ''}>${st}</option>`).join('')}
                    </select>
                </td>` : ''}
            </tr>`).join('')}
        </tbody>
    </table>`;
}

// --- Service Detail, Feedback & Rating ---
window.openDetail = async (id) => {
    try {
        const data = await api('/api/services/' + id);
        const s = data.service;
        const feedbacks = data.feedbacks || [];
        const ratings = data.ratings || [];

        $('detailContent').innerHTML = `
            <span class="cat-badge">${escapeHtml(s.categoryName)}</span>
            <span class="tier-badge tier-${escapeHtml(s.qualityTier)}">${escapeHtml(s.qualityTier)}</span>
            <h2 style="margin-top:8px;">${escapeHtml(s.title)}</h2>
            <p style="color:var(--muted);margin:6px 0 10px;">${escapeHtml(s.description || '')}</p>
            <p><strong>Provider:</strong> ${escapeHtml(s.providerName)} &bull; <strong>Contact:</strong> ${escapeHtml(s.providerContact)} &bull; <strong>Location:</strong> ${escapeHtml(s.location)}</p>
            <p style="margin-top:4px;"><strong>Cost:</strong> &#8377;${Number(s.cost).toFixed(2)} &bull; <strong>Avg Rating:</strong> &#9733; ${Number(s.avgRating).toFixed(1)} (${s.ratingCount} ratings)</p>

            <div class="detail-section">
                <h3>Rate Service Provider</h3>
                <form class="form-stack" onsubmit="submitRating(event, ${s.id})">
                    <div class="two-col">
                        <select id="rateScore">
                            <option value="5">5 - Excellent</option>
                            <option value="4">4 - Very Good</option>
                            <option value="3">3 - Average</option>
                            <option value="2">2 - Poor</option>
                            <option value="1">1 - Bad</option>
                        </select>
                        <input type="text" id="rateReview" placeholder="Short review (optional)">
                    </div>
                    <button type="submit" class="btn btn-primary btn-sm">Submit Rating</button>
                </form>
                ${ratings.map(r => `<div class="review-item"><strong>${escapeHtml(r.userName)}</strong> &bull; &#9733; ${r.score}/5<br>${escapeHtml(r.review || '')}</div>`).join('')}
            </div>

            <div class="detail-section">
                <h3>Customer Feedback</h3>
                <form class="form-stack" onsubmit="submitFeedback(event, ${s.id})">
                    <textarea id="fbComment" rows="2" placeholder="Share your feedback after getting this service..." required></textarea>
                    <button type="submit" class="btn btn-outline btn-sm">Post Feedback</button>
                </form>
                ${feedbacks.map(f => `<div class="review-item"><strong>${escapeHtml(f.userName)}</strong> <span style="color:var(--muted);font-size:11px;">${escapeHtml(f.createdAt)}</span><br>${escapeHtml(f.comment)}</div>`).join('')}
            </div>
        `;
        $('detailModal').classList.remove('hidden');
    } catch (err) {
        showToast(err.message, true);
    }
};

window.submitRating = async (e, serviceId) => {
    e.preventDefault();
    if (!currentUser) { openAuthModal('login'); return showToast('Sign in to rate.', true); }
    try {
        await api('/api/ratings', {
            method: 'POST',
            body: JSON.stringify({
                serviceId,
                score: $('rateScore').value,
                review: $('rateReview').value
            })
        });
        showToast('Rating saved!');
        openDetail(serviceId);
        loadServices();
        loadTopRated();
    } catch (err) { showToast(err.message, true); }
};

window.submitFeedback = async (e, serviceId) => {
    e.preventDefault();
    if (!currentUser) { openAuthModal('login'); return showToast('Sign in to post feedback.', true); }
    try {
        await api('/api/feedback', {
            method: 'POST',
            body: JSON.stringify({ serviceId, comment: $('fbComment').value })
        });
        showToast('Feedback posted!');
        openDetail(serviceId);
    } catch (err) { showToast(err.message, true); }
};

// --- Admin Actions ---
$('addCategoryForm').onsubmit = async (e) => {
    e.preventDefault();
    try {
        await api('/api/admin/categories', {
            method: 'POST',
            body: JSON.stringify({ name: $('catName').value, description: $('catDesc').value })
        });
        $('addCategoryForm').reset();
        await loadCategories();
        showToast('Category added!');
    } catch (err) { showToast(err.message, true); }
};

$('serviceForm').onsubmit = async (e) => {
    e.preventDefault();
    const editId = $('editServiceId').value;
    const payload = {
        categoryId: $('svcCategoryId').value,
        title: $('svcTitle').value,
        description: $('svcDesc').value,
        providerName: $('svcProviderName').value,
        providerContact: $('svcProviderContact').value,
        cost: $('svcCost').value,
        qualityTier: $('svcTier').value,
        location: $('svcLocation').value
    };
    try {
        if (editId) {
            await api('/api/admin/services/' + editId, { method: 'PUT', body: JSON.stringify(payload) });
            showToast('Service updated!');
        } else {
            await api('/api/admin/services', { method: 'POST', body: JSON.stringify(payload) });
            showToast('Service added!');
        }
        resetServiceForm();
        loadServices();
        loadTopRated();
    } catch (err) { showToast(err.message, true); }
};

window.editService = async (id) => {
    const data = await api('/api/services/' + id);
    const s = data.service;
    $('editServiceId').value = s.id;
    $('svcCategoryId').value = s.categoryId;
    $('svcTitle').value = s.title;
    $('svcDesc').value = s.description || '';
    $('svcProviderName').value = s.providerName;
    $('svcProviderContact').value = s.providerContact;
    $('svcCost').value = s.cost;
    $('svcTier').value = s.qualityTier;
    $('svcLocation').value = s.location;
    $('serviceFormTitle').textContent = 'Edit Service #' + s.id;
    $('cancelEditBtn').classList.remove('hidden');
    switchTab('admin');
};

function resetServiceForm() {
    $('serviceForm').reset();
    $('editServiceId').value = '';
    $('serviceFormTitle').textContent = 'Add New Service';
    $('cancelEditBtn').classList.add('hidden');
}
$('cancelEditBtn').onclick = resetServiceForm;

window.deleteService = async (id) => {
    if (!confirm('Delete service #' + id + '?')) return;
    try {
        await api('/api/admin/services/' + id, { method: 'DELETE' });
        showToast('Service deleted.');
        loadServices();
        loadTopRated();
    } catch (err) { showToast(err.message, true); }
};

async function loadAdminOrders() {
    const data = await api('/api/admin/orders');
    $('adminOrdersList').innerHTML = renderOrdersTable(data.orders || [], true);
}

window.updateOrderStatus = async (orderId, status) => {
    try {
        await api('/api/admin/orders/' + orderId, { method: 'PUT', body: JSON.stringify({ status }) });
        showToast(`Order #${orderId} updated to ${status}`);
    } catch (err) { showToast(err.message, true); }
};

// --- Tabs & Auth Modal ---
function switchTab(name) {
    document.querySelectorAll('.tab-btn').forEach((b) => b.classList.toggle('active', b.dataset.tab === name));
    document.querySelectorAll('.tab-panel').forEach((p) => {
        p.classList.toggle('hidden', p.id !== 'tab-' + name);
        p.classList.toggle('active', p.id === 'tab-' + name);
    });
    if (name === 'orders') loadMyOrders();
    if (name === 'admin') loadAdminOrders();
}

document.querySelectorAll('.tab-btn').forEach((btn) => {
    btn.onclick = () => switchTab(btn.dataset.tab);
});

function openAuthModal(mode) {
    $('authModal').classList.remove('hidden');
    document.querySelectorAll('.modal-tab').forEach((t) => t.classList.toggle('active', t.dataset.auth === mode));
    $('loginForm').classList.toggle('hidden', mode !== 'login');
    $('registerForm').classList.toggle('hidden', mode !== 'register');
}

document.querySelectorAll('.modal-tab').forEach((t) => {
    t.onclick = () => openAuthModal(t.dataset.auth);
});

$('closeAuthModal').onclick = () => $('authModal').classList.add('hidden');
$('closeDetailModal').onclick = () => $('detailModal').classList.add('hidden');

$('fillUserDemo').onclick = () => { $('loginEmail').value = 'rahul@example.com'; $('loginPassword').value = 'user123'; };
$('fillAdminDemo').onclick = () => { $('loginEmail').value = 'admin@eservices.com'; $('loginPassword').value = 'admin123'; };

$('loginForm').onsubmit = async (e) => {
    e.preventDefault();
    try {
        const data = await api('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({ email: $('loginEmail').value, password: $('loginPassword').value })
        });
        currentUser = data.user;
        $('authModal').classList.add('hidden');
        renderAuth();
        loadServices();
        showToast('Welcome back, ' + currentUser.fullName + '!');
    } catch (err) { showToast(err.message, true); }
};

$('registerForm').onsubmit = async (e) => {
    e.preventDefault();
    try {
        const data = await api('/api/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                fullName: $('regName').value,
                email: $('regEmail').value,
                password: $('regPassword').value,
                phone: $('regPhone').value,
                location: $('regLocation').value
            })
        });
        currentUser = data.user;
        $('authModal').classList.add('hidden');
        renderAuth();
        loadServices();
        showToast('Account created! Welcome, ' + currentUser.fullName);
    } catch (err) { showToast(err.message, true); }
};

$('searchBtn').onclick = loadServices;
$('resetBtn').onclick = () => {
    ['searchQuery', 'filterCategory', 'filterLocation', 'filterMinCost', 'filterMaxCost', 'filterTier'].forEach((id) => $(id).value = '');
    loadServices();
};
$('refreshOrdersBtn').onclick = loadMyOrders;
$('refreshAdminOrdersBtn').onclick = loadAdminOrders;

init();
