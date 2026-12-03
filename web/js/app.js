import { ICONS } from './icons.js';
import { t, setLang, getLang, defaultLang } from './i18n.js';
import { condition, visuals, PLACEHOLDER, aqiLevel, AQI_LEVELS, pollenLevel, uvLevel, compass } from './wmo.js';
import { fetchWeather, searchCities, nowAt, hourlyTimeline, dailyFrom, pollenSummary } from './api.js';
import { WeatherBackground } from './background.js';

// ---------------------------------------------------------------- state (localStorage = offline cache)

const DEFAULT_CITY = { name: 'Peja', region: null, country: 'Kosovo', latitude: 42.66, longitude: 20.29 };
const load = (k, d) => { try { return JSON.parse(localStorage.getItem(k)) ?? d; } catch { return d; } };
const save = (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)); } catch { /* quota/private mode */ } };

const state = {
  settings: { unit: 'C', lang: defaultLang(), followLocation: true, ...load('rtw.settings', {}) },
  cities: load('rtw.cities', []),
  cache: load('rtw.cache', {}),
  refreshing: new Set(),
  failed: new Set(),
  page: 0,
};
const persist = () => { save('rtw.settings', state.settings); save('rtw.cities', state.cities); save('rtw.cache', state.cache); };
setLang(state.settings.lang);

const $ = (s) => document.querySelector(s);
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const newId = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 6);
const distKm = (a, b, c, d) => {
  const r = Math.PI / 180, x = Math.sin(((c - a) * r) / 2) ** 2 + Math.cos(a * r) * Math.cos(c * r) * Math.sin(((d - b) * r) / 2) ** 2;
  return 12742 * Math.asin(Math.sqrt(x));
};

// ---------------------------------------------------------------- formatting

const temp = (c) => (c == null ? '--' : String(Math.round(state.settings.unit === 'F' ? c * 9 / 5 + 32 : c) || 0));
const deg = (c) => temp(c) + '°';
const one = (v) => (v == null ? '--' : v.toFixed(1));
const hm = (iso) => (iso ? iso.slice(11, 16) : '--:--');
const cityName = (c) => esc(c.name || t('my_location'));

const iconCache = {};
const icon = (key, size, alt = '') => {
  iconCache[key] ??= 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(ICONS[key] ?? ICONS.wx_cloudy);
  return `<img class="wx" src="${iconCache[key]}" width="${size}" height="${size}" alt="${esc(alt)}" loading="lazy" decoding="async">`;
};
const glyph = (key, cls = 'glyph') => (ICONS[key] ?? '').replace('<svg ', `<svg class="${cls}" aria-hidden="true" `);

function updatedLabel(fetchedAt) {
  const m = Math.max(0, Math.floor((Date.now() - fetchedAt) / 60000));
  if (m < 1) return t('updated_just_now');
  if (m < 60) return t('updated_min_ago', m);
  if (m < 48 * 60) return t('updated_hours_ago', Math.floor(m / 60));
  return t('updated_days_ago', Math.floor(m / 1440));
}

// ---------------------------------------------------------------- page rendering

function headerHtml(city, entry, today) {
  const c = entry.bundle.current;
  const cond = condition(c.weatherCode);
  const aqi = entry.bundle.airQuality?.europeanAqi;
  const parts = [t(cond.label(c.isDay))];
  if (today) parts.push(`${deg(today.temperatureMin)} / ${deg(today.temperatureMax)}`);
  if (aqi != null) parts.push(t('aqi_inline', aqi, t(aqiLevel(aqi)[1])));
  return `<section class="now">
    <div class="big"><span class="big-num">${temp(c.temperature)}</span><span class="big-deg">°</span></div>
    <p class="cond">${parts.map(esc).join('<span class="gap"></span>')}</p>
    <p class="updated" data-city="${city.id}">${esc(updatedLabel(entry.fetchedAt))}${state.failed.has(city.id) ? ' · ' + esc(t('offline_cached')) : ''}</p>
  </section>`;
}

function pollenHtml(pollen) {
  const s = pollenSummary(pollen);
  if (!s) return '';
  const [label, color] = pollenLevel(s.value);
  return `<div class="pill"><span class="leaf" style="color:${color}">${glyph('leaf')}</span>
    ${esc(t('pollen_inline', t(label)))}${label !== 'pollen_very_low' ? `<span class="dim"> · ${esc(t('pollen_' + s.type))}</span>` : ''}</div>`;
}

