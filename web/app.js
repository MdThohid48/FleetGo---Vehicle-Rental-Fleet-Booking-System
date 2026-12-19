const state = {
    rentalType: 'any',
    allVehicles: [],
    bookings: [],
    favourites: JSON.parse(localStorage.getItem('auto_ultimate_favs') || '[]'),
    token: localStorage.getItem('auto_ultimate_token') || '',
    user: JSON.parse(localStorage.getItem('auto_ultimate_user') || 'null'),
    authRole: 'USER',
    authMode: 'login',
    currentView: 'home',
    viewHistory: []
};

// Live clock
function updateClock() {
    const el = document.getElementById('live-clock');
    if (el) el.textContent = new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' }) + ' (IST)';
}
updateClock();
setInterval(updateClock, 30000);

// Button loading helper
function setBtnLoading(btn, loading, loadingText = 'Loading...') {
    if (!btn) return;
    if (loading) {
        btn.dataset.origHtml = btn.innerHTML;
        btn.disabled = true;
        btn.innerHTML = `<span class="spinner"></span>${loadingText}`;
    } else {
        btn.disabled = false;
        if (btn.dataset.origHtml) btn.innerHTML = btn.dataset.origHtml;
    }
}

// API helper
async function api(url, options = {}) {
    const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
    if (state.token) headers['Authorization'] = `Bearer ${state.token}`;
    const res = await fetch(url, { ...options, headers });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || `Request failed (${res.status})`);
    return data;
}

// Auth UI rendering
function renderAuthHeader() {
    const area = document.getElementById('header-auth-area');
    const sideLabel = document.getElementById('side-auth-label');
    const isAdmin = state.user && state.user.role === 'ADMIN';
    const isUser = state.user && state.user.role === 'USER';

    if (state.user) {
        area.innerHTML = `
            <span class="user-pill">
                <span>${state.user.fullName}</span>
                <span class="role-chip">${state.user.role}</span>
            </span>
            <button class="btn btn-outline btn-sm" id="btn-logout">Sign out</button>
        `;
        document.getElementById('btn-logout').addEventListener('click', handleLogout);
        sideLabel.textContent = isAdmin ? 'Admin Account' : 'My Account';
    } else {
        area.innerHTML = `
            <button class="btn btn-outline btn-sm" id="btn-header-login">Sign in</button>
            <button class="btn btn-dark btn-sm" id="btn-header-register">Create account</button>
        `;
        document.getElementById('btn-header-login').addEventListener('click', () => openAuthView('USER', 'login'));
        document.getElementById('btn-header-register').addEventListener('click', () => openAuthView('USER', 'register'));
        sideLabel.textContent = 'Account';
    }

    // Strict role-based sidebar visibility:
    // Admin sees ONLY Administration & Account (no customer booking/rental pages).
    // Logged-in User sees ONLY customer pages (no Admin tab).
    // Guest sees customer pages + Admin sign-in entry.
    const customerViews = ['home', 'customer', 'recents', 'favourites'];
    document.querySelectorAll('.side-item').forEach(btn => {
        const v = btn.dataset.view;
        if (customerViews.includes(v)) {
            btn.classList.toggle('hidden', !!isAdmin);
        } else if (v === 'admin') {
            btn.classList.toggle('hidden', !!isUser);
        }
    });
}

function openAuthView(role = 'USER', mode = 'login') {
    state.authRole = role;
    state.authMode = role === 'ADMIN' ? 'login' : mode;
    syncAuthFormUi();
    switchView('auth', true);
}

function syncAuthFormUi() {
    if (state.authRole === 'ADMIN') {
        state.authMode = 'login';
    }
    document.querySelectorAll('#auth-role-tabs .seg-btn').forEach(b => {
        b.classList.toggle('active', b.dataset.role === state.authRole);
    });
    const modeTabs = document.getElementById('auth-mode-tabs');
    const regTab = document.getElementById('auth-register-tab');
    const isAdminTab = state.authRole === 'ADMIN';
    regTab.classList.toggle('hidden', isAdminTab);
    modeTabs.style.gridTemplateColumns = isAdminTab ? '1fr' : '1fr 1fr';

    document.querySelectorAll('.mode-tab').forEach(t => {
        t.classList.toggle('active', t.dataset.mode === state.authMode);
    });

    const isReg = state.authMode === 'register' && !isAdminTab;
    const regFields = document.getElementById('auth-register-fields');
    regFields.classList.toggle('hidden', !isReg);
    document.getElementById('a-name').required = isReg;
    document.getElementById('a-phone').required = isReg;

    const roleLabel = isAdminTab ? 'Admin' : 'User';
    document.getElementById('auth-title').textContent = isReg
        ? 'Create User account'
        : `${roleLabel} sign in`;
    document.getElementById('auth-subtitle').textContent = isAdminTab
        ? 'Sign in with your administrator credentials to manage the fleet.'
        : (isReg
            ? 'Create your Auto Ultimate account to browse and book vehicles.'
            : 'Sign in with your account to view rentals and book vehicles.');
    document.getElementById('auth-submit-btn').textContent = isReg
        ? 'Create account'
        : `Sign in as ${roleLabel}`;
}

document.querySelectorAll('#auth-role-tabs .seg-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        state.authRole = btn.dataset.role;
        if (state.authRole === 'ADMIN') state.authMode = 'login';
        syncAuthFormUi();
    });
});

