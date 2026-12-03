// Service worker: offline app shell (cache-first) + Open-Meteo responses (network-first, cache fallback).
const VERSION = 'v2';
const SHELL = `shell-${VERSION}`;
const API = 'api';
const ASSETS = [
  './', 'index.html', 'css/app.css', 'manifest.webmanifest',
  'js/app.js', 'js/api.js', 'js/background.js', 'js/i18n.js', 'js/icons.js', 'js/wmo.js',
  'icons/app.svg', 'icons/icon-192.png', 'icons/icon-512.png', 'icons/maskable-512.png', 'icons/apple-touch-icon.png',
];
/** Copy of a response with the time it was stored, so the app can say "Offline – showing saved data". */
async function stamped(res) {
  const headers = new Headers(res.headers);
  headers.set('x-sw-cached-at', String(Date.now()));
  return new Response(await res.blob(), { status: res.status, statusText: res.statusText, headers });
}

const API_HOSTS = ['api.open-meteo.com', 'air-quality-api.open-meteo.com', 'geocoding-api.open-meteo.com'];

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(SHELL).then((c) => c.addAll(ASSETS)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (e) => {
  e.waitUntil((async () => {
    for (const key of await caches.keys()) if (key.startsWith('shell-') && key !== SHELL) await caches.delete(key);
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', (e) => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET') return;
  if (API_HOSTS.includes(url.hostname)) {
    e.respondWith((async () => {
      const cache = await caches.open(API);
      try {
        const res = await fetch(e.request);
        if (res.ok) await cache.put(e.request, await stamped(res.clone()));
        return res;
      } catch (err) {
        const hit = await cache.match(e.request);
        if (hit) return hit;
        throw err;
      }
    })());
    return;
  }
  if (url.origin !== location.origin) return;
  // App shell: cache first, refresh in the background (stale-while-revalidate).
  e.respondWith((async () => {
    const cache = await caches.open(SHELL);
    const hit = await cache.match(e.request, { ignoreSearch: true }) ??
      (e.request.mode === 'navigate' ? await cache.match('index.html') : undefined);
    const network = fetch(e.request).then((res) => {
      if (res.ok && res.type === 'basic') cache.put(e.request, res.clone());
      return res;
    }).catch(() => hit);
    return hit ?? network;
  })());
});

// Installed PWA in Chrome: re-fetch the cached forecasts roughly every 30 minutes.
self.addEventListener('periodicsync', (e) => {
  if (e.tag !== 'weather-refresh') return;
  e.waitUntil((async () => {
    const cache = await caches.open(API);
    for (const req of await cache.keys()) {
      try { const res = await fetch(req); if (res.ok) await cache.put(req, await stamped(res)); } catch { /* offline */ }
    }
  })());
});