function hourlyHtml(entries) {
  if (!entries.length) return '';
  const W = 60, H = 64, top = 24, bottom = H - 8;
  const temps = entries.map((e) => e.temperature);
  const mid = (Math.min(...temps) + Math.max(...temps)) / 2;
  const span = Math.max(Math.max(...temps) - Math.min(...temps), 6);
  const y = (v) => bottom - ((v - (mid - span / 2)) / span) * (bottom - top);
  const pts = entries.map((e, i) => [i * W + W / 2, y(e.temperature)]);
  const cells = entries.map((e) => {
    const label = e.kind === 'sun' ? hm(e.time) : e.isNow ? t('now') : hm(e.time);
    const ic = e.kind === 'sun' ? (e.isSunrise ? 'wx_sunrise' : 'wx_sunset') : condition(e.weatherCode).icon(e.isDay);
    const pop = e.kind === 'hour' && e.pop >= 20 ? `${e.pop}%` : '';
    return `<div class="hcell${e.isNow ? ' now-cell' : ''}"><span class="ht">${esc(label)}</span>${icon(ic, 30)}<span class="pop">${pop}</span></div>`;
  }).join('');
  const labels = entries.map((e, i) => {
    const [x, yy] = pts[i];
    if (e.kind === 'sun') {
      return `<circle cx="${x}" cy="${yy}" r="3" fill="#FFD98A"/><text x="${x}" y="${yy - 8}" class="evt">${esc(t(e.isSunrise ? 'sunrise_short' : 'sunset_short'))}</text>`;
    }
    return `<circle cx="${x}" cy="${yy}" r="3.5" fill="#fff"/><text x="${x}" y="${yy - 8}">${deg(e.temperature)}</text>`;
  }).join('');
  const width = entries.length * W;
  return `<section class="card"><h2 class="card-title">${glyph('clock')}${esc(t('hourly_title'))}</h2>
    <div class="hscroll"><div class="hourly" style="width:${width}px">
      <div class="hcells">${cells}</div>
      <svg class="curve" width="${width}" height="${H}" viewBox="0 0 ${width} ${H}">
        <polyline points="${pts.map((p) => p.join(',')).join(' ')}" fill="none" stroke="rgba(255,255,255,.55)" stroke-width="2" stroke-linejoin="round" stroke-linecap="round"/>
        ${labels}
      </svg>
    </div></div></section>`;
}

const tColor = (c) => (c <= -5 ? '#7FB2FF' : c <= 5 ? '#79D3F2' : c <= 15 ? '#8EE0B0' : c <= 22 ? '#F3D46B' : c <= 30 ? '#F7A35C' : '#F06A5A');

function dailyHtml(days, today) {
  if (!days.length) return '';
  const gMin = Math.min(...days.map((d) => d.temperatureMin)), gMax = Math.max(...days.map((d) => d.temperatureMax));
  const range = Math.max(gMax - gMin, 0.01);
  const fmt = new Intl.DateTimeFormat(getLang(), { weekday: 'short', timeZone: 'UTC' });
  const rows = days.map((d) => {
    const diff = Math.round((Date.parse(d.date) - Date.parse(today)) / 86400000);
    const name = diff === 0 ? t('today') : diff === 1 ? t('tomorrow') : fmt.format(new Date(d.date + 'T12:00:00Z')).replace(/^./, (c) => c.toUpperCase());
    const pop = d.precipitationProbabilityMax ?? 0;
    const left = ((d.temperatureMin - gMin) / range) * 100, w = Math.max(((d.temperatureMax - d.temperatureMin) / range) * 100, 4);
    const cond = condition(d.weatherCode);
    return `<div class="drow">
      <div class="dname"><span>${esc(name)}</span><small>${d.date.slice(8, 10)}/${d.date.slice(5, 7)}</small></div>
      ${icon(cond.icon(true), 28, t(cond.label(true)))}
      <span class="dpop${pop >= 30 ? ' wet' : ''}">${pop}%</span>
      <span class="dmin">${deg(d.temperatureMin)}</span>
      <span class="bar"><i style="left:${left}%;width:${w}%;background:linear-gradient(90deg,${tColor(d.temperatureMin)},${tColor(d.temperatureMax)})"></i></span>
      <span class="dmax">${deg(d.temperatureMax)}</span>
    </div>`;
  }).join('');
  return `<section class="card"><h2 class="card-title">${glyph('calendar')}${esc(t('daily_title'))}</h2>${rows}</section>`;
}