document.querySelectorAll('.mode-tab').forEach(tab => {
    tab.addEventListener('click', () => {
        if (state.authRole === 'ADMIN' && tab.dataset.mode === 'register') return;
        state.authMode = tab.dataset.mode;
        syncAuthFormUi();
    });
});

document.getElementById('auth-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const btn = document.getElementById('auth-submit-btn');
    setBtnLoading(btn, true, state.authMode === 'register' ? 'Creating account...' : 'Signing in...');
    try {
        const endpoint = state.authMode === 'register' ? '/api/auth/register' : '/api/auth/login';
        const payload = {
            role: state.authRole,
            email: document.getElementById('a-email').value.trim(),
            password: document.getElementById('a-password').value
        };
        if (state.authMode === 'register') {
            payload.fullName = document.getElementById('a-name').value.trim();
            payload.phone = document.getElementById('a-phone').value.trim();
            payload.licenseNumber = document.getElementById('a-license').value.trim();
        }
        const data = await api(endpoint, { method: 'POST', body: JSON.stringify(payload) });
        state.token = data.token;
        state.user = data.user;
        localStorage.setItem('auto_ultimate_token', state.token);
        localStorage.setItem('auto_ultimate_user', JSON.stringify(state.user));
        renderAuthHeader();
        showToast(`Welcome, ${state.user.fullName}!`, 'success');
        document.getElementById('auth-form').reset();
        switchView(state.user.role === 'ADMIN' ? 'admin' : 'home', true);
    } catch (err) {
        showToast(err.message, 'error');
    } finally {
        setBtnLoading(btn, false);
        syncAuthFormUi();
    }
});

async function handleLogout() {
    const btn = document.getElementById('btn-logout');
    setBtnLoading(btn, true, 'Signing out...');
    try {
        await api('/api/auth/logout', { method: 'POST' });
    } catch (_) {}
    state.token = '';
    state.user = null;
    localStorage.removeItem('auto_ultimate_token');
    localStorage.removeItem('auto_ultimate_user');
    renderAuthHeader();
    showToast('Signed out successfully.', 'info');
    switchView('home', true);
}

// Navigation with strict role enforcement & history tracking
function switchView(target, bypassGuard = false, recordHistory = true) {
    const isAdmin = state.user && state.user.role === 'ADMIN';
    const customerViews = ['home', 'customer', 'recents', 'favourites'];

    if (!bypassGuard && isAdmin && customerViews.includes(target)) {
        showToast('Administrators manage the fleet and cannot access customer rental pages.', 'info');
        target = 'admin';
    }

    if (target === 'admin' && !bypassGuard && !isAdmin) {
        showToast('Please sign in with an Admin account to access Administration.', 'info');
        openAuthView('ADMIN', 'login');
        return;
    }

    if (recordHistory && state.currentView && state.currentView !== target) {
        state.viewHistory.push(state.currentView);
        if (state.viewHistory.length > 20) state.viewHistory.shift();
    }
    state.currentView = target;

    document.querySelectorAll('.side-item').forEach(b => {
        const isAuthActive = b.dataset.view === 'auth' && (target === 'auth' || target === 'account');
        b.classList.toggle('active', b.dataset.view === target || isAuthActive);
    });
    document.querySelectorAll('.view').forEach(v => v.classList.toggle('active', v.id === `view-${target}`));
    window.scrollTo({ top: 0, behavior: 'smooth' });

    if (target === 'admin') refreshAdmin();
    if (target === 'recents') loadRecentRentals();
    if (target === 'favourites') renderFavourites();
    if (target === 'home') loadRecentRentals();
    if (target === 'account') renderAccountProfile();
}

function goBack() {
    const isAdmin = state.user && state.user.role === 'ADMIN';
    while (state.viewHistory.length > 0) {
        const prev = state.viewHistory.pop();
        if (prev && prev !== state.currentView) {
            if (isAdmin && ['home', 'customer', 'recents', 'favourites'].includes(prev)) continue;
            if (prev === 'auth' && state.user) continue;
            if (prev === 'account' && !state.user) continue;
            switchView(prev, false, false);
            return;
        }
    }
    switchView(isAdmin ? 'admin' : 'home', false, false);
}

document.querySelectorAll('[data-back]').forEach(btn => {
    btn.addEventListener('click', goBack);
});

document.querySelectorAll('.side-item').forEach(btn => {
    btn.addEventListener('click', () => {
        if (btn.dataset.view === 'auth' && !state.user) {
            openAuthView('USER', 'login');
        } else if (btn.dataset.view === 'auth' && state.user) {
            switchView('account');
        } else {
            switchView(btn.dataset.view);
        }
    });
});

document.querySelectorAll('[data-nav]').forEach(el => {
    el.addEventListener('click', (e) => {
        e.preventDefault();
        switchView(el.dataset.nav);
    });
});

// Collapsible Filter Panel (Hidden by default)
const filterPanel = document.getElementById('filter-panel');
const toggleFiltersLabel = document.getElementById('toggle-filters-label');
function toggleFilters(forceOpen) {
    const isCollapsed = typeof forceOpen === 'boolean' ? !forceOpen : !filterPanel.classList.contains('collapsed');
    filterPanel.classList.toggle('collapsed', isCollapsed);
    toggleFiltersLabel.textContent = isCollapsed ? 'Filters' : 'Hide filters';
}
document.getElementById('btn-toggle-filters').addEventListener('click', () => toggleFilters());
document.getElementById('btn-close-filters').addEventListener('click', () => toggleFilters(false));

