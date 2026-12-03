// Open-Meteo access (free, keyless) and the same data shaping as the Android app.

const FORECAST = 'https://api.open-meteo.com/v1/forecast';
const AIR = 'https://air-quality-api.open-meteo.com/v1/air-quality';
const GEO = 'https://geocoding-api.open-meteo.com/v1/search';

const CURRENT = 'temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,' +
  'cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,visibility,uv_index';
const HOURLY = 'temperature_2m,weather_code,precipitation_probability,is_day,wind_gusts_10m';
const DAILY = 'weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,' +
  'precipitation_probability_max,precipitation_sum,uv_index_max,wind_gusts_10m_max';
const POLLEN = ['alder', 'birch', 'grass', 'mugwort', 'olive', 'ragweed'];

let lastCachedAt = null;
async function getJson(url, params) {
  const res = await fetch(url + '?' + new URLSearchParams(params), { cache: 'no-store' });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  const cachedAt = Number(res.headers.get('x-sw-cached-at')) || null; // set only by the service worker's offline fallback
  if (url === FORECAST) lastCachedAt = cachedAt;
  return res.json();
}

export async function fetchWeather(lat, lon, previousAir = null) {
  const forecastP = getJson(FORECAST, {
    latitude: lat, longitude: lon, current: CURRENT, hourly: HOURLY, daily: DAILY,
    timezone: 'auto', forecast_days: 16, wind_speed_unit: 'kmh', temperature_unit: 'celsius',
  });
  const airP = getJson(AIR, {
    latitude: lat, longitude: lon, timezone: 'auto', forecast_days: 1,
    current: 'european_aqi,pm10,pm2_5,ozone,nitrogen_dioxide,' + POLLEN.map((p) => p + '_pollen').join(','),
    hourly: POLLEN.map((p) => p + '_pollen').join(','),
  }).then(mapAir).catch(() => previousAir); // air quality is optional
  const [forecast, air] = await Promise.all([forecastP, airP]);
  /** cachedAt != null means the network was unreachable and this is a saved copy from that time. */
  return { bundle: mapForecast(forecast, air), cachedAt: lastCachedAt };
}

export function mapForecast(f, airQuality) {
  const c = f.current;
  if (!c || c.temperature_2m == null) throw new Error('Forecast has no current conditions');
  const h = f.hourly ?? {}, d = f.daily ?? {};
  const hourly = (h.time ?? []).map((time, i) => ({
    time, temperature: h.temperature_2m?.[i], weatherCode: h.weather_code?.[i],
    precipitationProbability: h.precipitation_probability?.[i] ?? null,
    isDay: (h.is_day?.[i] ?? 1) === 1, windGusts: h.wind_gusts_10m?.[i] ?? null,
  })).filter((p) => p.temperature != null && p.weatherCode != null);
  const daily = (d.time ?? []).map((date, i) => ({
    date, weatherCode: d.weather_code?.[i], temperatureMax: d.temperature_2m_max?.[i],
    temperatureMin: d.temperature_2m_min?.[i], sunrise: d.sunrise?.[i] ?? null, sunset: d.sunset?.[i] ?? null,
    precipitationProbabilityMax: d.precipitation_probability_max?.[i] ?? null,
    precipitationSum: d.precipitation_sum?.[i] ?? null, uvIndexMax: d.uv_index_max?.[i] ?? null,
  })).filter((p) => p.weatherCode != null && p.temperatureMax != null && p.temperatureMin != null);
  return {
    latitude: f.latitude, longitude: f.longitude, timezone: f.timezone, utcOffsetSeconds: f.utc_offset_seconds ?? 0,
    current: {
      time: c.time, temperature: c.temperature_2m, apparentTemperature: c.apparent_temperature ?? null,
      humidity: c.relative_humidity_2m != null ? Math.round(c.relative_humidity_2m) : null,
      isDay: (c.is_day ?? 1) === 1, precipitation: c.precipitation ?? null, weatherCode: c.weather_code ?? -1,
      pressureMsl: c.pressure_msl ?? null, windSpeed: c.wind_speed_10m ?? null,
      windDirection: c.wind_direction_10m ?? null, windGusts: c.wind_gusts_10m ?? null,
      visibility: c.visibility ?? null, uvIndex: c.uv_index ?? null,
    },
    hourly, daily, airQuality,
  };
}