const tile = (titleKey, glyphKey, value, unit, subtitle, extra = '') => `<section class="card tile">
  <h2 class="card-title">${glyph(glyphKey)}${esc(t(titleKey))}</h2>
  <div class="tval">${value}${unit ? `<small>${esc(unit)}</small>` : ''}</div>
  <div class="tsub">${esc(subtitle)}</div>${extra}</section>`;

function detailsHtml(b, today, now) {
  const c = b.current;
  const a = c.apparentTemperature;
  const feels = a == null ? '' : a < c.temperature - 1.5 ? t('feels_colder') : a > c.temperature + 1.5 ? t('feels_warmer') : t('feels_similar');
  const h = c.humidity;
  const hum = h == null ? '' : h < 30 ? t('humidity_dry') : h <= 60 ? t('humidity_comfortable') : t('humidity_humid');
  const uv = c.uvIndex ?? 0;
  const p = c.pressureMsl;
  const v = c.visibility;
  const vis = v == null ? ['--', 'km'] : v >= 10000 ? [Math.round(v / 1000), 'km'] : v >= 1000 ? [(v / 1000).toFixed(1), 'km'] : [Math.round(v), 'm'];
  const visLabel = v == null ? '' : v >= 20000 ? t('visibility_excellent') : v >= 10000 ? t('visibility_good') : v >= 4000 ? t('visibility_moderate') : t('visibility_poor');
  const wind = `<section class="card tile"><h2 class="card-title">${glyph('wind')}${esc(t('wind'))}</h2>
    <div class="wrow"><div><div class="tval">${c.windSpeed == null ? '--' : Math.round(c.windSpeed)}<small>km/h</small></div>
      <div class="tsub">${c.windDirection == null ? '' : esc(t(compass(c.windDirection)))}</div></div>
      ${c.windDirection == null ? '' : `<span class="arrow" style="transform:rotate(${c.windDirection + 180}deg)">${glyph('wind_arrow')}</span>`}</div>
    <div class="tsub">${c.windGusts == null ? '' : esc(t('wind_gusts', Math.round(c.windGusts)))}</div></section>`;
  // Sun arc
  let progress = 0;
  if (today?.sunrise && today?.sunset) {
    const s = Date.parse(today.sunrise + ':00Z'), e = Date.parse(today.sunset + ':00Z'), n = Date.parse(now + ':00Z');
    progress = Math.min(1, Math.max(0, (n - s) / Math.max(e - s, 1)));
  }
  const ang = Math.PI * (1 + progress), sx = 50 + 42 * Math.cos(ang), sy = 40 + 34 * Math.sin(ang);
  const sun = `<section class="card tile"><h2 class="card-title">${glyph('sunrise_small')}${esc(t('sunrise_sunset'))}</h2>
    <div class="arcbox"><svg class="arc" viewBox="0 0 100 42" preserveAspectRatio="none"><path d="M8,40 A42,34 0 0,1 92,40" fill="none" stroke="rgba(255,255,255,.35)" stroke-width="1.2" stroke-dasharray="3 3" vector-effect="non-scaling-stroke"/>
      <line x1="0" y1="40" x2="100" y2="40" stroke="rgba(255,255,255,.25)" vector-effect="non-scaling-stroke"/></svg>
    <span class="sundot" style="left:${sx}%;top:${(sy / 42) * 100}%"></span></div>
    <div class="suntimes"><div><b>${hm(today?.sunrise)}</b><small>${esc(t('sunrise'))}</small></div>
      <div class="r"><b>${hm(today?.sunset)}</b><small>${esc(t('sunset'))}</small></div></div></section>`;
  const bar = (f, grad, marker) => `<div class="lbar${marker ? ' marker' : ''}" style="--f:${Math.min(1, Math.max(0, f))};--g:${grad}"><i></i></div>`;
  return `<div class="grid">
    ${tile('feels_like', 'thermometer', deg(a), '', feels)}
    ${tile('humidity', 'drop', h == null ? '--' : h + '%', '', hum, h == null ? '' : bar(h / 100, 'linear-gradient(90deg,#B8E1FF,#4FA3F7)'))}
    ${wind}
    ${tile('uv_index', 'uv', Math.round(uv), '', t(uvLevel(uv)), bar(uv / 11, 'linear-gradient(90deg,#6BD66B,#F5D547,#F59B42,#E8534A,#9C5BD6)', true))}
    ${tile('pressure', 'gauge', p == null ? '--' : Math.round(p), 'hPa', p == null ? '' : p >= 1020 ? t('pressure_high') : p <= 1000 ? t('pressure_low') : t('pressure_normal'))}
    ${tile('visibility', 'eye', vis[0], vis[1], visLabel)}
    ${sun}
    ${tile('precipitation', 'umbrella', one(today?.precipitationSum ?? c.precipitation), 'mm', t('precip_chance', today?.precipitationProbabilityMax ?? 0),
      `<div class="tsub dim">${esc(t('precip_now', one(c.precipitation)))}</div>`)}
  </div>`;
}