function jumpToCategory(cat) {
    document.querySelectorAll('.cat-check').forEach(cb => { cb.checked = cb.value === cat; });
    switchView('customer');
    renderFleetGrid();
}

// Filters
document.querySelectorAll('#rental-type-group .seg-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        document.querySelectorAll('#rental-type-group .seg-btn').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');
        state.rentalType = btn.dataset.rental;
        renderFleetGrid();
    });
});

document.getElementById('only-available-toggle').addEventListener('change', renderFleetGrid);
document.getElementById('insurable-only-toggle').addEventListener('change', renderFleetGrid);
document.getElementById('search-input').addEventListener('input', renderFleetGrid);
document.getElementById('min-price-input').addEventListener('input', () => { renderHistogram(); renderFleetGrid(); });
document.getElementById('max-price-input').addEventListener('input', () => { renderHistogram(); renderFleetGrid(); });
document.getElementById('sort-select').addEventListener('change', renderFleetGrid);
document.querySelectorAll('.cat-check').forEach(cb => cb.addEventListener('change', renderFleetGrid));
document.getElementById('booking-status-filter').addEventListener('change', renderBookingsTable);

document.getElementById('btn-reset-filters').addEventListener('click', () => {
    state.rentalType = 'any';
    document.querySelectorAll('#rental-type-group .seg-btn').forEach(b => b.classList.toggle('active', b.dataset.rental === 'any'));
    document.getElementById('only-available-toggle').checked = false;
    document.getElementById('insurable-only-toggle').checked = false;
    document.getElementById('search-input').value = '';
    document.getElementById('min-price-input').value = 0;
    document.getElementById('max-price-input').value = 50;
    document.querySelectorAll('.cat-check').forEach(cb => { cb.checked = true; });
    renderHistogram();
    renderFleetGrid();
});

