const state = {
    tripId: null,
    actorName: localStorage.getItem('settleup_actor') || 'Organizer',
    dashboard: null,
    splitType: 'EQUAL'
};

const els = {
    viewCreate: document.getElementById('view-create'),
    viewJoin: document.getElementById('view-join'),
    viewDashboard: document.getElementById('view-dashboard'),
    btnHome: document.getElementById('btn-home'),
    toast: document.getElementById('toast'),
    expenseDialog: document.getElementById('expense-dialog'),
    expError: document.getElementById('exp-error')
};

function formatInr(paise) {
    const sign = paise < 0 ? '-' : '';
    const abs = Math.abs(paise);
    return `${sign}₹${(abs / 100).toFixed(2)}`;
}

function showToast(msg) {
    els.toast.textContent = msg;
    els.toast.classList.remove('hidden');
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => els.toast.classList.add('hidden'), 2600);
}

async function api(path, options = {}) {
    const res = await fetch(path, {
        headers: { 'Content-Type': 'application/json' },
        ...options
    });
    if (res.status === 204) return null;
    const body = await res.json().catch(() => ({}));
    if (!res.ok) {
        throw new Error(body.message || `Request failed (${res.status})`);
    }
    return body;
}

function showView(name) {
    els.viewCreate.classList.toggle('hidden', name !== 'create');
    els.viewJoin.classList.toggle('hidden', name !== 'join');
    els.viewDashboard.classList.toggle('hidden', name !== 'dashboard');
    els.btnHome.classList.toggle('hidden', name === 'create');
}

function memberName(id) {
    const m = state.dashboard?.members.find(x => x.id === id);
    return m ? m.displayName : id;
}

function renderDashboard(data) {
    state.dashboard = data;
    state.tripId = data.trip.id;
    showView('dashboard');

    document.getElementById('dash-trip-name').textContent = data.trip.name;
    document.getElementById('dash-total-spend').textContent = formatInr(data.totalExpenditurePaise);
    const activeMembers = data.members.filter(m => m.active);
    document.getElementById('dash-member-count').textContent = `${activeMembers.length} Members`;

    // Settlements
    const settlementList = document.getElementById('settlement-list');
    settlementList.innerHTML = '';
    if (data.settlements.length === 0) {
        settlementList.innerHTML = '<p class="muted small">Everyone is settled up!</p>';
    } else {
        data.settlements.forEach(s => {
            const row = document.createElement('div');
            row.className = 'row-item';
            const isPaid = s.status === 'PAID';
            row.innerHTML = `
                <div class="row-main">
                    <span class="row-title">${escapeHtml(memberName(s.fromMemberId))} &rarr; ${escapeHtml(memberName(s.toMemberId))}</span>
                    <span class="row-sub">${formatInr(s.amountPaise)}</span>
                </div>
                ${isPaid
                    ? '<span class="badge badge-pos">PAID</span>'
                    : `<button type="button" class="btn-secondary btn-sm">Mark Paid</button>`}
            `;
            if (!isPaid) {
                row.querySelector('button').addEventListener('click', () => markPaid(s));
            }
            settlementList.appendChild(row);
        });
    }

    // Balances
    const balanceList = document.getElementById('balance-list');
    balanceList.innerHTML = '';
    data.balances.forEach(b => {
        const cls = b.netBalancePaise > 0 ? 'badge-pos' : (b.netBalancePaise < 0 ? 'badge-neg' : 'badge-zero');
        const prefix = b.netBalancePaise > 0 ? '+' : '';
        const row = document.createElement('div');
        row.className = 'row-item';
        row.innerHTML = `
            <div class="row-main">
                <span class="row-title">${escapeHtml(memberName(b.memberId))}</span>
                <span class="row-sub">Paid ${formatInr(b.totalPaidPaise)} &middot; Share ${formatInr(b.totalSharePaise)}</span>
            </div>
            <span class="badge ${cls}">${prefix}${formatInr(b.netBalancePaise)}</span>
        `;
        balanceList.appendChild(row);
    });

    // Expenses
    const expList = document.getElementById('expense-list');
    document.getElementById('expense-count').textContent = `${data.expenses.length} items`;
    expList.innerHTML = '';
    if (data.expenses.length === 0) {
        expList.innerHTML = '<p class="muted small">No expenses yet. Tap + Add Expense to start.</p>';
    } else {
        data.expenses.forEach(e => {
            const payerText = e.payers.map(p => `${memberName(p.memberId)} (${formatInr(p.amountPaise)})`).join(', ');
            const row = document.createElement('div');
            row.className = 'row-item';
            row.innerHTML = `
                <div class="row-main">
                    <span class="row-title">${escapeHtml(e.description)} &middot; ${formatInr(e.totalAmountPaise)}</span>
                    <span class="row-sub">${escapeHtml(e.category)} &middot; ${e.splitType} &middot; Paid by ${escapeHtml(payerText)}</span>
                </div>
                <button type="button" class="btn-ghost btn-sm" title="Delete expense">Delete</button>
            `;
            row.querySelector('button').addEventListener('click', () => deleteExpense(e.id));
            expList.appendChild(row);
        });
    }

    // Activity
    const actList = document.getElementById('activity-list');
    actList.innerHTML = '';
    if (data.activity.length === 0) {
        actList.innerHTML = '<p class="muted small">No activity recorded yet.</p>';
    } else {
        data.activity.slice(0, 8).forEach(a => {
            const row = document.createElement('div');
            row.className = 'row-item';
            row.innerHTML = `
                <div class="row-main">
                    <span class="row-title">${escapeHtml(a.summary)}</span>
                    <span class="row-sub">By ${escapeHtml(a.actor)}</span>
                </div>
            `;
            actList.appendChild(row);
        });
    }
}