function aqiHtml(aq) {
  if (aq?.europeanAqi == null) return '';
  const [, label, color] = aqiLevel(aq.europeanAqi);
  const pos = (Math.min(Math.max(aq.europeanAqi, 0), 120) / 120) * 100;
  const pol = (name, v) => `<div><b>${v == null ? '--' : v >= 100 ? Math.round(v) : v.toFixed(1)}</b><small>${name}</small></div>`;
  return `<section class="card"><h2 class="card-title">${glyph('air')}${esc(t('air_quality'))}</h2>
    <div class="aqi-head"><span class="aqi-num">${aq.europeanAqi}</span><span class="aqi-label" style="color:${color}">${esc(t(label))}</span><small>${esc(t('european_aqi'))}</small></div>
    <div class="aqi-scale">${AQI_LEVELS.map(([, , c]) => `<i style="background:${c}"></i>`).join('')}<b style="left:${pos}%;--c:${color}"></b></div>
    <div class="aqi-ends"><small>0</small><small>100+</small></div>
    <div class="pollutants">${pol('PM2.5', aq.pm25)}${pol('PM10', aq.pm10)}${pol('O₃', aq.ozone)}${pol('NO₂', aq.nitrogenDioxide)}</div>
    <p class="unit-note">${esc(t('unit_ugm3'))}</p></section>`;
}

function pageHtml(city) {
  const entry = state.cache[city.id];
  if (!entry) {
    return state.failed.has(city.id)
      ? `<div class="empty"><p>${esc(t('error_no_data'))}</p></div>`
      : `<div class="empty"><div class="spinner"></div><p>${esc(t('loading'))}</p></div>`;
  }
  const b = entry.bundle;
  const now = nowAt(b.utcOffsetSeconds);
  const today = b.daily.find((d) => d.date === now.slice(0, 10)) ?? b.daily[0];
  return headerHtml(city, entry, today) + pollenHtml(b.airQuality?.pollen) + hourlyHtml(hourlyTimeline(b, now)) +
    dailyHtml(dailyFrom(b, now.slice(0, 10)), now.slice(0, 10)) + detailsHtml(b, today, now) + aqiHtml(b.airQuality) +
    `<p class="attribution"><a href="https://open-meteo.com/" target="_blank" rel="noopener">${esc(t('data_attribution'))}</a></p>`;
}

// ---------------------------------------------------------------- pager

const pager = $('#pager');
const bg = new WeatherBackground($('#bg'));

function renderPages() {
  const keep = new Map([...pager.children].map((el) => [el.dataset.city, el]));
  pager.replaceChildren(...state.cities.map((c) => {
    const el = keep.get(c.id) ?? Object.assign(document.createElement('article'), { className: 'page' });
    el.dataset.city = c.id;
    el.innerHTML = `<div class="page-inner">${pageHtml(c)}</div>`;
    return el;
  }));
  state.page = Math.min(state.page, Math.max(0, state.cities.length - 1));
  updateChrome();
}

function renderPage(cityId) {
  const el = pager.querySelector(`.page[data-city="${CSS.escape(cityId)}"]`);
  const city = state.cities.find((c) => c.id === cityId);
  if (!el || !city) return renderPages();
  const scroll = el.scrollTop;
  el.innerHTML = `<div class="page-inner">${pageHtml(city)}</div>`;
  el.scrollTop = scroll;
  if (state.cities[state.page]?.id === cityId) updateChrome();
}

function updateChrome() {
  const city = state.cities[state.page];
  $('#city').textContent = city ? city.name || t('my_location') : '';
  $('#pin').hidden = !city?.isCurrent;
  $('#dots').innerHTML = state.cities.length > 1 ? state.cities.map((_, i) => `<i class="${i === state.page ? 'on' : ''}"></i>`).join('') : '';
  const cur = city && state.cache[city.id]?.bundle.current;
  bg.set(cur ? visuals(cur.weatherCode, cur.isDay) : PLACEHOLDER);
  document.title = city ? `${city.name || t('my_location')} · ${t('app_name')}` : t('app_name');
}

