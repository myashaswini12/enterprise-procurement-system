// ================== tiny chart library (SVG, no internet or plug-in needed) ==================
// Three chart types: barChart, lineChart, doughnutChart.
// Hover over a bar, point or slice to see its exact value.

const COLORS = ['#0b6e6e', '#3b82f6', '#f59e0b', '#8b5cf6', '#ef4444', '#10b981', '#64748b'];
const STATUS_COLORS = {
  DRAFT: '#94a3b8', PENDING_APPROVAL: '#f59e0b', APPROVED: '#16794c', REJECTED: '#b42318',
  CREATED: '#94a3b8', SENT: '#3b82f6', PARTIALLY_RECEIVED: '#8b5cf6', COMPLETED: '#16794c', CANCELLED: '#b42318'
};

// 53000 -> ₹53K, 250000 -> ₹2.5L
function short(n) {
  n = Number(n);
  if (n >= 10000000) return '₹' + (n / 10000000).toFixed(1).replace('.0', '') + 'Cr';
  if (n >= 100000) return '₹' + (n / 100000).toFixed(1).replace('.0', '') + 'L';
  if (n >= 1000) return '₹' + (n / 1000).toFixed(1).replace('.0', '') + 'K';
  return '₹' + Math.round(n);
}

// rounds the top of the y axis up to a tidy number (e.g. 53000 -> 60000)
function niceMax(v) {
  if (v <= 0) return 1;
  const mag = Math.pow(10, Math.floor(Math.log10(v)));
  return Math.ceil(v / mag) * mag;
}

const cut = (text, n = 10) => text.length > n ? text.slice(0, n - 1) + '…' : text;
const toEntries = obj => Object.entries(obj).map(([k, v]) => [k, Number(v)]);

// shared grid + y axis labels for bar and line charts
function axes(W, H, L, R, T, B, max) {
  let svg = '';
  for (let i = 0; i <= 4; i++) {
    const y = T + (H - T - B) * (1 - i / 4);
    svg += `<line x1="${L}" x2="${W - R}" y1="${y}" y2="${y}" class="grid"/>
            <text x="${L - 6}" y="${y + 4}" text-anchor="end" class="axis">${short(max / 4 * i)}</text>`;
  }
  return svg;
}

// ---------- vertical bar chart ----------
function barChart(el, data) {
  const entries = toEntries(data);
  if (!entries.length) { el.innerHTML = '<p class="muted">No purchase orders yet.</p>'; return; }

  const W = 400, H = 240, L = 48, R = 10, T = 16, B = 44;
  const max = niceMax(Math.max(...entries.map(e => e[1])));
  const plotH = H - T - B, slot = (W - L - R) / entries.length, barW = Math.min(50, slot * 0.6);

  let svg = `<svg viewBox="0 0 ${W} ${H}" class="chart" role="img">` + axes(W, H, L, R, T, B, max);
  entries.forEach(([label, value], i) => {
    const h = plotH * value / max, x = L + slot * i + (slot - barW) / 2, y = T + plotH - h;
    svg += `<rect x="${x}" y="${y}" width="${barW}" height="${h}" rx="3" fill="${COLORS[i % COLORS.length]}">
              <title>${esc(label)}: ${money(value)}</title></rect>
            <text x="${x + barW / 2}" y="${y - 4}" text-anchor="middle" class="val">${short(value)}</text>
            <text x="${x + barW / 2}" y="${H - B + 16}" text-anchor="middle" class="axis">${esc(cut(label))}</text>`;
  });
  el.innerHTML = svg + '</svg>';
}

// ---------- line chart (trend over time) ----------
function lineChart(el, data) {
  const entries = toEntries(data);
  if (!entries.length) { el.innerHTML = '<p class="muted">No purchase orders yet.</p>'; return; }

  const W = 400, H = 240, L = 48, R = 12, T = 16, B = 44;
  const max = niceMax(Math.max(...entries.map(e => e[1])));
  const plotH = H - T - B, plotW = W - L - R;
  const pad = 30;   // keeps the first and last point away from the edges
  const xOf = i => entries.length === 1 ? L + plotW / 2 : L + pad + (plotW - 2 * pad) * i / (entries.length - 1);
  const yOf = v => T + plotH - plotH * v / max;

  const line = entries.map(([, v], i) => `${xOf(i)},${yOf(v)}`).join(' ');
  const area = `${xOf(0)},${T + plotH} ${line} ${xOf(entries.length - 1)},${T + plotH}`;

  let svg = `<svg viewBox="0 0 ${W} ${H}" class="chart" role="img">` + axes(W, H, L, R, T, B, max)
    + `<polygon points="${area}" fill="#0b6e6e" opacity="0.12"/>
       <polyline points="${line}" fill="none" stroke="#0b6e6e" stroke-width="2.5" stroke-linejoin="round"/>`;
  entries.forEach(([label, value], i) => {
    svg += `<circle cx="${xOf(i)}" cy="${yOf(value)}" r="5" fill="#0b6e6e"><title>${esc(label)}: ${money(value)}</title></circle>
            <text x="${xOf(i)}" y="${yOf(value) - 10}" text-anchor="middle" class="val">${short(value)}</text>
            <text x="${xOf(i)}" y="${H - B + 16}" text-anchor="middle" class="axis">${esc(label)}</text>`;
  });
  el.innerHTML = svg + '</svg>';
}

// ---------- doughnut chart (share of a total) ----------
// asMoney = true for rupee values, false for plain counts
function doughnutChart(el, data, asMoney = false, colorMap = null) {
  const entries = toEntries(data).filter(e => e[1] > 0);
  const total = entries.reduce((sum, e) => sum + e[1], 0);
  if (!total) { el.innerHTML = '<p class="muted">No data yet.</p>'; return; }

  const fmt = v => asMoney ? money(v) : v;
  const colorOf = (key, i) => (colorMap && colorMap[key]) || COLORS[i % COLORS.length];
  const r = 60, circumference = 2 * Math.PI * r;
  let offset = 0;

  // each slice is one circle outline, drawn only for its share of the full circle
  let svg = '<svg viewBox="0 0 160 160" class="donut" role="img">';
  entries.forEach(([key, value], i) => {
    const len = circumference * value / total;
    svg += `<circle cx="80" cy="80" r="${r}" fill="none" stroke="${colorOf(key, i)}" stroke-width="26"
              stroke-dasharray="${len} ${circumference - len}" stroke-dashoffset="${-offset}"
              transform="rotate(-90 80 80)"><title>${esc(key.replaceAll('_', ' '))}: ${fmt(value)}</title></circle>`;
    offset += len;
  });
  svg += `<text x="80" y="82" text-anchor="middle" class="donut-num">${asMoney ? short(total) : total}</text>
          <text x="80" y="98" text-anchor="middle" class="axis">total</text></svg>`;

  const legend = entries.map(([key, value], i) =>
    `<div class="legend-row"><i style="background:${colorOf(key, i)}"></i>
       <span>${esc(key.replaceAll('_', ' '))}</span><strong>${asMoney ? short(value) : value}</strong></div>`).join('');

  el.innerHTML = `<div class="donut-wrap">${svg}<div class="legend">${legend}</div></div>`;
}