async function loadTrip(tripId) {
    const data = await api(`/api/trips/${tripId}`);
    history.replaceState(null, '', `/trip/${tripId}`);
    renderDashboard(data);
}

async function markPaid(s) {
    try {
        const updated = await api(`/api/trips/${state.tripId}/settlements/mark-paid`, {
            method: 'POST',
            body: JSON.stringify({
                fromMemberId: s.fromMemberId,
                toMemberId: s.toMemberId,
                amountPaise: s.amountPaise,
                actor: state.actorName
            })
        });
        renderDashboard(updated);
        showToast('Marked as paid');
    } catch (err) {
        showToast(err.message);
    }
}

async function deleteExpense(expenseId) {
    try {
        const updated = await api(`/api/expenses/${expenseId}?actor=${encodeURIComponent(state.actorName)}`, {
            method: 'DELETE'
        });
        renderDashboard(updated);
        showToast('Expense deleted & recalculated');
    } catch (err) {
        showToast(err.message);
    }
}

function openExpenseModal() {
    const activeMembers = state.dashboard.members.filter(m => m.active);
    const payerSelect = document.getElementById('exp-payer');
    payerSelect.innerHTML = activeMembers.map(m =>
        `<option value="${m.id}">${escapeHtml(m.displayName)}</option>`
    ).join('');

    state.splitType = 'EQUAL';
    document.querySelectorAll('.seg-btn').forEach(b => b.classList.toggle('active', b.dataset.split === 'EQUAL'));
    renderParticipantInputs();
    els.expError.classList.add('hidden');
    document.getElementById('form-add-expense').reset();
    els.expenseDialog.showModal();
}

function renderParticipantInputs() {
    const activeMembers = state.dashboard.members.filter(m => m.active);
    const container = document.getElementById('exp-participants');
    container.innerHTML = '';
    activeMembers.forEach(m => {
        const row = document.createElement('div');
        row.className = 'participant-row';
        const showInput = state.splitType !== 'EQUAL';
        const placeholder = state.splitType === 'PERCENTAGE' ? '%' : '₹';
        row.innerHTML = `
            <label class="participant-check">
                <input type="checkbox" value="${m.id}" checked>
                <span>${escapeHtml(m.displayName)}</span>
            </label>
            <input type="number" step="0.01" min="0" class="split-val ${showInput ? '' : 'hidden'}" placeholder="${placeholder}">
        `;
        container.appendChild(row);
    });
}

document.querySelectorAll('.seg-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        state.splitType = btn.dataset.split;
        document.querySelectorAll('.seg-btn').forEach(b => b.classList.toggle('active', b === btn));
        renderParticipantInputs();
    });
});

