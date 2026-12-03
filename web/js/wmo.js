// The ONE place (web) that maps Open-Meteo WMO weather codes to label, icon, scene and severity.
// Mirrors app/src/main/java/.../core/weather/WeatherCodes.kt.

// code: [labelKey, nightLabelKey, dayIcon, nightIcon, scene, intensity, severe]
const C = {
  0: ['sunny', 'clear', 'clear_day', 'clear_night', 'clear', 0, false],
  1: ['mostly_sunny', 'mostly_clear', 'partly_cloudy_day', 'partly_cloudy_night', 'clear', 0.2, false],
  2: ['partly_cloudy', 'partly_cloudy', 'partly_cloudy_day', 'partly_cloudy_night', 'partly', 0.5, false],
  3: ['overcast', 'overcast', 'cloudy', 'cloudy', 'cloudy', 0.9, false],
  45: ['fog', 'fog', 'fog', 'fog', 'fog', 0.7, false],
  48: ['rime_fog', 'rime_fog', 'fog', 'fog', 'fog', 0.9, false],
  51: ['drizzle_light', 'drizzle_light', 'drizzle', 'drizzle', 'drizzle', 0.3, false],
  53: ['drizzle', 'drizzle', 'drizzle', 'drizzle', 'drizzle', 0.5, false],
  55: ['drizzle_dense', 'drizzle_dense', 'drizzle', 'drizzle', 'drizzle', 0.7, false],
  56: ['freezing_drizzle_light', 'freezing_drizzle_light', 'freezing_rain', 'freezing_rain', 'freezing', 0.4, false],
  57: ['freezing_drizzle_dense', 'freezing_drizzle_dense', 'freezing_rain', 'freezing_rain', 'freezing', 0.6, false],
  61: ['rain_light', 'rain_light', 'rain', 'rain', 'rain', 0.4, false],
  63: ['rain', 'rain', 'rain', 'rain', 'rain', 0.7, false],
  65: ['rain_heavy', 'rain_heavy', 'heavy_rain', 'heavy_rain', 'rain', 1, true],
  66: ['freezing_rain_light', 'freezing_rain_light', 'freezing_rain', 'freezing_rain', 'freezing', 0.6, false],
  67: ['freezing_rain_heavy', 'freezing_rain_heavy', 'freezing_rain', 'freezing_rain', 'freezing', 1, true],
  71: ['snow_light', 'snow_light', 'snow', 'snow', 'snow', 0.4, false],
  73: ['snow', 'snow', 'snow', 'snow', 'snow', 0.7, false],
  75: ['snow_heavy', 'snow_heavy', 'heavy_snow', 'heavy_snow', 'snow', 1, true],
  77: ['snow_grains', 'snow_grains', 'snow', 'snow', 'snow', 0.4, false],
  80: ['showers_light', 'showers_light', 'showers_day', 'showers_night', 'rain', 0.4, false],
  81: ['showers', 'showers', 'showers_day', 'showers_night', 'rain', 0.7, false],
  82: ['showers_violent', 'showers_violent', 'heavy_rain', 'heavy_rain', 'rain', 1, true],
  85: ['snow_showers_light', 'snow_showers_light', 'snow', 'snow', 'snow', 0.5, false],
  86: ['snow_showers_heavy', 'snow_showers_heavy', 'heavy_snow', 'heavy_snow', 'snow', 1, true],
  95: ['thunderstorm', 'thunderstorm', 'thunderstorm', 'thunderstorm', 'storm', 0.8, true],
  96: ['thunderstorm_hail', 'thunderstorm_hail', 'hail', 'hail', 'storm', 0.9, true],
  99: ['thunderstorm_hail_heavy', 'thunderstorm_hail_heavy', 'hail', 'hail', 'storm', 1, true],
};
const UNKNOWN = ['unknown', 'unknown', 'cloudy', 'cloudy', 'cloudy', 0.5, false];

export function condition(code) {
  const [label, nightLabel, dayIcon, nightIcon, scene, intensity, severe] = C[code] ?? UNKNOWN;
  return {
    code, scene, intensity, severe, dayIcon,
    label: (isDay) => 'c_' + (isDay ? label : nightLabel),
    icon: (isDay) => 'wx_' + (isDay ? dayIcon : nightIcon),
  };
}

// Background per scene and day/night: [top, mid, bottom] gradient, particle effect, pale flag.
const VISUALS = {
  clear: { day: [['#3A66D4', '#6577DE', '#9A88E6'], 'sun'], night: [['#081230', '#12204A', '#1F2E60'], 'stars'] },
  partly: { day: [['#4471C6', '#6C82D2', '#9497D8'], 'clouds'], night: [['#0F1A3B', '#1B2950', '#2A3862'], 'clouds'] },
  cloudy: { day: [['#587296', '#7489A9', '#92A3BB'], 'clouds'], night: [['#181F30', '#232C41', '#303A50'], 'clouds'] },
  fog: { day: [['#74849A', '#8E9BAD', '#A8B2BF'], 'fog', true], night: [['#262D38', '#363E4A', '#464E5A'], 'fog'] },
  drizzle: { day: [['#4C5E74', '#64778C', '#7E90A3'], 'drizzle'], night: [['#19222E', '#243040', '#313E50'], 'drizzle'] },
  rain: { day: [['#43546A', '#5B6D83', '#76889C'], 'rain'], night: [['#151D28', '#202B3A', '#2D3A4C'], 'rain'] },
  freezing: { day: [['#4F6379', '#6C8098', '#8B9EB3'], 'sleet'], night: [['#18212D', '#25303F', '#344152'], 'sleet'] },
  snow: { day: [['#7C94B1', '#9CB0C7', '#BDCBDA'], 'snow', true], night: [['#27344B', '#3A485F', '#526077'], 'snow'] },
  storm: { day: [['#2D334E', '#424468', '#585477'], 'thunder'], night: [['#14162A', '#212338', '#2F2F48'], 'thunder'] },
};

export function visuals(code, isDay) {
  const c = condition(code);
  const [gradient, particles, pale = false] = VISUALS[c.scene][isDay ? 'day' : 'night'];
  return { gradient, particles, pale, intensity: c.intensity };
}
export const PLACEHOLDER = visuals(0, false);

// European AQI (EEA bands), pollen, UV.
export const AQI_LEVELS = [
  [20, 'aqi_good', '#50F0E6'], [40, 'aqi_fair', '#50CCAA'], [60, 'aqi_moderate', '#F0E641'],
  [80, 'aqi_poor', '#FF5050'], [100, 'aqi_very_poor', '#960032'], [Infinity, 'aqi_extremely_poor', '#7D2181'],
];
export const aqiLevel = (aqi) => AQI_LEVELS.find(([max]) => aqi <= max);

export function pollenLevel(v) {
  if (v < 10) return ['pollen_very_low', '#8BE3A9'];
  if (v < 30) return ['pollen_low', '#CDE67E'];
  if (v < 50) return ['pollen_moderate', '#F6C453'];
  return ['pollen_high', '#FF8A65'];
}

export function uvLevel(uv) {
  if (uv < 3) return 'uv_low';
  if (uv < 6) return 'uv_moderate';
  if (uv < 8) return 'uv_high';
  if (uv < 11) return 'uv_very_high';
  return 'uv_extreme';
}

const DIRS = ['dir_n', 'dir_ne', 'dir_e', 'dir_se', 'dir_s', 'dir_sw', 'dir_w', 'dir_nw'];
export const compass = (deg) => DIRS[Math.floor((((deg % 360) + 360) % 360 + 22.5) / 45) % 8];
