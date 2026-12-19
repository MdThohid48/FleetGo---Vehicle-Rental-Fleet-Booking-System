window.App = (() => {
    const state = {
        token: localStorage.getItem('auto_ultimate_token') || '',
        user: JSON.parse(localStorage.getItem('auto_ultimate_user') || 'null'),
        favourites: JSON.parse(localStorage.getItem('auto_ultimate_favs') || '[]'),
        vehicles: [],
        onBookingSuccess: null
    };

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

    async function api(url, options = {}) {
        const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
        if (state.token) headers['Authorization'] = `Bearer ${state.token}`;
        const res = await fetch(url, { ...options, headers });
        const data = await res.json();
        if (!res.ok) {
            const err = new Error(data.error || `Request failed (${res.status})`);
            err.status = res.status;
            throw err;
        }
        return data;
    }

    function showToast(message, type = 'info') {
        let container = document.getElementById('toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'toast-container';
            container.className = 'toast-container';
            document.body.appendChild(container);
        }
        const toast = document.createElement('div');
        toast.className = `toast ${type}`;
        toast.textContent = message;
        container.appendChild(toast);
        setTimeout(() => toast.remove(), 3500);
    }

    function getFavStorageKey() {
        return state.user ? `fleet_go_favs_${state.user.email.toLowerCase()}` : null;
    }

    function loadUserFavourites() {
        const key = getFavStorageKey();
        if (!key || (state.user && state.user.role === 'ADMIN')) {
            state.favourites = [];
            return;
        }
        state.favourites = JSON.parse(localStorage.getItem(key) || '[]');
    }

    async function verifySession() {
        if (!state.token) {
            state.user = null;
            localStorage.removeItem('auto_ultimate_user');
            loadUserFavourites();
            return null;
        }
        try {
            const res = await api('/api/auth/me');
            state.user = res.user;
            localStorage.setItem('auto_ultimate_user', JSON.stringify(state.user));
            loadUserFavourites();
            return state.user;
        } catch (_) {
            state.token = '';
            state.user = null;
            localStorage.removeItem('auto_ultimate_token');
            localStorage.removeItem('auto_ultimate_user');
            loadUserFavourites();
            return null;
        }
    }

    async function logout() {
        try {
            await api('/api/auth/logout', { method: 'POST' });
        } catch (_) {}
        state.token = '';
        state.user = null;
        localStorage.removeItem('auto_ultimate_token');
        localStorage.removeItem('auto_ultimate_user');
        window.location.href = '/index.html';
    }

    function initShell(activeKey, options = {}) {
        const isAdmin = state.user && state.user.role === 'ADMIN';
        const isUser = state.user && state.user.role === 'USER';
        const hideSidebar = !!options.hideSidebar || activeKey === 'login' || activeKey === 'admin-login';

        const headerEl = document.getElementById('app-header');
        if (headerEl) {
            headerEl.innerHTML = `
                ${!hideSidebar ? `<button type="button" class="icon-btn nav-toggle-btn" id="btn-sidebar-toggle" aria-label="Toggle navigation" title="Toggle navigation">☰</button>` : ''}
                <a href="${isAdmin ? '/admin.html' : '/index.html'}" class="brand-lockup">
                    <div class="brand-mark" aria-hidden="true">
                        <svg viewBox="0 0 28 28" width="24" height="24" fill="none">
                            <rect x="2" y="2" width="24" height="24" rx="7" stroke="#111318" stroke-width="2.4"/>
                            <path d="M8 20L20 8" stroke="#111318" stroke-width="2.4" stroke-linecap="round"/>
                            <path d="M8 12C8 9.8 9.8 8 12 8" stroke="#111318" stroke-width="2" stroke-linecap="round"/>
                        </svg>
                    </div>
                    <span class="brand-text">FLEET<br>GO</span>
                </a>
                <div class="header-meta">
                    <span class="meta-item">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>
                        <span id="live-clock">--:-- --</span>
                    </span>
                    <span class="meta-item">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M21 10c0 6-9 12-9 12S3 16 3 10a9 9 0 0 1 18 0Z"/><circle cx="12" cy="10" r="3"/></svg>
                        <span>Bengaluru, IN</span>
                    </span>
                </div>
                <div class="header-actions">
                    ${state.user ? `
                        <span class="user-pill">
                            <span>${state.user.fullName}</span>
                            <span class="role-chip">${state.user.role}</span>
                        </span>
                        <button class="btn btn-outline btn-sm" id="btn-global-logout">Sign out</button>
                    ` : `
                        <a href="/login.html" class="btn btn-outline btn-sm" style="text-decoration:none;">Sign in</a>
                        <a href="/login.html?mode=register" class="btn btn-dark btn-sm" style="text-decoration:none;">Create account</a>
                    `}
                </div>
            `;
            const logoutBtn = document.getElementById('btn-global-logout');
            if (logoutBtn) logoutBtn.addEventListener('click', logout);
        }

        const sidebarEl = document.getElementById('app-sidebar');
        if (sidebarEl) {
            if (hideSidebar) {
                sidebarEl.classList.add('hidden');
            } else {
                sidebarEl.classList.remove('hidden');
            }
            const userLinks = `
                <a href="/index.html" class="side-item ${activeKey === 'home' ? 'active' : ''}">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5.5v-6.5h-5V21H4a1 1 0 0 1-1-1v-9.5Z"/></svg>
                    <span>Home</span>
                </a>
                <a href="/vehicles.html" class="side-item ${activeKey === 'vehicles' ? 'active' : ''}">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M5 17h14M6 12l2-5h8l2 5m-13 0h14a1 1 0 0 1 1 1v4H4v-4a1 1 0 0 1 1-1Z"/><circle cx="7.5" cy="17.5" r="1.5"/><circle cx="16.5" cy="17.5" r="1.5"/></svg>
                    <span>Vehicles</span>
                </a>
                ${isUser ? `
                    <a href="/rental-history.html" class="side-item ${activeKey === 'history' ? 'active' : ''}">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></svg>
                        <span>Rental History</span>
                    </a>
                ` : ''}
                <a href="/favourites.html" class="side-item ${activeKey === 'favourites' ? 'active' : ''}">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><path d="M12 20.5s-7.5-4.7-9.2-9.2C1.7 8 3.6 5 6.8 5c2 0 3.5 1.1 5.2 3 1.7-1.9 3.2-3 5.2-3 3.2 0 5.1 3 4 6.3-1.7 4.5-9.2 9.2-9.2 9.2Z"/></svg>
                    <span>Favourites</span>
                    <span class="nav-count" id="fav-count">${state.favourites.length}</span>
                </a>
            `;

            const adminLinks = `
                <a href="/admin.html" class="side-item ${activeKey === 'admin' ? 'active' : ''}">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 10h18M9 4v16"/></svg>
                    <span>Administration</span>
                </a>
            `;

            const guestAdminLink = !state.user ? `
                <a href="/login.html?role=ADMIN" class="side-item ${activeKey === 'admin-login' ? 'active' : ''}">
                    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 10h18M9 4v16"/></svg>
                    <span>Admin Portal</span>
                </a>
            ` : '';

            const accountHref = state.user ? '/account.html' : '/login.html';
            const accountLabel = isAdmin ? 'Admin Account' : (isUser ? 'My Account' : 'Sign in');

            sidebarEl.innerHTML = `
                <nav class="side-nav" aria-label="Sidebar Navigation">
                    ${isAdmin ? adminLinks : userLinks + guestAdminLink}
                </nav>
                <div class="side-divider"></div>
                <nav class="side-nav">
                    <a href="${accountHref}" class="side-item ${activeKey === 'account' || activeKey === 'login' ? 'active' : ''}">
                        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"><circle cx="12" cy="8" r="4"/><path d="M4 20a8 8 0 0 1 16 0"/></svg>
                        <span>${accountLabel}</span>
                    </a>
                </nav>
                <div class="side-footer-meta">
                    <p class="side-caption">&copy; 2026 Fleet Go</p>
                </div>
            `;

            const toggleBtn = document.getElementById('btn-sidebar-toggle');
            if (toggleBtn) {
                toggleBtn.addEventListener('click', () => {
                    sidebarEl.classList.toggle('sidebar-collapsed');
                });
            }
            if (window.innerWidth <= 980) {
                sidebarEl.classList.add('sidebar-collapsed');
            }
        }

        const clock = document.getElementById('live-clock');
        if (clock) {
            const tick = () => {
                clock.textContent = new Date().toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit' }) + ' (IST)';
            };
            tick();
            setInterval(tick, 30000);
        }

        const workspace = document.querySelector('.workspace');
        if (workspace && !document.getElementById('app-footer')) {
            const footer = document.createElement('footer');
            footer.id = 'app-footer';
            footer.className = 'app-footer';
            footer.innerHTML = `
                <span>&copy; 2026 Fleet Go Mobility. All rights reserved.</span>
                <div class="footer-links">
                    ${isAdmin ? `
                        <a href="/admin.html">Administration</a>
                        <a href="/account.html">Admin Account</a>
                    ` : `
                        <a href="/index.html">Home</a>
                        <a href="/vehicles.html">Vehicles</a>
                        ${isUser ? `<a href="/rental-history.html">Rental History</a>` : ''}
                        <a href="/favourites.html">Favourites</a>
                    `}
                </div>
            `;
            workspace.appendChild(footer);
        }

        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') {
                document.querySelectorAll('.modal:not(.hidden)').forEach(m => m.classList.add('hidden'));
            }
        });

        document.querySelectorAll('[data-back]').forEach(btn => {
            btn.addEventListener('click', () => {
                if (window.history.length > 1 && document.referrer && document.referrer.startsWith(window.location.origin)) {
                    window.history.back();
                } else {
                    window.location.href = isAdmin ? '/admin.html' : '/index.html';
                }
            });
        });
    }

    function formatSpecs(v) {
        if (v.category === 'CAR') return `${v.fuelType} · ${v.seatingCapacity} seats · +$${Number(v.fuelSurchargePerHour).toFixed(2)}/hr fuel`;
        if (v.category === 'BIKE') return `${v.engineCC}cc · Helmet: ${v.helmetIncluded ? 'Included' : 'Optional'}`;
        if (v.category === 'THREE_WHEELER') return `${v.fuelType} · ${v.passengerCapacity} passengers`;
        return `${v.batteryRangeKm} km range · ${Math.round(v.evDiscountRate * 100)}% eco savings`;
    }

    function getWheelerGroup(v) {
        if (v.category === 'CAR') return '4';
        if (v.category === 'THREE_WHEELER') return '3';
        return '2';
    }

    function getRating(id) {
        const ratings = ['4.9', '4.7', '4.8', '4.6', '5.0', '4.8', '4.7', '4.9', '4.6', '4.8'];
        const counts = [142, 88, 310, 64, 215, 193, 77, 128, 94, 53];
        return { score: ratings[id % ratings.length], count: counts[id % counts.length] };
    }

    function isFav(id) {
        if (!state.user || state.user.role !== 'USER') return false;
        return state.favourites.includes(id);
    }

    function toggleFav(e, id, onUpdate) {
        e.stopPropagation();
        if (!state.user) {
            showToast('Please sign in to save vehicles to your favourites.', 'info');
            const ret = encodeURIComponent(window.location.pathname + window.location.search);
            setTimeout(() => { window.location.href = `/login.html?redirect=${ret}`; }, 400);
            return;
        }
        if (state.user.role === 'ADMIN') {
            showToast('Administrators cannot save customer favourites.', 'error');
            return;
        }
        const key = getFavStorageKey();
        state.favourites = isFav(id) ? state.favourites.filter(x => x !== id) : [...state.favourites, id];
        if (key) localStorage.setItem(key, JSON.stringify(state.favourites));
        const badge = document.getElementById('fav-count');
        if (badge) badge.textContent = state.favourites.length;
        if (onUpdate) onUpdate();
    }

    function buildVehicleCard(v, rentalType = 'any') {
        const r = getRating(v.vehicleId);
        const isAvail = v.availabilityStatus === 'AVAILABLE';
        const favActive = isFav(v.vehicleId);
        const dist = 90 + (v.vehicleId * 37) % 260;
        const mins = Math.max(2, Math.round(dist / 35));
        const priceAmount = rentalType === 'day'
            ? (v.pricePerHour * 24 * 0.9).toFixed(2)
            : Number(v.pricePerHour).toFixed(2);
        const priceUnit = rentalType === 'day' ? '/ day' : '/ hour';

        return `
            <article class="vehicle-card" onclick="${isAvail ? `App.openBookingModal(${v.vehicleId})` : ''}">
                <div class="vc-top">
                    <div class="vc-meta">
                        <span>${dist}m (${mins} min)</span>
                        <span class="rating-pill"><span class="star">★</span> ${r.score} <em>(${r.count})</em></span>
                    </div>
                    <button class="fav-btn ${favActive ? 'active' : ''}" onclick="App.handleFavClick(event, ${v.vehicleId})" aria-label="Save to favourites">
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
                        <strong>$${priceAmount}</strong><span> ${priceUnit}</span>
                    </div>
                </div>
                <div class="vc-status-row">
                    <span class="tag-light tag-${v.availabilityStatus}">${v.availabilityStatus}</span>
                    <button class="btn ${isAvail ? 'btn-dark' : 'btn-outline'} btn-sm" ${isAvail ? '' : 'disabled'} onclick="event.stopPropagation();App.openBookingModal(${v.vehicleId})">
                        ${isAvail ? 'Book now' : 'Unavailable'}
                    </button>
                </div>
            </article>
        `;
    }

    function ensureBookingModal() {
        if (document.getElementById('booking-modal')) return;
        const modal = document.createElement('div');
        modal.id = 'booking-modal';
        modal.className = 'modal hidden';
        modal.setAttribute('role', 'dialog');
        modal.setAttribute('aria-modal', 'true');
        modal.innerHTML = `
            <div class="modal-backdrop" id="bm-backdrop"></div>
            <div class="modal-card">
                <div class="modal-header">
                    <div>
                        <span class="tag-light" id="bm-category">CAR</span>
                        <h3 id="bm-title">Book vehicle</h3>
                    </div>
                    <button class="icon-btn" id="bm-close">&times;</button>
                </div>
                <form id="booking-form" class="modal-body">
                    <input type="hidden" id="bm-vehicle-id" />
                    <div class="form-group">
                        <label for="bm-hours">Rental duration (hours)</label>
                        <div class="hours-row">
                            <input type="number" id="bm-hours" min="1" max="720" value="6" required />
                            <div class="preset-btns">
                                <button type="button" class="preset-btn" data-hours="4">4h</button>
                                <button type="button" class="preset-btn" data-hours="8">8h</button>
                                <button type="button" class="preset-btn" data-hours="24">24h</button>
                                <button type="button" class="preset-btn" data-hours="48">48h</button>
                                <button type="button" class="preset-btn" data-hours="72">72h</button>
                            </div>
                        </div>
                    </div>
                    <div class="toggle-row">
                        <label class="check-item" id="bm-ins-label">
                            <input type="checkbox" id="bm-insurance" checked />
                            <span>Include protection coverage</span>
                        </label>
                        <label class="check-item">
                            <input type="checkbox" id="bm-long-discount" checked />
                            <span>Apply 24h+ 10% savings</span>
                        </label>
                    </div>
                    <div class="quote-box">
                        <div class="q-line"><span>Base rental charge</span><strong id="q-base">$0.00</strong></div>
                        <div class="q-line"><span>Protection coverage</span><strong id="q-ins">$0.00</strong></div>
                        <p class="q-meta" id="q-notes">Calculating...</p>
                        <p class="q-meta" id="q-ins-details"></p>
                        <div class="q-total"><span>Total payable</span><strong id="q-total">$0.00</strong></div>
                    </div>
                    <div class="modal-footer">
                        <button type="button" class="btn btn-outline" id="bm-cancel">Cancel</button>
                        <button type="submit" class="btn btn-dark" id="bm-submit">Confirm booking</button>
                    </div>
                </form>
            </div>
        `;
        document.body.appendChild(modal);

        const close = () => modal.classList.add('hidden');
        document.getElementById('bm-backdrop').addEventListener('click', close);
        document.getElementById('bm-close').addEventListener('click', close);
        document.getElementById('bm-cancel').addEventListener('click', close);
        document.getElementById('bm-hours').addEventListener('input', refreshQuote);
        document.getElementById('bm-insurance').addEventListener('change', refreshQuote);
        document.getElementById('bm-long-discount').addEventListener('change', refreshQuote);
        modal.querySelectorAll('.preset-btn').forEach(btn => {
            btn.addEventListener('click', () => {
                document.getElementById('bm-hours').value = btn.dataset.hours;
                refreshQuote();
            });
        });

        document.getElementById('booking-form').addEventListener('submit', async (e) => {
            e.preventDefault();
            const btn = document.getElementById('bm-submit');
            setBtnLoading(btn, true, 'Confirming...');
            try {
                const booking = await api('/api/bookings', {
                    method: 'POST',
                    body: JSON.stringify({
                        vehicleId: Number(document.getElementById('bm-vehicle-id').value),
                        rentalHours: Number(document.getElementById('bm-hours').value),
                        includeInsurance: document.getElementById('bm-insurance').checked,
                        longDiscount: document.getElementById('bm-long-discount').checked
                    })
                });
                close();
                showToast(`Booking #${booking.bookingId} confirmed — Total $${Number(booking.costBreakdown.totalCost).toFixed(2)}`, 'success');
                if (typeof state.onBookingSuccess === 'function') {
                    await state.onBookingSuccess(booking);
                }
            } catch (err) {
                showToast(err.message, 'error');
            } finally {
                setBtnLoading(btn, false);
            }
        });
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

    function openBookingModal(vehicleId) {
        if (!state.user) {
            showToast('Please sign in to book a vehicle.', 'info');
            const ret = encodeURIComponent(window.location.pathname + window.location.search);
            setTimeout(() => { window.location.href = `/login.html?redirect=${ret}`; }, 400);
            return;
        }
        if (state.user.role === 'ADMIN') {
            showToast('Administrators manage the fleet and cannot make bookings.', 'error');
            return;
        }
        const v = state.vehicles.find(item => item.vehicleId === vehicleId);
        if (!v) return;
        ensureBookingModal();
        document.getElementById('bm-vehicle-id').value = v.vehicleId;
        document.getElementById('bm-category').textContent = v.category.replace('_', ' ');
        document.getElementById('bm-title').textContent = `${v.brand} ${v.vehicleName} (${v.registrationNumber})`;
        document.getElementById('bm-hours').value = 6;
        const insCheckbox = document.getElementById('bm-insurance');
        const insLabel = document.getElementById('bm-ins-label');
        insCheckbox.disabled = !v.insurable;
        insCheckbox.checked = v.insurable;
        insLabel.style.opacity = v.insurable ? '1' : '0.5';
        document.getElementById('booking-modal').classList.remove('hidden');
        refreshQuote();
    }

    let favCallback = null;
    function setFavCallback(fn) { favCallback = fn; }
    function handleFavClick(e, id) { toggleFav(e, id, favCallback); }

    function openReceiptModal(b) {
        let modal = document.getElementById('receipt-modal');
        if (!modal) {
            modal = document.createElement('div');
            modal.id = 'receipt-modal';
            modal.className = 'modal hidden';
            modal.setAttribute('role', 'dialog');
            modal.setAttribute('aria-modal', 'true');
            modal.innerHTML = `
                <div class="modal-backdrop" id="rc-backdrop"></div>
                <div class="modal-card" style="max-width:500px;">
                    <div class="modal-header">
                        <h3>Rental Receipt</h3>
                        <button class="icon-btn" id="rc-close">&times;</button>
                    </div>
                    <div class="modal-body" id="rc-body"></div>
                    <div class="modal-footer no-print">
                        <button type="button" class="btn btn-outline" id="rc-done">Close</button>
                        <button type="button" class="btn btn-dark" id="rc-print">Print Receipt</button>
                    </div>
                </div>
            `;
            document.body.appendChild(modal);
            const close = () => modal.classList.add('hidden');
            document.getElementById('rc-backdrop').addEventListener('click', close);
            document.getElementById('rc-close').addEventListener('click', close);
            document.getElementById('rc-done').addEventListener('click', close);
            document.getElementById('rc-print').addEventListener('click', () => window.print());
        }

        document.getElementById('rc-body').innerHTML = `
            <div class="receipt-header">
                <div>
                    <strong style="font-size:1.05rem;">FLEET GO</strong>
                    <p class="muted" style="font-size:0.78rem;">Booking #${b.bookingId} · ${b.createdAt || 'Confirmed'}</p>
                </div>
                <span class="tag-light tag-${b.status}">${b.status}</span>
            </div>
            <div class="receipt-rows">
                <div class="receipt-row"><span>Customer</span><strong>${b.customer.fullName}</strong></div>
                <div class="receipt-row"><span>Email</span><strong>${b.customer.email}</strong></div>
                <div class="receipt-row"><span>Vehicle</span><strong>${b.vehicle.brand} ${b.vehicle.vehicleName}</strong></div>
                <div class="receipt-row"><span>Registration Plate</span><strong>${b.vehicle.registrationNumber}</strong></div>
                <div class="receipt-row"><span>Duration</span><strong>${b.costBreakdown.rentalHours} hours</strong></div>
            </div>
            <div class="quote-box">
                <div class="q-line"><span>Base rental charge</span><strong>$${Number(b.costBreakdown.baseRentalCost).toFixed(2)}</strong></div>
                <div class="q-line"><span>Protection coverage</span><strong>$${Number(b.costBreakdown.insuranceCost).toFixed(2)}</strong></div>
                <p class="q-meta">${b.costBreakdown.pricingNotes || ''}</p>
                <div class="q-total"><span>Total amount</span><strong>$${Number(b.costBreakdown.totalCost).toFixed(2)}</strong></div>
            </div>
        `;
        modal.classList.remove('hidden');
    }

    function confirmAction(title, message, confirmLabel = 'Confirm') {
        return new Promise((resolve) => {
            let modal = document.getElementById('confirm-modal');
            if (!modal) {
                modal = document.createElement('div');
                modal.id = 'confirm-modal';
                modal.className = 'modal hidden';
                modal.setAttribute('role', 'dialog');
                modal.setAttribute('aria-modal', 'true');
                modal.innerHTML = `
                    <div class="modal-backdrop" id="cf-backdrop"></div>
                    <div class="modal-card" style="max-width:420px;">
                        <div class="modal-header">
                            <h3 id="cf-title">Confirm</h3>
                            <button class="icon-btn" id="cf-close">&times;</button>
                        </div>
                        <div class="modal-body">
                            <p id="cf-msg" class="muted"></p>
                            <div class="modal-footer">
                                <button type="button" class="btn btn-outline" id="cf-cancel">Cancel</button>
                                <button type="button" class="btn btn-dark" id="cf-ok">Confirm</button>
                            </div>
                        </div>
                    </div>
                `;
                document.body.appendChild(modal);
            }
            document.getElementById('cf-title').textContent = title;
            document.getElementById('cf-msg').textContent = message;
            const okBtn = document.getElementById('cf-ok');
            okBtn.textContent = confirmLabel;

            const cleanup = (val) => {
                modal.classList.add('hidden');
                okBtn.onclick = null;
                document.getElementById('cf-cancel').onclick = null;
                document.getElementById('cf-close').onclick = null;
                document.getElementById('cf-backdrop').onclick = null;
                resolve(val);
            };
            okBtn.onclick = () => cleanup(true);
            document.getElementById('cf-cancel').onclick = () => cleanup(false);
            document.getElementById('cf-close').onclick = () => cleanup(false);
            document.getElementById('cf-backdrop').onclick = () => cleanup(false);
            modal.classList.remove('hidden');
        });
    }

    return {
        state,
        api,
        setBtnLoading,
        showToast,
        verifySession,
        logout,
        initShell,
        formatSpecs,
        getWheelerGroup,
        buildVehicleCard,
        openBookingModal,
        openReceiptModal,
        confirmAction,
        handleFavClick,
        setFavCallback
    };
})();