// Data Loaders
async function loadMetrics() {
    try {
        const m = await api('/api/metrics');
        document.getElementById('home-stat-total').textContent = m.totalVehicles;
        document.getElementById('home-stat-avail').textContent = m.availableVehicles;
        document.getElementById('m-total').textContent = m.totalVehicles;
        document.getElementById('m-avail').textContent = m.availableVehicles;
        document.getElementById('m-rented').textContent = m.rentedVehicles;
        document.getElementById('m-maint').textContent = m.maintenanceVehicles;
        document.getElementById('m-active').textContent = m.activeBookings;
        document.getElementById('m-rev').textContent = `$${Number(m.totalRevenue).toFixed(2)}`;
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadVehicles() {
    const grid = document.getElementById('fleet-grid');
    if (grid && state.allVehicles.length === 0) {
        grid.innerHTML = `<div class="loading-state"><span class="spinner"></span>Loading fleet...</div>`;
    }
    try {
        state.allVehicles = await api('/api/vehicles');
        updateFavCount();
        renderHistogram();
        renderHomeShowcase();
        renderFleetGrid();
        renderFavourites();
    } catch (err) {
        showToast(err.message, 'error');
    }
}

async function loadRecentRentals(btn = null) {
    if (btn) setBtnLoading(btn, true, 'Refreshing...');
    try {
        state.bookings = await api('/api/bookings');
        renderRecentRentals();
    } catch (err) {
        showToast(err.message, 'error');
    } finally {
        if (btn) setBtnLoading(btn, false);
    }
}

document.getElementById('btn-refresh-recents').addEventListener('click', (e) => loadRecentRentals(e.currentTarget));

function renderRecentRentals() {
    const userEmail = state.user && state.user.role === 'USER' ? state.user.email.toLowerCase() : null;
    const list = userEmail
        ? state.bookings.filter(b => b.customer.email.toLowerCase() === userEmail)
        : state.bookings;

    const sub = document.getElementById('recents-subtitle');
    if (sub) {
        sub.textContent = userEmail
            ? `Showing rental history for ${state.user.fullName} (${state.user.email}).`
            : 'Recent active and completed bookings across the fleet. Sign in to view only your bookings.';
    }

    const buildHtml = (items) => {
        if (items.length === 0) {
            return `<div class="clean-panel" style="text-align:center;color:var(--muted);">No rental history yet. Book a vehicle to see it here.</div>`;
        }
        return items.map(b => `
            <div class="recent-item">
                <img class="recent-thumb" src="${b.vehicle.imageUrl}" alt="${b.vehicle.brand} ${b.vehicle.vehicleName}" />
                <div class="recent-info">
                    <h4>${b.vehicle.brand} ${b.vehicle.vehicleName}</h4>
                    <p>Booking #${b.bookingId} · ${b.costBreakdown.rentalHours}h · ${b.customer.fullName}</p>
                </div>
                <div class="recent-right">
                    <span class="tag-light tag-${b.status}">${b.status}</span>
                    <div class="recent-cost">
                        <strong>$${Number(b.costBreakdown.totalCost).toFixed(2)}</strong>
                        <span>Total</span>
                    </div>
                    ${b.vehicle.availabilityStatus === 'AVAILABLE'
                        ? `<button class="btn btn-outline btn-sm" onclick="openBookingModal(${b.vehicle.vehicleId})">Book again</button>`
                        : b.status === 'ACTIVE'
                            ? `<button class="btn btn-outline btn-sm" onclick="completeBooking(${b.bookingId}, this)">Return</button>`
                            : ''}
                </div>
            </div>
        `).join('');
    };

    const homeList = document.getElementById('home-recents-list');
    if (homeList) homeList.innerHTML = buildHtml(list.slice(0, 3));
    const pageList = document.getElementById('recents-page-list');
    if (pageList) pageList.innerHTML = buildHtml(list);
}

function renderHistogram() {
    const container = document.getElementById('price-histogram');
    if (!container) return;
    const minVal = Number(document.getElementById('min-price-input').value || 0);
    const maxVal = Number(document.getElementById('max-price-input').value || 50);
    const heights = [18, 28, 36, 48, 62, 74, 88, 96, 82, 76, 68, 54, 46, 58, 70, 52, 40, 34, 42, 30, 22, 18];
    container.innerHTML = heights.map((h, i) => {
        const barPrice = (i / (heights.length - 1)) * 50;
        return `<div class="hist-bar ${barPrice >= minVal && barPrice <= maxVal ? 'in-range' : ''}" style="height:${h}%"></div>`;
    }).join('');
}

function formatSpecs(v) {
    if (v.category === 'CAR') return `${v.fuelType} · ${v.seatingCapacity} seats · +$${Number(v.fuelSurchargePerHour).toFixed(2)}/hr fuel`;
    if (v.category === 'BIKE') return `${v.engineCC}cc · Helmet: ${v.helmetIncluded ? 'Included' : 'Optional'}`;
    return `${v.batteryRangeKm} km range · ${Math.round(v.evDiscountRate * 100)}% eco savings`;
}

function getDisplayPrice(v) {
    if (state.rentalType === 'day') return { amount: (v.pricePerHour * 24 * 0.9).toFixed(2), unit: '/ day' };
    return { amount: Number(v.pricePerHour).toFixed(2), unit: '/ hour' };
}

function getRating(id) {
    const ratings = ['4.9', '4.7', '4.8', '4.6', '5.0', '4.8', '4.7', '4.9', '4.6', '4.8'];
    const counts = [142, 88, 310, 64, 215, 193, 77, 128, 94, 53];
    return { score: ratings[id % ratings.length], count: counts[id % counts.length] };
}

function isFav(id) { return state.favourites.includes(id); }

function toggleFav(e, id) {
    e.stopPropagation();
    state.favourites = isFav(id) ? state.favourites.filter(x => x !== id) : [...state.favourites, id];
    localStorage.setItem('auto_ultimate_favs', JSON.stringify(state.favourites));
    updateFavCount();
    renderFleetGrid();
    renderHomeShowcase();
    renderFavourites();
}

function updateFavCount() {
    const el = document.getElementById('fav-count');
    if (el) el.textContent = state.favourites.length;
}

function buildVehicleCard(v) {
    const r = getRating(v.vehicleId);
    const p = getDisplayPrice(v);
    const favActive = isFav(v.vehicleId);
    const isAvail = v.availabilityStatus === 'AVAILABLE';
    const dist = 90 + (v.vehicleId * 37) % 260;
    const mins = Math.max(2, Math.round(dist / 35));

    return `
        <article class="vehicle-card" onclick="${isAvail ? `openBookingModal(${v.vehicleId})` : ''}">
            <div class="vc-top">
                <div class="vc-meta">
                    <span>${dist}m (${mins} min)</span>
                    <span class="rating-pill"><span class="star">★</span> ${r.score} <em>(${r.count})</em></span>
                </div>
                <button class="fav-btn ${favActive ? 'active' : ''}" onclick="toggleFav(event, ${v.vehicleId})" aria-label="Save to favourites">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="${favActive ? 'currentColor' : 'none'}" stroke="currentColor" stroke-width="1.9">
                        <path d="M12 20.5s-7.5-4.7-9.2-9.2C1.7 8 3.6 5 6.8 5c2 0 3.5 1.1 5.2 3 1.7-1.9 3.2-3 5.2-3 3.2 0 5.1 3 4 6.3-1.7 4.5-9.2 9.2-9.2 9.2Z"/>
                    </svg>
                </button>
            </div>
            <div class="vc-img">
                <img src="${v.imageUrl}" alt="${v.brand} ${v.vehicleName}" loading="lazy" />
            </div>
            <div class="vc-bottom">
                <div>
                    <div class="vc-title">${v.brand} ${v.vehicleName}</div>
                    <div class="vc-spec">${formatSpecs(v)}</div>
                </div>
                <div class="price-display">
                    <strong>$${p.amount}</strong><span> ${p.unit}</span>
                </div>
            </div>
            <div class="vc-status-row">
                <div style="display:flex;gap:6px;align-items:center;">
                    <span class="tag-light tag-${v.availabilityStatus}">${v.availabilityStatus}</span>
                </div>
                <button class="btn ${isAvail ? 'btn-dark' : 'btn-outline'} btn-sm" ${isAvail ? '' : 'disabled'} onclick="event.stopPropagation();openBookingModal(${v.vehicleId})">
                    ${isAvail ? 'Book now' : 'Unavailable'}
                </button>
            </div>
        </article>
    `;
}

function getFilteredVehicles() {
    const selectedCats = Array.from(document.querySelectorAll('.cat-check:checked')).map(cb => cb.value);
    const availOnly = document.getElementById('only-available-toggle').checked;
    const insOnly = document.getElementById('insurable-only-toggle').checked;
    const q = document.getElementById('search-input').value.trim().toLowerCase();
    const minP = Number(document.getElementById('min-price-input').value || 0);
    const maxP = Number(document.getElementById('max-price-input').value || 9999);
    const sortMode = document.getElementById('sort-select').value;

    const filtered = state.allVehicles.filter(v => {
        if (!selectedCats.includes(v.category)) return false;
        if (availOnly && v.availabilityStatus !== 'AVAILABLE') return false;
        if (insOnly && !v.insurable) return false;
        if (v.pricePerHour < minP || v.pricePerHour > maxP) return false;
        if (q && !`${v.brand} ${v.vehicleName} ${v.registrationNumber}`.toLowerCase().includes(q)) return false;
        return true;
    });

    if (sortMode === 'price-asc') filtered.sort((a, b) => a.pricePerHour - b.pricePerHour);
    else if (sortMode === 'price-desc') filtered.sort((a, b) => b.pricePerHour - a.pricePerHour);
    else if (sortMode === 'name') filtered.sort((a, b) => (`${a.brand} ${a.vehicleName}`).localeCompare(`${b.brand} ${b.vehicleName}`));
    return filtered;
}

function renderFleetGrid() {
    const list = getFilteredVehicles();
    document.getElementById('catalog-count-heading').textContent = `${list.length} vehicle${list.length === 1 ? '' : 's'} to rent`;
    const grid = document.getElementById('fleet-grid');
    grid.innerHTML = list.length
        ? list.map(buildVehicleCard).join('')
        : `<div class="clean-panel" style="grid-column:1/-1;text-align:center;color:var(--muted);">No vehicles match the selected filters.</div>`;
}

function renderHomeShowcase() {
    const avail = state.allVehicles.filter(v => v.availabilityStatus === 'AVAILABLE');
    document.getElementById('home-featured-grid').innerHTML = avail.slice(0, 3).map(buildVehicleCard).join('');
    const spot = avail.find(v => v.category === 'CAR') || avail[0];
    if (spot) {
        document.getElementById('spot-img').src = spot.imageUrl;
        document.getElementById('spot-title').textContent = `${spot.brand} ${spot.vehicleName}`;
        document.getElementById('spot-sub').textContent = formatSpecs(spot);
        document.getElementById('spot-price').textContent = `$${Number(spot.pricePerHour).toFixed(2)}`;
        document.getElementById('spot-status').textContent = spot.availabilityStatus;
        document.getElementById('spot-book-btn').onclick = () => openBookingModal(spot.vehicleId);
    }
}

function renderFavourites() {
    const list = state.allVehicles.filter(v => isFav(v.vehicleId));
    document.getElementById('favourites-grid').innerHTML = list.length
        ? list.map(buildVehicleCard).join('')
        : `<div class="clean-panel" style="grid-column:1/-1;text-align:center;color:var(--muted);">No favourites saved yet. Click the heart icon on any vehicle card.</div>`;
}

// BOOKING MODAL (Strictly blocked for Admin)
function openBookingModal(vehicleId) {
    if (state.user && state.user.role === 'ADMIN') {
        showToast('Administrators cannot book or rent vehicles.', 'error');
        return;
    }
    const v = state.allVehicles.find(item => item.vehicleId === vehicleId);
    if (!v) return;
    document.getElementById('bm-vehicle-id').value = v.vehicleId;
    document.getElementById('bm-category').textContent = v.category.replace('_', ' ');
    document.getElementById('bm-title').textContent = `${v.brand} ${v.vehicleName} (${v.registrationNumber})`;
    document.getElementById('bm-hours').value = state.rentalType === 'day' ? 24 : 6;

    if (state.user) {
        document.getElementById('c-name').value = state.user.fullName || '';
        document.getElementById('c-email').value = state.user.email || '';
        document.getElementById('c-phone').value = state.user.phone || '';
        document.getElementById('c-license').value = state.user.licenseNumber || '';
    }

    const insCheckbox = document.getElementById('bm-insurance');
    const insLabel = document.getElementById('bm-ins-label');
    insCheckbox.disabled = !v.insurable;
    insCheckbox.checked = v.insurable;
    insLabel.style.opacity = v.insurable ? '1' : '0.5';

    document.getElementById('booking-modal').classList.remove('hidden');
    refreshQuote();
}

async function refreshQuote() {
    const vehicleId = document.getElementById('bm-vehicle-id').value;
    const hours = document.getElementById('bm-hours').value || 1;
    const includeInsurance = document.getElementById('bm-insurance').checked;
    const longDiscount = document.getElementById('bm-long-discount').checked;
    document.getElementById('q-notes').innerHTML = `<span class="spinner"></span>Calculating live quote...`;
    try {
        const q = await api(`/api/quote?vehicleId=${vehicleId}&hours=${hours}&includeInsurance=${includeInsurance}&longDiscount=${longDiscount}`);
        document.getElementById('q-base').textContent = `$${Number(q.baseRentalCost).toFixed(2)}`;
        document.getElementById('q-ins').textContent = `$${Number(q.insuranceCost).toFixed(2)}`;
        document.getElementById('q-total').textContent = `$${Number(q.totalCost).toFixed(2)}`;
        document.getElementById('q-notes').textContent = q.pricingNotes;
        document.getElementById('q-ins-details').textContent = q.insurable ? q.insuranceDetails : 'Coverage not required for electric scooters.';
    } catch (err) {
        document.getElementById('q-notes').textContent = err.message;
    }
}

document.getElementById('bm-hours').addEventListener('input', refreshQuote);
document.getElementById('bm-insurance').addEventListener('change', refreshQuote);
document.getElementById('bm-long-discount').addEventListener('change', refreshQuote);
document.querySelectorAll('.preset-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        document.getElementById('bm-hours').value = btn.dataset.hours;
        refreshQuote();
    });
});