document.getElementById('form-create-trip').addEventListener('submit', async (e) => {
    e.preventDefault();
    const name = document.getElementById('create-trip-name').value.trim();
    const creatorName = document.getElementById('create-your-name').value.trim();
    const rawMembers = document.getElementById('create-members').value
        .split(',').map(s => s.trim()).filter(Boolean);

    try {
        state.actorName = creatorName;
        localStorage.setItem('settleup_actor', creatorName);
        const data = await api('/api/trips', {
            method: 'POST',
            body: JSON.stringify({ name, creatorName, initialMemberNames: rawMembers })
        });
        history.pushState(null, '', `/trip/${data.trip.id}`);
        renderDashboard(data);
    } catch (err) {
        showToast(err.message);
    }
});

document.getElementById('form-join-trip').addEventListener('submit', async (e) => {
    e.preventDefault();
    const token = window.location.pathname.split('/join/')[1];
    const displayName = document.getElementById('join-display-name').value.trim();
    try {
        const res = await api(`/api/invites/${token}/join`, {
            method: 'POST',
            body: JSON.stringify({ displayName })
        });
        state.actorName = res.member.displayName;
        localStorage.setItem('settleup_actor', state.actorName);
        await loadTrip(res.tripId);
        showToast(`Joined ${res.tripName}`);
    } catch (err) {
        showToast(err.message);
    }
});

document.getElementById('form-add-member').addEventListener('submit', async (e) => {
    e.preventDefault();
    const input = document.getElementById('new-member-name');
    try {
        const updated = await api(`/api/trips/${state.tripId}/members`, {
            method: 'POST',
            body: JSON.stringify({ displayName: input.value.trim() })
        });
        input.value = '';
        renderDashboard(updated);
        showToast('Member added');
    } catch (err) {
        showToast(err.message);
    }
});

document.getElementById('form-add-expense').addEventListener('submit', async (e) => {
    e.preventDefault();
    const totalPaise = Math.round(parseFloat(document.getElementById('exp-amount').value) * 100);
    const description = document.getElementById('exp-desc').value.trim();
    const category = document.getElementById('exp-category').value;
    const payerId = document.getElementById('exp-payer').value;

    const participantIds = [];
    const splitInputs = [];
    document.querySelectorAll('#exp-participants .participant-row').forEach(row => {
        const cb = row.querySelector('input[type="checkbox"]');
        if (cb.checked) {
            participantIds.push(cb.value);
            if (state.splitType !== 'EQUAL') {
                const raw = parseFloat(row.querySelector('.split-val').value || '0');
                splitInputs.push(Math.round(raw * 100));
            }
        }
    });

    try {
        const updated = await api(`/api/trips/${state.tripId}/expenses`, {
            method: 'POST',
            body: JSON.stringify({
                description,
                category,
                totalAmountPaise: totalPaise,
                splitType: state.splitType,
                payers: [{ memberId: payerId, amountPaise: totalPaise }],
                participantIds,
                splitInputs,
                actor: state.actorName
            })
        });
        els.expenseDialog.close();
        renderDashboard(updated);
        showToast('Expense added');
    } catch (err) {
        els.expError.textContent = err.message;
        els.expError.classList.remove('hidden');
    }
});

document.getElementById('btn-open-expense').addEventListener('click', openExpenseModal);
document.getElementById('btn-close-expense').addEventListener('click', () => els.expenseDialog.close());
document.getElementById('btn-home').addEventListener('click', () => {
    history.pushState(null, '', '/');
    showView('create');
});

document.getElementById('btn-copy-invite').addEventListener('click', async () => {
    const token = state.dashboard?.trip?.activeInviteToken;
    if (!token) return;
    const url = `${window.location.origin}/join/${token}`;
    await navigator.clipboard?.writeText(url).catch(() => {});
    showToast('Invite link copied!');
});

function escapeHtml(str) {
    return String(str).replace(/[&<>"']/g, c => ({
        '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
}

(async function init() {
    const path = window.location.pathname;
    if (path.startsWith('/join/')) {
        showView('join');
    } else if (path.startsWith('/trip/')) {
        const tripId = path.split('/trip/')[1];
        try {
            await loadTrip(tripId);
        } catch {
            showView('create');
        }
    } else {
        showView('create');
    }
})();