let scrollTimer;
pager.addEventListener('scroll', () => {
  const page = Math.round(pager.scrollLeft / Math.max(pager.clientWidth, 1));
  if (page !== state.page) {
    state.page = page; updateChrome();
    $('.top').classList.toggle('scrolled', (pager.children[page]?.scrollTop ?? 0) > 24);
  }
  clearTimeout(scrollTimer);
  scrollTimer = setTimeout(() => { const c = state.cities[state.page]; if (c) refreshIfStale(c.id); }, 200);
}, { passive: true });

pager.addEventListener('scroll', (e) => {
  if (e.target.classList?.contains('page')) $('.top').classList.toggle('scrolled', e.target.scrollTop > 24);
}, { capture: true, passive: true });

function goToCity(id) {
  const i = state.cities.findIndex((c) => c.id === id);
  if (i < 0) return;
  state.page = i;
  pager.scrollTo({ left: i * pager.clientWidth, behavior: 'instant' });
  updateChrome();
  refreshIfStale(id);
}

// ---------------------------------------------------------------- refresh

async function refresh(cityId) {
  const city = state.cities.find((c) => c.id === cityId);
  if (!city || state.refreshing.has(cityId)) return;
  state.refreshing.add(cityId);
  setSpinner();
  try {
    const { bundle, cachedAt } = await fetchWeather(city.latitude, city.longitude, state.cache[cityId]?.bundle.airQuality ?? null);
    if (cachedAt == null) {
      state.cache[cityId] = { bundle, fetchedAt: Date.now() };
      state.failed.delete(cityId);
    } else {
      // Offline: the service worker answered from its cache. Keep the newest copy, flag as offline.
      if (!state.cache[cityId] || state.cache[cityId].fetchedAt < cachedAt) state.cache[cityId] = { bundle, fetchedAt: cachedAt };
      state.failed.add(cityId);
    }
    persist();
  } catch {
    state.failed.add(cityId);
  } finally {
    state.refreshing.delete(cityId);
    setSpinner();
    renderPage(cityId);
    renderCityList();
  }
}

function refreshIfStale(cityId, maxAgeMs = 10 * 60000) {
  const e = state.cache[cityId];
  if (!e || Date.now() - e.fetchedAt > maxAgeMs) refresh(cityId);
}

const currentId = () => state.cities[state.page]?.id;
const setSpinner = () => $('#ptr').classList.toggle('spin', state.refreshing.has(currentId()));

// Every time the app becomes visible: fetch now; then every 15 minutes while visible.
let lastForeground = 0;
function onForeground() {
  if (document.hidden) return;
  lastForeground = Date.now();
  const id = currentId();
  if (id) refresh(id);
  updateLocation();
}
document.addEventListener('visibilitychange', onForeground);
setInterval(() => {
  if (!document.hidden && Date.now() - lastForeground >= 15 * 60000) onForeground();
  document.querySelectorAll('.updated[data-city]').forEach((el) => {
    const e = state.cache[el.dataset.city];
    if (e) el.textContent = updatedLabel(e.fetchedAt) + (state.failed.has(el.dataset.city) ? ' · ' + t('offline_cached') : '');
  });
}, 30000);
addEventListener('online', () => { const id = currentId(); if (id) refresh(id); });

// Pull-to-refresh on each page.
let pull = null;
pager.addEventListener('touchstart', (e) => {
  const page = e.target.closest('.page');
  if (page && page.scrollTop <= 0) pull = { y: e.touches[0].clientY, x: e.touches[0].clientX, dy: 0 };
}, { passive: true });
pager.addEventListener('touchmove', (e) => {
  if (!pull) return;
  const dy = e.touches[0].clientY - pull.y, dx = Math.abs(e.touches[0].clientX - pull.x);
  if (dx > Math.abs(dy)) { pull = null; $('#ptr').style.transform = ''; return; }
  pull.dy = Math.max(0, dy);
  $('#ptr').style.transform = `translate(-50%, ${Math.min(pull.dy, 110) * 0.8}px) rotate(${pull.dy * 2}deg)`;
  $('#ptr').style.opacity = Math.min(1, pull.dy / 70);
}, { passive: true });
pager.addEventListener('touchend', () => {
  if (pull && pull.dy > 75) { const id = currentId(); if (id) refresh(id); }
  pull = null;
  $('#ptr').style.transform = ''; $('#ptr').style.opacity = '';
});