document.getElementById('booking-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const btn = document.getElementById('bm-submit');
    setBtnLoading(btn, true, 'Confirming...');
    const payload = {
        vehicleId: Number(document.getElementById('bm-vehicle-id').value),
        rentalHours: Number(document.getElementById('bm-hours').value),
        includeInsurance: document.getElementById('bm-insurance').checked,
        longDiscount: document.getElementById('bm-long-discount').checked,
        fullName: document.getElementById('c-name').value.trim(),
        email: document.getElementById('c-email').value.trim(),
        phone: document.getElementById('c-phone').value.trim(),
        licenseNumber: document.getElementById('c-license').value.trim()
    };
    try {
        const booking = await api('/api/bookings', { method: 'POST', body: JSON.stringify(payload) });
        closeModal('booking-modal');
        showToast(`Booking #${booking.bookingId} confirmed — Total $${Number(booking.costBreakdown.totalCost).toFixed(2)}`, 'success');
        await Promise.all([loadVehicles(), loadMetrics(), loadRecentRentals()]);
    } catch (err) {
        showToast(err.message, 'error');
    } finally {
        setBtnLoading(btn, false);
    }
});

// ADMIN
async function refreshAdmin(btn = null) {
    if (btn) setBtnLoading(btn, true, 'Refreshing...');
    try {
        await loadMetrics();
        const [bookings, vehicles] = await Promise.all([api('/api/bookings'), api('/api/vehicles')]);
        state.bookings = bookings;
        state.allVehicles = vehicles;
        renderBookingsTable();
        renderAdminVehiclesTable();
        renderRecentRentals();
    } catch (err) {
        showToast(err.message, 'error');
    } finally {
        if (btn) setBtnLoading(btn, false);
    }
}

