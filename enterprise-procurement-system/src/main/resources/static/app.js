// ================== helpers ==================
const API = '/api';
let token = sessionStorage.getItem('token');                          // JWT from the login response
let user = JSON.parse(sessionStorage.getItem('user') || 'null');      // the logged-in user
const $ = id => document.getElementById(id);

// escape text so data from the server can never inject HTML
const esc = s => String(s ?? '').replace(/[&<>"']/g,
  c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const money = n => '₹' + Number(n || 0).toLocaleString('en-IN');
const badge = s => `<span class="badge ${s}">${s.replaceAll('_', ' ')}</span>`;
const is = (...roles) => roles.includes(user.role);

// one function for every call to the backend REST API; it adds the login token
async function api(path, method = 'GET', body) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers['Authorization'] = 'Bearer ' + token;
  const res = await fetch(API + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  if (res.status === 401 && token) { logout(); throw new Error('Session expired. Sign in again.'); }
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.message || 'Something went wrong');
  return data;
}

function toast(msg, isError = false) {
  const t = $('toast');
  t.textContent = msg;
  t.className = 'show' + (isError ? ' error' : '');
  setTimeout(() => t.className = '', 2800);
}

// wraps an action so errors show as a toast
const run = fn => async (...args) => { try { await fn(...args); } catch (e) { toast(e.message, true); } };

// ================== login ==================
function fill(email) { $('loginEmail').value = email; $('loginPassword').value = 'pass123'; }

const login = run(async () => {
  const data = await api('/auth/login', 'POST', {
    email: $('loginEmail').value, password: $('loginPassword').value });
  token = data.token;
  user = data.user;
  sessionStorage.setItem('token', token);
  sessionStorage.setItem('user', JSON.stringify(user));
  startApp();
});

function logout() { sessionStorage.clear(); location.reload(); }

function startApp() {
  $('loginView').hidden = true;
  $('appView').hidden = false;
  $('whoami').textContent = `${user.name} (${user.role})`;
  // hide anything this role is not allowed to use
  document.querySelectorAll('[data-roles]').forEach(el => {
    el.hidden = !el.dataset.roles.split(',').includes(user.role);
  });
  loadDashboard(); loadSuppliers(); loadFormOptions(); addItemRow();
}

// ================== tabs ==================
$('tabs').addEventListener('click', e => {
  const tab = e.target.dataset.tab;
  if (!tab) return;
  document.querySelectorAll('#tabs button').forEach(b => b.classList.toggle('active', b === e.target));
  document.querySelectorAll('.tab').forEach(s => s.hidden = s.id !== tab);
  const loaders = { dashboard: loadDashboard, suppliers: loadSuppliers, newPr: loadFormOptions,
    myPr: loadMyPr, approvals: loadApprovals, orders: loadOrders, audit: loadAudit };
  loaders[tab]();
});

// ================== dashboard ==================
const loadDashboard = run(async () => {
  const d = await api('/dashboard');
  const r = d.requisitionCounts, o = d.orderCounts;
  const openOrders = o.CREATED + o.SENT + o.PARTIALLY_RECEIVED;

  $('metrics').innerHTML = [
    ['Total spend', money(d.totalSpend)],
    ['Average order value', money(d.averageOrderValue)],
    ['Pending approval', r.PENDING_APPROVAL],
    ['Approved requisitions', r.APPROVED],
    ['Open purchase orders', openOrders],
    ['Completed orders', o.COMPLETED]
  ].map(([label, value]) => `<div class="metric"><span>${label}</span><strong>${value}</strong></div>`).join('');

  $('insightsBox').innerHTML = '<h3>Insights</h3>' +
    d.insights.map(t => `<div class="insight">${esc(t)}</div>`).join('');

  barChart($('chartDept'), d.spendByDepartment);
  doughnutChart($('chartCat'), d.spendByCategory, true);
  lineChart($('chartMonth'), d.spendByMonth);
  doughnutChart($('reqStatus'), r, false, STATUS_COLORS);
  doughnutChart($('orderStatus'), o, false, STATUS_COLORS);

  $('supPerf').innerHTML =
    '<tr><th>Supplier</th><th>Rating</th><th>Orders</th><th>Completed</th><th>Spend</th></tr>' +
    d.supplierPerformance.map(s => `<tr><td>${esc(s.supplier)}</td><td>${Number(s.rating).toFixed(1)}</td>
      <td>${s.orders}</td><td>${s.completed}</td><td>${money(s.spend)}</td></tr>`).join('');
});

// reports: fetch with the token, then save the file
const download = run(async (path, filename) => {
  const res = await fetch(API + path, { headers: { Authorization: 'Bearer ' + token } });
  if (!res.ok) throw new Error('Download failed');
  const blob = await res.blob();
  const a = document.createElement('a');
  a.href = URL.createObjectURL(blob);
  a.download = filename;
  a.click();
  URL.revokeObjectURL(a.href);
});

// report type comes from the drop-down: purchase-orders, requisitions or suppliers
function downloadReport(kind) {
  const type = $('reportType').value;
  download(`/reports/${type}/${kind}`, `${type}.${kind === 'excel' ? 'xlsx' : 'pdf'}`);
}

// ================== suppliers ==================
const loadSuppliers = run(async () => {
  const q = new URLSearchParams();
  if ($('supSearch').value) q.set('search', $('supSearch').value);
  if ($('supStatus').value) q.set('status', $('supStatus').value);
  const list = await api('/suppliers?' + q);
  const canApprove = is('ADMIN', 'MANAGER');

  $('supplierTable').innerHTML =
    '<tr><th>Name</th><th>Email</th><th>Tax no.</th><th>Rating</th><th>Status</th><th></th></tr>' +
    (list.length ? list.map(s => `<tr>
      <td>${esc(s.name)}</td><td>${esc(s.email)}</td><td>${esc(s.taxNumber)}</td>
      <td>${s.rating.toFixed(1)}</td><td>${badge(s.status)}</td>
      <td>${canApprove ? supplierButtons(s) : ''}</td></tr>`).join('')
      : '<tr><td class="empty" colspan="6">No suppliers found. Register one on the left.</td></tr>');
});

function supplierButtons(s) {
  let h = '';
  if (s.status !== 'APPROVED') h += `<button class="chip ok" onclick="setSupplier(${s.id},'APPROVED')">Approve</button> `;
  if (s.status !== 'BLOCKED')  h += `<button class="chip no" onclick="setSupplier(${s.id},'BLOCKED')">Block</button> `;
  if (s.status === 'APPROVED') h += `<button class="chip" onclick="rateSupplier(${s.id})">Rate</button>`;
  return h;
}

const setSupplier = run(async (id, status) => {
  await api(`/suppliers/${id}/status?value=${status}`, 'PUT');
  toast('Supplier ' + status.toLowerCase());
  loadSuppliers();
});

const rateSupplier = run(async id => {
  const v = prompt('Rate this supplier from 0 to 5:');
  if (v === null) return;
  await api(`/suppliers/${id}/rating?value=${encodeURIComponent(v)}`, 'PUT');
  loadSuppliers();
});

const addSupplier = run(async e => {
  e.preventDefault();
  await api('/suppliers', 'POST', {
    name: $('sName').value, email: $('sEmail').value, phone: $('sPhone').value,
    address: $('sAddress').value, taxNumber: $('sTax').value });
  e.target.reset();
  toast('Supplier registered - waiting for approval');
  loadSuppliers();
});

// ================== new requisition ==================
const loadFormOptions = run(async () => {
  const cats = await api('/categories');
  $('prCategory').innerHTML = cats.map(c => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  const sups = await api('/suppliers?status=APPROVED');
  $('prSupplier').innerHTML = '<option value="">- none -</option>' +
    sups.map(s => `<option value="${s.id}">${esc(s.name)}</option>`).join('');
});

function addItemRow() {
  const div = document.createElement('div');
  div.className = 'item-row';
  div.innerHTML = `<input placeholder="Item name" required>
    <input type="number" min="1" value="1" required>
    <input type="number" min="0.01" step="0.01" placeholder="Unit price" required>
    <button type="button" class="chip" title="Remove item">x</button>`;
  div.querySelector('button').onclick = () => { div.remove(); updateTotal(); };
  div.oninput = updateTotal;
  $('itemRows').appendChild(div);
}

function readItems() {
  return [...document.querySelectorAll('.item-row')].map(r => {
    const [name, qty, price] = r.querySelectorAll('input');
    return { itemName: name.value, quantity: Number(qty.value), unitPrice: Number(price.value) };
  });
}

function updateTotal() {
  const total = readItems().reduce((sum, i) => sum + i.quantity * (i.unitPrice || 0), 0);
  $('prTotal').textContent = money(total);
}

const createPr = run(async e => {
  e.preventDefault();
  await api('/requisitions', 'POST', {
    title: $('prTitle').value,
    description: $('prDesc').value,
    categoryId: Number($('prCategory').value),
    supplierId: $('prSupplier').value ? Number($('prSupplier').value) : null,
    items: readItems()
  });
  e.target.reset();
  $('itemRows').innerHTML = ''; addItemRow(); updateTotal();
  toast('Saved as draft - open My requisitions to submit it');
});

// ================== my requisitions ==================
const loadMyPr = run(async () => {
  const list = await api('/requisitions/mine');
  $('myTable').innerHTML =
    '<tr><th>PR no.</th><th>Title</th><th>Total</th><th>Status</th><th>Level</th><th></th></tr>' +
    (list.length ? list.map(p => `<tr>
      <td>${esc(p.prNumber)}</td><td>${esc(p.title)}</td><td>${money(p.totalAmount)}</td>
      <td>${badge(p.status)}</td>
      <td>${p.steps.length ? p.currentLevel + ' / ' + p.steps.length : '-'}</td>
      <td><button class="chip" onclick="showDetail(${p.id})">View</button>
          ${p.status === 'DRAFT' ? `<button class="chip ok" onclick="submitPr(${p.id})">Submit for approval</button>` : ''}</td>
      </tr>`).join('')
      : '<tr><td class="empty" colspan="6">Nothing here yet. Create one under New requisition.</td></tr>');
});

const submitPr = run(async id => {
  await api(`/requisitions/${id}/submit`, 'POST');
  toast('Submitted for approval');
  loadMyPr();
});

// ================== approvals ==================
const loadApprovals = run(async () => {
  const list = await api('/requisitions/pending');
  $('approvalTable').innerHTML =
    '<tr><th>PR no.</th><th>Title</th><th>Requested by</th><th>Total</th><th>Your level</th><th></th></tr>' +
    (list.length ? list.map(p => `<tr>
      <td>${esc(p.prNumber)}</td><td>${esc(p.title)}</td><td>${esc(p.requester.name)}</td>
      <td>${money(p.totalAmount)}</td><td>${p.currentLevel} / ${p.steps.length}</td>
      <td><button class="chip" onclick="showDetail(${p.id})">View</button>
          <button class="chip ok" onclick="decide(${p.id},'approve')">Approve</button>
          <button class="chip no" onclick="decide(${p.id},'reject')">Reject</button></td></tr>`).join('')
      : '<tr><td class="empty" colspan="6">Nothing is waiting for you.</td></tr>');
});

const decide = run(async (id, action) => {
  const comments = prompt(action === 'approve' ? 'Comment (optional):' : 'Reason for rejection:');
  if (comments === null) return;
  await api(`/requisitions/${id}/${action}?comments=${encodeURIComponent(comments)}`, 'POST');
  toast(action === 'approve' ? 'Approved' : 'Rejected');
  loadApprovals();
});

// ================== purchase orders ==================
const loadOrders = run(async () => {
  // 1. approved requisitions without an order (Finance / Admin only)
  if (is('FINANCE', 'ADMIN')) {
    const ready = await api('/purchase-orders/ready');
    $('readyTable').innerHTML =
      '<tr><th>PR no.</th><th>Title</th><th>Supplier</th><th>Total</th><th></th></tr>' +
      (ready.length ? ready.map(p => `<tr>
        <td>${esc(p.prNumber)}</td><td>${esc(p.title)}</td><td>${esc(p.supplier?.name || '-')}</td>
        <td>${money(p.totalAmount)}</td>
        <td><button class="chip ok" onclick="openPoDialog(${p.id})">Create order</button></td></tr>`).join('')
        : '<tr><td class="empty" colspan="5">No approved requisitions are waiting.</td></tr>');
  }
  // 2. all purchase orders
  const status = $('poStatus').value;
  const list = await api('/purchase-orders' + (status ? '?status=' + status : ''));
  const officer = is('FINANCE', 'ADMIN');
  $('poTable').innerHTML =
    '<tr><th>PO no.</th><th>Supplier</th><th>Total</th><th>Delivery</th><th>Progress</th><th>Status</th><th></th></tr>' +
    (list.length ? list.map(p => `<tr>
      <td>${esc(p.poNumber)}</td><td>${esc(p.supplier.name)}</td><td>${money(p.totalAmount)}</td>
      <td>${esc(p.expectedDelivery)}</td>
      <td><span class="progress"><i style="width:${p.progressPercent}%"></i></span> ${p.progressPercent}%</td>
      <td>${badge(p.status)}</td>
      <td><button class="chip" onclick="showPo(${p.id})">View</button>
        ${officer && p.status === 'CREATED' ? `<button class="chip ok" onclick="poAction(${p.id},'send')">Send</button>` : ''}
        ${officer && (p.status === 'CREATED' || p.status === 'SENT') ? `<button class="chip no" onclick="poAction(${p.id},'cancel')">Cancel</button>` : ''}
      </td></tr>`).join('')
      : '<tr><td class="empty" colspan="7">No purchase orders yet.</td></tr>');
});

let poRequisitionId = null;

const openPoDialog = run(async prId => {
  poRequisitionId = prId;
  const pr = await api('/requisitions/' + prId);
  const sups = await api('/suppliers?status=APPROVED');
  $('poFor').textContent = `${pr.prNumber} - ${pr.title} (${money(pr.totalAmount)})`;
  $('poSupplier').innerHTML = sups.map(s =>
    `<option value="${s.id}" ${pr.supplier && pr.supplier.id === s.id ? 'selected' : ''}>${esc(s.name)}</option>`).join('');
  const d = new Date(); d.setDate(d.getDate() + 14);
  $('poDate').value = d.toISOString().slice(0, 10);
  $('poDialog').showModal();
});

const createPo = run(async () => {
  await api('/purchase-orders', 'POST', {
    requisitionId: poRequisitionId,
    supplierId: Number($('poSupplier').value),
    expectedDelivery: $('poDate').value || null
  });
  $('poDialog').close();
  toast('Purchase order created');
  loadOrders();
});

const poAction = run(async (id, action) => {
  await api(`/purchase-orders/${id}/${action}`, 'POST');
  toast('Order ' + (action === 'send' ? 'sent to supplier' : 'cancelled'));
  loadOrders();
});

const receive = run(async (poId, itemId) => {
  const qty = Number($('rcv' + itemId).value);
  await api(`/purchase-orders/${poId}/receive`, 'POST', { itemId, quantity: qty });
  toast('Goods received');
  loadOrders();
  showPo(poId);
});

const showPo = run(async id => {
  const p = await api('/purchase-orders/' + id);
  const canReceive = is('FINANCE', 'ADMIN') && (p.status === 'SENT' || p.status === 'PARTIALLY_RECEIVED');
  $('detailBody').innerHTML = `
    <h3>${esc(p.poNumber)} ${badge(p.status)}</h3>
    <p class="muted">From ${esc(p.requisition.prNumber)} - ${esc(p.requisition.title)}<br>
      Supplier: ${esc(p.supplier.name)} | Delivery: ${esc(p.expectedDelivery)} | Progress: ${p.progressPercent}%</p>
    <table><tr><th>Item</th><th>Ordered</th><th>Received</th><th>Line total</th>${canReceive ? '<th>Receive</th>' : ''}</tr>
      ${p.items.map(i => `<tr><td>${esc(i.itemName)}</td><td>${i.quantity}</td><td>${i.receivedQuantity}</td>
        <td>${money(i.lineTotal)}</td>
        ${canReceive ? `<td class="recv">${i.pendingQuantity > 0
          ? `<input type="number" id="rcv${i.id}" min="1" max="${i.pendingQuantity}" value="${i.pendingQuantity}">
             <button class="chip ok" onclick="receive(${p.id},${i.id})">OK</button>` : 'Done'}</td>` : ''}</tr>`).join('')}
      <tr><td colspan="3"><strong>Total</strong></td><td><strong>${money(p.totalAmount)}</strong></td></tr></table>`;
  if (!$('detail').open) $('detail').showModal();
});

// ================== audit log ==================
const loadAudit = run(async () => {
  const list = await api('/audit-logs');
  $('auditTable').innerHTML =
    '<tr><th>Time</th><th>User</th><th>Action</th><th>Details</th></tr>' +
    list.map(a => `<tr><td>${esc(a.createdAt.replace('T', ' ').slice(0, 19))}</td><td>${esc(a.performedBy)}</td>
      <td>${esc(a.action)}</td><td>${esc(a.details)}</td></tr>`).join('');
});

// ================== requisition detail popup ==================
const showDetail = run(async id => {
  const p = await api('/requisitions/' + id);
  $('detailBody').innerHTML = `
    <h3>${esc(p.prNumber)} - ${esc(p.title)} ${badge(p.status)}</h3>
    <p class="muted">${esc(p.description || '')}<br>
      ${esc(p.requester.name)}, ${esc(p.department?.name)} | ${esc(p.category?.name)}
      ${p.supplier ? ' | ' + esc(p.supplier.name) : ''}</p>
    <table><tr><th>Item</th><th>Qty</th><th>Price</th><th>Line total</th></tr>
      ${p.items.map(i => `<tr><td>${esc(i.itemName)}</td><td>${i.quantity}</td>
        <td>${money(i.unitPrice)}</td><td>${money(i.lineTotal)}</td></tr>`).join('')}
      <tr><td colspan="3"><strong>Total</strong></td><td><strong>${money(p.totalAmount)}</strong></td></tr></table>
    <h3>Approval trail</h3>
    <ul class="trail">${p.steps.length ? p.steps.map(s => `<li>
      Level ${s.level} - ${s.approverRole} ${badge(s.status)}
      ${s.actedBy ? `<br><span class="muted">${esc(s.actedBy.name)}${s.comments ? ': ' + esc(s.comments) : ''}</span>` : ''}
      </li>`).join('') : '<li class="muted">Not submitted yet.</li>'}</ul>`;
  $('detail').showModal();
});

// stay logged in after a page refresh
if (user && token) startApp();