// ---------------------------------------------------------------- location (browser geolocation)

const position = (opts) => new Promise((resolve) => {
  if (!navigator.geolocation) return resolve(null);
  navigator.geolocation.getCurrentPosition((p) => resolve(p.coords), () => resolve(null), { timeout: 10000, maximumAge: 10 * 60000, ...opts });
});

async function upsertCurrentCity(coords) {
  let cur = state.cities.find((c) => c.isCurrent);
  if (cur && distKm(cur.latitude, cur.longitude, coords.latitude, coords.longitude) < 3) return cur.id;
  if (cur) {
    Object.assign(cur, { latitude: coords.latitude, longitude: coords.longitude });
    delete state.cache[cur.id];
  } else {
    cur = { id: newId(), name: '', region: null, country: null, latitude: coords.latitude, longitude: coords.longitude, isCurrent: true };
    state.cities.unshift(cur);
  }
  persist();
  return cur.id;
}

async function updateLocation() {
  if (!state.settings.followLocation || !navigator.permissions) return;
  try {
    const p = await navigator.permissions.query({ name: 'geolocation' });
    if (p.state !== 'granted') return;
  } catch { return; }
  const coords = await position();
  if (!coords) return;
  const before = state.cities.find((c) => c.isCurrent);
  const beforeKey = before && `${before.latitude},${before.longitude}`;
  const id = await upsertCurrentCity(coords);
  const after = state.cities.find((c) => c.id === id);
  if (!before || beforeKey !== `${after.latitude},${after.longitude}`) { renderPages(); refresh(id); }
}

// ---------------------------------------------------------------- cities sheet

function openSheet(name) {
  $(`#sheet-${name}`).hidden = false;
  history.pushState({ sheet: name }, '');
  if (name === 'cities') { renderCityList(); setTimeout(() => $('#search').focus({ preventScroll: true }), 50); }
  if (name === 'settings') renderSettings();
}
function closeSheets() { document.querySelectorAll('.sheet').forEach((s) => (s.hidden = true)); $('#search').value = ''; }
addEventListener('popstate', closeSheets);
document.querySelectorAll('[data-back]').forEach((b) => b.addEventListener('click', () => history.back()));

function renderCityList() {
  if ($('#sheet-cities').hidden || $('#search').value.trim()) return;
  const manual = state.cities.filter((c) => !c.isCurrent);
  const locate = state.cities.some((c) => c.isCurrent) ? '' :
    `<button class="row locate" id="locate">${glyph('pin')}<span>${esc(t('use_my_location'))}</span></button>`;
  $('#city-list').innerHTML = locate + state.cities.map((c) => {
    const e = state.cache[c.id];
    const cur = e?.bundle.current;
    const v = cur ? visuals(cur.weatherCode, cur.isDay) : PLACEHOLDER;
    const now = e && nowAt(e.bundle.utcOffsetSeconds);
    const today = e && (e.bundle.daily.find((d) => d.date === now.slice(0, 10)) ?? e.bundle.daily[0]);
    const mi = manual.indexOf(c);
    const sub = [c.region, c.country].filter(Boolean).filter((x, i, a) => a.indexOf(x) === i).join(', ');
    return `<div class="city-card" data-id="${c.id}" style="background:linear-gradient(90deg,${v.gradient.join(',')})">
      <button class="city-open" data-open="${c.id}">
        <span class="cc-name">${c.isCurrent ? glyph('pin') : ''}${cityName(c)}</span>
        <span class="cc-sub">${esc(sub)}</span>
        <span class="cc-cond">${cur ? esc(t(condition(cur.weatherCode).label(cur.isDay))) + (today ? `  ${deg(today.temperatureMin)} / ${deg(today.temperatureMax)}` : '') : ''}</span>
      </button>
      <div class="cc-right">${cur ? icon(condition(cur.weatherCode).icon(cur.isDay), 36) + `<span class="cc-temp">${deg(cur.temperature)}</span>` : ''}</div>
      <div class="cc-actions">
        ${c.isCurrent ? '' : `<button data-up="${c.id}" ${mi <= 0 ? 'disabled' : ''} aria-label="${esc(t('move_up'))}">${CHEVRON_UP}</button>
        <button data-down="${c.id}" ${mi >= manual.length - 1 ? 'disabled' : ''} aria-label="${esc(t('move_down'))}">${CHEVRON_DOWN}</button>`}
        ${state.cities.length > 1 ? `<button data-remove="${c.id}" aria-label="${esc(t('remove'))}">${TRASH}</button>` : ''}
      </div></div>`;
  }).join('');
}