document.getElementById('btn-refresh-admin').addEventListener('click', (e) => refreshAdmin(e.currentTarget));

function renderBookingsTable() {
    const tbody = document.getElementById('bookings-tbody');
    const filter = document.getElementById('booking-status-filter').value;
    const rows = filter === 'ALL' ? state.bookings : state.bookings.filter(b => b.status === filter);
    if (rows.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;color:var(--muted);">No bookings found.</td></tr>`;
        return;
    }
    tbody.innerHTML = rows.map(b => `
        <tr>
            <td>#${b.bookingId}</td>
            <td><strong>${b.customer.fullName}</strong><br><small style="color:var(--muted)">${b.customer.email}</small></td>
            <td>${b.vehicle.brand} ${b.vehicle.vehicleName}<br><small style="color:var(--muted)">${b.vehicle.registrationNumber}</small></td>
            <td>${b.costBreakdown.rentalHours}h</td>
            <td>$${Number(b.costBreakdown.baseRentalCost).toFixed(2)}</td>
            <td>$${Number(b.costBreakdown.insuranceCost).toFixed(2)}</td>
            <td><strong>$${Number(b.costBreakdown.totalCost).toFixed(2)}</strong></td>
            <td><span class="tag-light tag-${b.status}">${b.status}</span></td>
            <td>
                ${b.status === 'ACTIVE' ? `
                    <button class="btn btn-outline btn-sm" onclick="completeBooking(${b.bookingId}, this)">Return</button>
                    <button class="btn btn-danger-outline btn-sm" onclick="cancelBooking(${b.bookingId}, this)">Cancel</button>
                ` : '<span style="color:var(--muted)">—</span>'}
            </td>
        </tr>
    `).join('');
}

function renderAdminVehiclesTable() {
    document.getElementById('admin-vehicles-tbody').innerHTML = state.allVehicles.map(v => `
        <tr>
            <td><img class="admin-thumb" src="${v.imageUrl}" alt="${v.vehicleName}" /></td>
            <td><strong>${v.brand} ${v.vehicleName}</strong></td>
            <td><span class="tag-light">${v.category.replace('_', ' ')}</span></td>
            <td>${v.registrationNumber}</td>
            <td>$${Number(v.pricePerHour).toFixed(2)}</td>
            <td><span class="tag-light tag-${v.availabilityStatus}">${v.availabilityStatus}</span></td>
            <td>
                <button class="btn btn-outline btn-sm" onclick="openEditVehicle(${v.vehicleId})">Edit / Photo</button>
                <button class="btn btn-danger-outline btn-sm" onclick="deleteVehicle(${v.vehicleId}, this)">Delete</button>
            </td>
        </tr>
    `).join('');
}

async function completeBooking(id, btn = null) {
    setBtnLoading(btn, true, '...');
    try {
        await api(`/api/bookings/${id}/complete`, { method: 'POST' });
        showToast(`Booking #${id} completed and vehicle returned.`, 'success');
        await Promise.all([refreshAdmin(), loadVehicles()]);
    } catch (err) {
        showToast(err.message, 'error');
        setBtnLoading(btn, false);
    }
}