export function mapAir(a) {
  const c = a.current ?? {}, h = a.hourly ?? {};
  const pollen = {};
  for (const p of POLLEN) {
    const values = [...(h[p + '_pollen'] ?? []), c[p + '_pollen']].filter((v) => v != null);
    pollen[p] = values.length ? Math.max(...values) : null; // today's peak
  }
  const hasPollen = Object.values(pollen).some((v) => v != null);
  const aq = {
    europeanAqi: c.european_aqi != null ? Math.round(c.european_aqi) : null,
    pm25: c.pm2_5 ?? null, pm10: c.pm10 ?? null, ozone: c.ozone ?? null, nitrogenDioxide: c.nitrogen_dioxide ?? null,
    pollen: hasPollen ? pollen : null,
  };
  return aq.europeanAqi == null && aq.pm25 == null && aq.pollen == null ? null : aq;
}

export async function searchCities(name, language) {
  const r = await getJson(GEO, { name, count: 15, language, format: 'json' });
  return (r.results ?? []).map((g) => ({
    name: g.name, region: g.admin1 ?? null, country: g.country ?? null, latitude: g.latitude, longitude: g.longitude,
  }));
}

// ---------------------------------------------------------------- time helpers (location-local, naive ISO)

/** "Now" at the forecast location as "YYYY-MM-DDTHH:MM". Open-Meteo times are local and zone-less. */
export const nowAt = (offsetSeconds, nowMs = Date.now()) =>
  new Date(nowMs + offsetSeconds * 1000).toISOString().slice(0, 16);

const toMin = (iso) => Date.parse(iso + ':00Z') / 60000;

/** "Now" + next 24 hours; sunrise/sunset inserted at their exact minute. */
export function hourlyTimeline(bundle, now, hours = 24) {
  const startHour = now.slice(0, 13) + ':00';
  const start = bundle.hourly.findIndex((p) => p.time >= startHour);
  if (start < 0) return [];
  const window = bundle.hourly.slice(start, start + hours + 1).map((p, i) => i === 0
    ? { kind: 'hour', time: p.time, temperature: bundle.current.temperature, weatherCode: bundle.current.weatherCode,
      isDay: bundle.current.isDay, pop: p.precipitationProbability, isNow: true }
    : { kind: 'hour', time: p.time, temperature: p.temperature, weatherCode: p.weatherCode, isDay: p.isDay,
      pop: p.precipitationProbability, isNow: false });
  const end = window[window.length - 1].time;
  const interp = (t) => {
    const before = [...window].reverse().find((w) => w.time <= t) ?? window[0];
    const after = window.find((w) => w.time > t);
    if (!after) return before.temperature;
    const f = (toMin(t) - toMin(before.time)) / (toMin(after.time) - toMin(before.time));
    return before.temperature + (after.temperature - before.temperature) * f;
  };
  const events = bundle.daily.flatMap((d) => [[d.sunrise, true], [d.sunset, false]])
    .filter(([t]) => t && t > now && t <= end)
    .map(([time, isSunrise]) => ({ kind: 'sun', time, isSunrise, temperature: interp(time) }));
  return [...window, ...events].sort((a, b) => (a.time === b.time ? (a.kind === 'hour' ? -1 : 1) : a.time < b.time ? -1 : 1));
}

export function dailyFrom(bundle, today, days = 15) {
  const i = bundle.daily.findIndex((d) => d.date === today);
  return bundle.daily.slice(i < 0 ? 0 : i, (i < 0 ? 0 : i) + days);
}

export function pollenSummary(pollen) {
  if (!pollen) return null;
  const entries = Object.entries(pollen).filter(([, v]) => v != null);
  if (!entries.length) return null;
  const [type, value] = entries.reduce((a, b) => (b[1] > a[1] ? b : a));
  return { type, value };
}