const CHEVRON_UP = '<svg viewBox="0 0 24 24" class="glyph"><path d="M6 15l6-6 6 6" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>';
const CHEVRON_DOWN = '<svg viewBox="0 0 24 24" class="glyph"><path d="M6 9l6 6 6-6" fill="none" stroke="#fff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>';
const TRASH = '<svg viewBox="0 0 24 24" class="glyph"><path d="M4 7h16M9 7V4.5h6V7M6.5 7l1 13h9l1-13M10 11v5M14 11v5" fill="none" stroke="#fff" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>';

$('#city-list').addEventListener('click', async (e) => {
  const b = e.target.closest('button');
  if (!b) return;
  if (b.id === 'locate') {
    b.classList.add('busy');
    const coords = await position({ maximumAge: 0 });
    b.classList.remove('busy');
    if (!coords) return toast(t('location_unavailable'));
    state.settings.followLocation = true;
    const id = await upsertCurrentCity(coords);
    renderPages(); renderCityList(); history.back(); setTimeout(() => goToCity(id), 50); refresh(id);
  } else if (b.dataset.open) {
    history.back(); setTimeout(() => goToCity(b.dataset.open), 50);
  } else if (b.dataset.remove) {
    const c = state.cities.find((x) => x.id === b.dataset.remove);
    if (c?.isCurrent) state.settings.followLocation = false;
    state.cities = state.cities.filter((x) => x.id !== b.dataset.remove);
    delete state.cache[b.dataset.remove];
    persist(); renderPages(); renderCityList();
  } else if (b.dataset.up || b.dataset.down) {
    const id = b.dataset.up || b.dataset.down;
    const manual = state.cities.filter((c) => !c.isCurrent);
    const i = manual.findIndex((c) => c.id === id), j = b.dataset.up ? i - 1 : i + 1;
    if (j < 0 || j >= manual.length) return;
    [manual[i], manual[j]] = [manual[j], manual[i]];
    state.cities = [...state.cities.filter((c) => c.isCurrent), ...manual];
    persist(); renderPages(); renderCityList();
  }
});

let searchSeq = 0, searchTimer;
$('#search').addEventListener('input', () => {
  clearTimeout(searchTimer);
  const q = $('#search').value.trim();
  if (q.length < 2) { renderCityList(); return; }
  searchTimer = setTimeout(async () => {
    const seq = ++searchSeq;
    $('#city-list').innerHTML = `<p class="hint">${esc(t('searching'))}</p>`;
    try {
      const results = await searchCities(q, getLang());
      if (seq !== searchSeq) return;
      $('#city-list').innerHTML = results.length ? results.map((r, i) =>
        `<button class="row result" data-result="${i}"><span>${esc(r.name)}</span><small>${esc([r.region, r.country].filter(Boolean).join(', '))}</small></button>`).join('')
        : `<p class="hint">${esc(t('no_results'))}</p>`;
      $('#city-list').onclick = null;
      $('#city-list').querySelectorAll('[data-result]').forEach((el) => el.addEventListener('click', () => addCity(results[+el.dataset.result])));
    } catch {
      if (seq === searchSeq) $('#city-list').innerHTML = `<p class="hint">${esc(t('search_error'))}</p>`;
    }
  }, 350);
});

function addCity(place) {
  let city = state.cities.find((c) => !c.isCurrent && distKm(c.latitude, c.longitude, place.latitude, place.longitude) < 2);
  if (!city) {
    city = { id: newId(), ...place, isCurrent: false };
    state.cities.push(city);
    persist();
    renderPages();
  }
  $('#search').value = '';
  history.back();
  setTimeout(() => goToCity(city.id), 50);
  refresh(city.id);
}

// ---------------------------------------------------------------- settings sheet + install (PWA)

let installEvent = null;
addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); installEvent = e; renderSettings(); });
addEventListener('appinstalled', () => { installEvent = null; renderSettings(); });
const isStandalone = () => matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;
const isIos = () => /iphone|ipad|ipod/i.test(navigator.userAgent);