async function cancelBooking(id, btn = null) {
    setBtnLoading(btn, true, '...');
    try {
        await api(`/api/bookings/${id}/cancel`, { method: 'POST' });
        showToast(`Booking #${id} cancelled.`, 'success');
        await Promise.all([refreshAdmin(), loadVehicles()]);
    } catch (err) {
        showToast(err.message, 'error');
        setBtnLoading(btn, false);
    }
}

async function deleteVehicle(id, btn = null) {
    setBtnLoading(btn, true, '...');
    try {
        await api(`/api/vehicles/${id}`, { method: 'DELETE' });
        showToast(`Vehicle #${id} deleted.`, 'success');
        await Promise.all([refreshAdmin(), loadVehicles()]);
    } catch (err) {
        showToast(err.message, 'error');
        setBtnLoading(btn, false);
    }
}

// VEHICLE MODAL & IMAGE EDITOR
function setModalImage(url) {
    document.getElementById('vm-image-url').value = url;
    document.getElementById('vm-img-preview').src = url || '/assets/car-sedan.png';
}

document.getElementById('vm-image-url').addEventListener('input', (e) => {
    document.getElementById('vm-img-preview').src = e.target.value.trim() || '/assets/car-sedan.png';
});

document.querySelectorAll('#vm-preset-thumbs img').forEach(img => {
    img.addEventListener('click', () => setModalImage(img.dataset.src));
});

document.getElementById('vm-img-file').addEventListener('change', (e) => {
    const file = e.target.files[0];
    if (!file) return;
    const status = document.getElementById('vm-upload-status');
    status.innerHTML = `<span class="spinner"></span>Uploading image...`;

    const reader = new FileReader();
    reader.onload = async () => {
        try {
            const res = await api('/api/vehicles/upload-image', {
                method: 'POST',
                body: JSON.stringify({ dataUrl: reader.result })
            });
            setModalImage(res.imageUrl);
            status.textContent = 'Image uploaded successfully.';
            showToast('Vehicle image uploaded.', 'success');
        } catch (err) {
            status.textContent = err.message;
            showToast(err.message, 'error');
        }
    };
    reader.readAsDataURL(file);
});

document.getElementById('btn-open-add-vehicle').addEventListener('click', () => {
    document.getElementById('vm-id').value = '';
    document.getElementById('vm-title').textContent = 'Add vehicle';
    document.getElementById('vehicle-form').reset();
    document.getElementById('vm-upload-status').textContent = 'PNG, JPG, or WEBP (max 5 MB)';
    setModalImage('/assets/car-sedan.png');
    toggleSubclassFields('CAR');
    document.getElementById('vehicle-modal').classList.remove('hidden');
});

document.getElementById('vm-category').addEventListener('change', (e) => toggleSubclassFields(e.target.value));

function toggleSubclassFields(cat) {
    document.getElementById('vm-car-fields').classList.toggle('hidden', cat !== 'CAR');
    document.getElementById('vm-bike-fields').classList.toggle('hidden', cat !== 'BIKE');
    document.getElementById('vm-scooter-fields').classList.toggle('hidden', cat !== 'ELECTRIC_SCOOTER');
}

function openEditVehicle(id) {
    const v = state.allVehicles.find(x => x.vehicleId === id);
    if (!v) return;
    document.getElementById('vm-id').value = v.vehicleId;
    document.getElementById('vm-title').textContent = `Edit ${v.brand} ${v.vehicleName}`;
    document.getElementById('vm-category').value = v.category;
    document.getElementById('vm-status').value = v.availabilityStatus;
    document.getElementById('vm-brand').value = v.brand;
    document.getElementById('vm-name').value = v.vehicleName;
    document.getElementById('vm-reg').value = v.registrationNumber;
    document.getElementById('vm-price').value = v.pricePerHour;
    document.getElementById('vm-upload-status').textContent = 'PNG, JPG, or WEBP (max 5 MB)';
    setModalImage(v.imageUrl);
    toggleSubclassFields(v.category);
    if (v.category === 'CAR') {
        document.getElementById('vm-fuel').value = v.fuelType;
        document.getElementById('vm-seats').value = v.seatingCapacity;
        document.getElementById('vm-surcharge').value = v.fuelSurchargePerHour;
    } else if (v.category === 'BIKE') {
        document.getElementById('vm-cc').value = v.engineCC;
        document.getElementById('vm-helmet').checked = !!v.helmetIncluded;
    } else {
        document.getElementById('vm-range').value = v.batteryRangeKm;
        document.getElementById('vm-ev-discount').value = v.evDiscountRate;
    }
    document.getElementById('vehicle-modal').classList.remove('hidden');
}

document.getElementById('vehicle-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const btn = document.getElementById('vm-save-btn');
    setBtnLoading(btn, true, 'Saving...');
    const id = document.getElementById('vm-id').value;
    const category = document.getElementById('vm-category').value;
    const payload = {
        category,
        availabilityStatus: document.getElementById('vm-status').value,
        brand: document.getElementById('vm-brand').value.trim(),
        vehicleName: document.getElementById('vm-name').value.trim(),
        registrationNumber: document.getElementById('vm-reg').value.trim(),
        pricePerHour: Number(document.getElementById('vm-price').value),
        imageUrl: document.getElementById('vm-image-url').value.trim()
    };
    if (category === 'CAR') {
        payload.fuelType = document.getElementById('vm-fuel').value.trim();
        payload.seatingCapacity = Number(document.getElementById('vm-seats').value);
        payload.fuelSurchargePerHour = Number(document.getElementById('vm-surcharge').value);
    } else if (category === 'BIKE') {
        payload.engineCC = Number(document.getElementById('vm-cc').value);
        payload.helmetIncluded = document.getElementById('vm-helmet').checked;
    } else {
        payload.batteryRangeKm = Number(document.getElementById('vm-range').value);
        payload.evDiscountRate = Number(document.getElementById('vm-ev-discount').value);
    }
    try {
        if (id) {
            await api(`/api/vehicles/${id}`, { method: 'PUT', body: JSON.stringify(payload) });
            showToast('Vehicle updated successfully.', 'success');
        } else {
            await api('/api/vehicles', { method: 'POST', body: JSON.stringify(payload) });
            showToast('Vehicle added to fleet.', 'success');
        }
        closeModal('vehicle-modal');
        await Promise.all([refreshAdmin(), loadVehicles()]);
    } catch (err) {
        showToast(err.message, 'error');
    } finally {
        setBtnLoading(btn, false);
    }
});

// MODAL HELPERS & TOASTS
document.querySelectorAll('[data-close]').forEach(el => {
    el.addEventListener('click', () => closeModal(el.dataset.close));
});
function closeModal(id) { document.getElementById(id).classList.add('hidden'); }

function showToast(message, type = 'info') {
    const container = document.getElementById('toast-container');
    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => toast.remove(), 3500);
}

document.getElementById('acc-signout-btn').addEventListener('click', handleLogout);

async function renderAccountProfile() {
    if (!state.user) {
        openAuthView('USER', 'login');
        return;
    }

    const u = state.user;
    const isAdmin = u.role === 'ADMIN';
    const initials = (u.fullName || 'U')
        .split(' ')
        .filter(Boolean)
        .slice(0, 2)
        .map(part => part[0].toUpperCase())
        .join('');

    document.getElementById('acc-avatar').textContent = initials || 'U';
    document.getElementById('acc-name').textContent = u.fullName;
    document.getElementById('acc-role').textContent = u.role;
    document.getElementById('acc-email-sub').textContent = u.email;
    document.getElementById('acc-subtitle').textContent = isAdmin
        ? 'Administrator profile and fleet overview.'
        : 'Customer profile, license details, and rental summary.';

    document.getElementById('acc-detail-name').textContent = u.fullName;
    document.getElementById('acc-detail-email').textContent = u.email;
    document.getElementById('acc-detail-phone').textContent = u.phone || 'Not provided';
    document.getElementById('acc-license-label').textContent = isAdmin ? 'Staff ID' : 'Driver license number';
    document.getElementById('acc-detail-license').textContent = u.licenseNumber || 'N/A';
    document.getElementById('acc-detail-id').textContent = `#${u.userId}`;

    const statsGrid = document.getElementById('acc-stats-grid');
    const actionsEl = document.getElementById('acc-quick-actions');

    if (isAdmin) {
        document.getElementById('acc-summary-title').textContent = 'Fleet overview';
        try {
            const m = await api('/api/metrics');
            statsGrid.innerHTML = `
                <div class="metric-tile"><span>Total Fleet</span><strong>${m.totalVehicles}</strong></div>
                <div class="metric-tile"><span>Active Bookings</span><strong>${m.activeBookings}</strong></div>
                <div class="metric-tile"><span>Revenue</span><strong>$${Number(m.totalRevenue).toFixed(2)}</strong></div>
            `;
        } catch (_) {
            statsGrid.innerHTML = '';
        }
        actionsEl.innerHTML = `
            <button class="btn btn-dark btn-sm" onclick="switchView('admin')">Open Administration</button>
        `;
    } else {
        document.getElementById('acc-summary-title').textContent = 'Rental summary';
        try {
            state.bookings = await api('/api/bookings');
        } catch (_) {}
        const myBookings = state.bookings.filter(b => b.customer.email.toLowerCase() === u.email.toLowerCase());
        const activeCount = myBookings.filter(b => b.status === 'ACTIVE').length;
        const totalSpent = myBookings
            .filter(b => b.status !== 'CANCELLED')
            .reduce((sum, b) => sum + Number(b.costBreakdown.totalCost), 0);

        statsGrid.innerHTML = `
            <div class="metric-tile"><span>Total Rentals</span><strong>${myBookings.length}</strong></div>
            <div class="metric-tile"><span>Active</span><strong>${activeCount}</strong></div>
            <div class="metric-tile"><span>Total Spent</span><strong>$${totalSpent.toFixed(2)}</strong></div>
            <div class="metric-tile"><span>Favourites</span><strong>${state.favourites.length}</strong></div>
        `;
        actionsEl.innerHTML = `
            <button class="btn btn-dark btn-sm" onclick="switchView('customer')">Browse vehicles</button>
            <button class="btn btn-outline btn-sm" onclick="switchView('recents')">Recent rentals</button>
            <button class="btn btn-outline btn-sm" onclick="switchView('favourites')">Favourites</button>
        `;
    }
}

// INIT
renderAuthHeader();
loadMetrics();
loadVehicles();
if (state.user && state.user.role === 'ADMIN') {
    switchView('admin', true);
} else {
    loadRecentRentals();
}