function seg(name, value, options) {
  return `<div class="seg" role="radiogroup">${options.map(([v, label]) =>
    `<button role="radio" aria-checked="${v === value}" data-${name}="${v}">${esc(label)}</button>`).join('')}</div>`;
}

function renderSettings() {
  if ($('#sheet-settings').hidden) return;
  const s = state.settings;
  const install = isStandalone() ? `<p class="ok">${esc(t('installed'))}</p>`
    : installEvent ? `<button class="primary" id="install">${esc(t('install_button'))}</button>`
      : `<p class="hint">${esc(isIos() ? t('install_ios') : t('install_manual'))}</p>`;
  $('#settings-body').innerHTML = `
    <h3>${esc(t('temp_unit'))}</h3><div class="group">${seg('unit', s.unit, [['C', t('celsius')], ['F', t('fahrenheit')]])}</div>
    <h3>${esc(t('language_title'))}</h3><div class="group">${seg('lang', s.lang, [['en', 'English'], ['sq', 'Shqip']])}</div>
    <h3>${esc(t('install_title'))}</h3><div class="group"><p class="dim">${esc(t('install_desc'))}</p>${install}</div>
    <h3>${esc(t('about_title'))}</h3><div class="group">
      <p><a href="https://open-meteo.com/" target="_blank" rel="noopener">${esc(t('data_attribution'))}</a></p>
      <p>${esc(t('icons_credit'))}</p><p class="dim">${esc(t('privacy_note'))}</p>
      <p class="dim">${esc(t('android_app'))} <a href="https://github.com/Learti82/real-time-weather" target="_blank" rel="noopener">GitHub</a></p></div>`;
}

$('#settings-body').addEventListener('click', async (e) => {
  const b = e.target.closest('button');
  if (!b) return;
  if (b.dataset.unit) { state.settings.unit = b.dataset.unit; }
  else if (b.dataset.lang) { state.settings.lang = b.dataset.lang; setLang(b.dataset.lang); applyStaticTexts(); }
  else if (b.id === 'install' && installEvent) { installEvent.prompt(); await installEvent.userChoice; installEvent = null; }
  persist(); renderSettings(); renderPages();
});

function applyStaticTexts() {
  document.querySelectorAll('[data-i18n]').forEach((el) => (el.textContent = t(el.dataset.i18n)));
  document.querySelectorAll('[data-i18n-label]').forEach((el) => el.setAttribute('aria-label', t(el.dataset.i18nLabel)));
  $('#search').placeholder = t('search_hint');
}

$('#btn-cities').addEventListener('click', () => openSheet('cities'));
$('#btn-settings').addEventListener('click', () => openSheet('settings'));
$('#btn-refresh').addEventListener('click', () => { const id = currentId(); if (id) refresh(id); });

let toastTimer;
function toast(msg, action) {
  const el = $('#toast');
  el.innerHTML = esc(msg) + (action ? ` <button>${esc(action.label)}</button>` : '');
  el.hidden = false;
  if (action) el.querySelector('button').onclick = action.run;
  clearTimeout(toastTimer);
  if (!action) toastTimer = setTimeout(() => (el.hidden = true), 4000);
}

// ---------------------------------------------------------------- service worker (offline + installable)

if ('serviceWorker' in navigator && location.protocol !== 'file:') {
  navigator.serviceWorker.register('./sw.js').then((reg) => {
    reg.addEventListener('updatefound', () => {
      const nw = reg.installing;
      nw?.addEventListener('statechange', () => {
        if (nw.state === 'installed' && navigator.serviceWorker.controller) {
          toast(t('update_ready'), { label: t('reload'), run: () => location.reload() });
        }
      });
    });
    // Chrome (installed PWA): refresh cached forecasts in the background about every 30 minutes.
    reg.periodicSync?.register('weather-refresh', { minInterval: 30 * 60000 }).catch(() => {});
  }).catch(() => {});
}

// ---------------------------------------------------------------- start

async function start() {
  applyStaticTexts();
  if (!state.cities.length) {
    renderPages();
    const coords = await position();
    if (coords) {
      await upsertCurrentCity(coords);
    } else {
      state.cities.push({ id: newId(), ...DEFAULT_CITY, isCurrent: false });
      persist();
    }
  }
  renderPages();
  onForeground();
}
start();

// Exposed for automated checks only.
window.__rtw = { state, refresh, goToCity };
