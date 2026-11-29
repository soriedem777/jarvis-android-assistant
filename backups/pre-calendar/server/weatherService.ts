import { FunctionDeclaration, Type } from '@google/genai';

export interface HourlyRainPoint {
  timeIso: string;
  hourLabel: string;
  temperatureC: number;
  apparentTemperatureC: number;
  rainProbabilityPercent: number;
  precipitationMm: number;
  weatherCode: number;
  conditionLabel: string;
}

export interface DailyWeatherPoint {
  dateIso: string;
  weekdayLabel: string;
  dateLabel: string;
  tempMinC: number;
  tempMaxC: number;
  rainProbabilityMaxPercent: number;
  precipitationSumMm: number;
  weatherCode: number;
  conditionLabel: string;
}

export interface RainForecastSummary {
  willRainToday: boolean;
  firstRainWindowToday: {
    hourLabel: string;
    probabilityPercent: number;
    precipitationMm: number;
    conditionLabel: string;
  } | null;
  peakRainTodayPercent: number;
  totalRainTodayMm: number;
  next24hPeakRainPercent: number;
  next24hTotalRainMm: number;
  tomorrow: DailyWeatherPoint | null;
  weekend: DailyWeatherPoint[];
  motorcycleAdvisory: string;
}

export interface WeatherForecastPayload {
  city: string;
  latitude: number;
  longitude: number;
  timezone: string;
  temperatureC: number | null;
  apparentTemperatureC: number | null;
  humidityPercent: number | null;
  windSpeedKmh: number | null;
  pressureHpa: number | null;
  precipitationMm: number | null;
  rainProbabilityPercent: number | null;
  weatherCode: number;
  conditionLabel: string;
  isRainingNow: boolean;
  hourlyRainForecast: HourlyRainPoint[];
  dailyForecast: DailyWeatherPoint[];
  rainSummary: RainForecastSummary;
  provider: 'OpenWeather' | 'Open-Meteo';
  cached: boolean;
  cacheAgeSeconds: number;
  cacheExpiresAt: string;
  updatedAt: string;
}

export interface DeviceLocationHint {
  lat?: number;
  lon?: number;
  city?: string;
  permissionGranted?: boolean;
}

export class WeatherServiceError extends Error {
  code: 'LOCATION_REQUIRED' | 'CITY_NOT_FOUND' | 'NETWORK_ERROR' | 'API_UNAVAILABLE';
  statusCode: number;

  constructor(
    code: 'LOCATION_REQUIRED' | 'CITY_NOT_FOUND' | 'NETWORK_ERROR' | 'API_UNAVAILABLE',
    message: string,
    statusCode = 502
  ) {
    super(message);
    this.code = code;
    this.statusCode = statusCode;
  }
}

const WEATHER_CACHE_TTL_MS = 10 * 60 * 1000; // 10 minutos
const GEO_CACHE_TTL_MS = 24 * 60 * 60 * 1000; // 24 horas
const REQUEST_TIMEOUT_MS = 8500;

interface CacheEntry<T> {
  value: T;
  createdAt: number;
  expiresAt: number;
}

const weatherCache = new Map<string, CacheEntry<WeatherForecastPayload>>();
const geoCache = new Map<string, CacheEntry<{ lat: number; lon: number; label: string }>>();

export const weatherFunctionDeclaration: FunctionDeclaration = {
  name: 'get_weather_forecast',
  description:
    'Consulta dados meteorológicos REAIS e atualizados (temperatura atual, sensação térmica, umidade, vento, probabilidade de chuva por hora, volume previsto em mm e previsão para amanhã e próximos 7 dias). Use SEMPRE que o usuário perguntar sobre clima, chuva hoje, horário da chuva, amanhã, fim de semana ou se pode sair de moto sem pegar chuva.',
  parameters: {
    type: Type.OBJECT,
    properties: {
      city: {
        type: Type.STRING,
        description:
          'Nome da cidade (ex: "São Paulo", "Curitiba", "Rio de Janeiro") somente se o usuário mencionou uma cidade específica. Se o usuário perguntar sobre "aqui", "hoje", "amanhã" sem citar cidade, omita este parâmetro para usar a localização autorizada do dispositivo.',
      },
      latitude: {
        type: Type.NUMBER,
        description: 'Latitude opcional caso explicitamente fornecida.',
      },
      longitude: {
        type: Type.NUMBER,
        description: 'Longitude opcional caso explicitamente fornecida.',
      },
      timeframe: {
        type: Type.STRING,
        description:
          'Recorte temporal da dúvida: "current", "today_hourly", "tomorrow", "weekend" ou "week".',
      },
    },
  },
};

export function decodeWmoWeatherCode(code: number): string {
  if (code === 0) return 'Céu limpo';
  if (code === 1) return 'Predominantemente limpo';
  if (code === 2) return 'Parcialmente nublado';
  if (code === 3) return 'Nublado';
  if (code === 45 || code === 48) return 'Neblina';
  if (code >= 51 && code <= 55) return 'Garoa';
  if (code >= 56 && code <= 57) return 'Garoa congelante';
  if (code === 61) return 'Chuva fraca';
  if (code === 63) return 'Chuva moderada';
  if (code >= 65 && code <= 67) return 'Chuva forte';
  if (code >= 71 && code <= 77) return 'Neve / Granizo';
  if (code >= 80 && code <= 82) return 'Pancadas de chuva';
  if (code >= 95) return 'Tempestade';
  return 'Condições variáveis';
}

function getOpenWeatherKey(): string | null {
  const key = process.env.OPENWEATHER_API_KEY?.trim();
  if (!key || key === 'MY_OPENWEATHER_API_KEY') return null;
  return key;
}

async function fetchWithTimeout(url: string): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    return await fetch(url, { signal: controller.signal });
  } catch (err: any) {
    if (err?.name === 'AbortError') {
      throw new WeatherServiceError(
        'NETWORK_ERROR',
        'Tempo limite esgotado ao consultar o serviço meteorológico externo.',
        504
      );
    }
    throw new WeatherServiceError(
      'NETWORK_ERROR',
      'Sem conectividade com o serviço meteorológico externo.',
      502
    );
  } finally {
    clearTimeout(timer);
  }
}

async function resolveCityCoordinates(cityName: string): Promise<{ lat: number; lon: number; label: string }> {
  const normalizedKey = cityName.trim().toLowerCase();
  const cachedGeo = geoCache.get(normalizedKey);
  if (cachedGeo && cachedGeo.expiresAt > Date.now()) {
    return cachedGeo.value;
  }

  const owKey = getOpenWeatherKey();
  if (owKey) {
    try {
      const owGeoUrl = `https://api.openweathermap.org/geo/1.0/direct?q=${encodeURIComponent(
        cityName
      )}&limit=1&appid=${encodeURIComponent(owKey)}`;
      const resp = await fetchWithTimeout(owGeoUrl);
      if (resp.ok) {
        const list = (await resp.json()) as any[];
        if (Array.isArray(list) && list[0]) {
          const item = list[0];
          const label = [item.local_names?.pt || item.name, item.state, item.country]
            .filter(Boolean)
            .slice(0, 2)
            .join(', ');
          const resolved = { lat: Number(item.lat), lon: Number(item.lon), label };
          geoCache.set(normalizedKey, {
            value: resolved,
            createdAt: Date.now(),
            expiresAt: Date.now() + GEO_CACHE_TTL_MS,
          });
          return resolved;
        }
      }
    } catch {
      // Fallback para Open-Meteo Geocoding
    }
  }

  const geoUrl = `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(
    cityName
  )}&count=1&language=pt&format=json`;
  const geoResp = await fetchWithTimeout(geoUrl);
  if (!geoResp.ok) {
    throw new WeatherServiceError(
      'API_UNAVAILABLE',
      'Serviço de geocodificação de cidades temporariamente indisponível.',
      502
    );
  }

  const geoData = (await geoResp.json()) as any;
  const hit = geoData?.results?.[0];
  if (!hit) {
    throw new WeatherServiceError(
      'CITY_NOT_FOUND',
      `Não foi possível localizar a cidade "${cityName}". Verifique a grafia ou informe estado/país.`,
      404
    );
  }

  const label = `${hit.name}${hit.admin1 ? `, ${hit.admin1}` : ''}`;
  const resolved = { lat: Number(hit.latitude), lon: Number(hit.longitude), label };
  geoCache.set(normalizedKey, {
    value: resolved,
    createdAt: Date.now(),
    expiresAt: Date.now() + GEO_CACHE_TTL_MS,
  });
  return resolved;
}

async function reverseGeocodeLabel(lat: number, lon: number): Promise<string | null> {
  const owKey = getOpenWeatherKey();
  if (owKey) {
    try {
      const url = `https://api.openweathermap.org/geo/1.0/reverse?lat=${lat}&lon=${lon}&limit=1&appid=${encodeURIComponent(
        owKey
      )}`;
      const resp = await fetchWithTimeout(url);
      if (resp.ok) {
        const list = (await resp.json()) as any[];
        if (list?.[0]?.name) {
          return `${list[0].local_names?.pt || list[0].name}${list[0].state ? `, ${list[0].state}` : ''}`;
        }
      }
    } catch {
      // Continua para OpenStreetMap Nominatim / fallback coordenadas
    }
  }

  try {
    const controller = new AbortController();
    const t = setTimeout(() => controller.abort(), 3500);
    const nomResp = await fetch(
      `https://nominatim.openstreetmap.org/reverse?lat=${lat}&lon=${lon}&format=json&accept-language=pt-BR`,
      {
        signal: controller.signal,
        headers: { 'User-Agent': 'jarvis-android-assistant/1.0' },
      }
    );
    clearTimeout(t);
    if (nomResp.ok) {
      const nom = (await nomResp.json()) as any;
      const addr = nom?.address || {};
      const city = addr.city || addr.town || addr.village || addr.municipality;
      const state = addr.state;
      if (city) return `${city}${state ? `, ${state}` : ''}`;
    }
  } catch {
    // Opcional
  }

  return null;
}

function buildRainSummary(
  hourly: HourlyRainPoint[],
  daily: DailyWeatherPoint[],
  currentPrecipMm: number,
  currentWindKmh: number | null,
  currentDateIso: string
): RainForecastSummary {
  const todayHourly = hourly.filter((h) => h.timeIso.startsWith(currentDateIso));
  const next24Hourly = hourly.slice(0, 24);

  const firstRainWindow =
    todayHourly.find((h) => h.rainProbabilityPercent >= 40 || h.precipitationMm >= 0.2) || null;
  const peakRainToday = todayHourly.reduce(
    (max, h) => Math.max(max, h.rainProbabilityPercent),
    daily[0]?.rainProbabilityMaxPercent ?? 0
  );
  const totalRainToday = Number(
    todayHourly.reduce((sum, h) => sum + h.precipitationMm, 0).toFixed(1)
  );
  const next24hPeak = next24Hourly.reduce((max, h) => Math.max(max, h.rainProbabilityPercent), 0);
  const next24hTotal = Number(
    next24Hourly.reduce((sum, h) => sum + h.precipitationMm, 0).toFixed(1)
  );

  const willRainToday =
    currentPrecipMm >= 0.2 ||
    peakRainToday >= 40 ||
    todayHourly.some((h) => h.precipitationMm >= 0.2);

  const tomorrow = daily[1] ?? null;
  const weekend = daily.filter((d) => {
    const lower = d.weekdayLabel.toLowerCase();
    return lower.includes('sábado') || lower.includes('sabado') || lower.includes('domingo');
  });

  const next6Hours = hourly.slice(0, 6);
  const rainSoon = next6Hours.find((h) => h.rainProbabilityPercent >= 45 || h.precipitationMm >= 0.2);

  let motorcycleAdvisory: string;
  if (currentPrecipMm >= 0.2) {
    motorcycleAdvisory = `Chuva registrada neste momento (${currentPrecipMm.toFixed(
      1
    )} mm). Não é recomendável sair de moto sem capa de chuva.`;
  } else if (rainSoon) {
    motorcycleAdvisory = `Atenção para sair de moto: há ${rainSoon.rainProbabilityPercent}% de chance de chuva por volta das ${rainSoon.hourLabel} (${rainSoon.precipitationMm.toFixed(
      1
    )} mm previstos).`;
  } else if (next6Hours.some((h) => h.rainProbabilityPercent >= 30)) {
    const maxNext6 = Math.max(...next6Hours.map((h) => h.rainProbabilityPercent));
    motorcycleAdvisory = `Risco moderado de chuva leve nas próximas horas (pico de ${maxNext6}%), porém sem volume expressivo confirmado no momento.`;
  } else if ((currentWindKmh ?? 0) >= 35) {
    motorcycleAdvisory = `Sem chuva prevista nas próximas 6 horas, mas há rajadas/vento forte (${currentWindKmh} km/h) que exigem cautela na pilotagem.`;
  } else {
    const maxNext6 = next6Hours.reduce((m, h) => Math.max(m, h.rainProbabilityPercent), 0);
    motorcycleAdvisory = `Condições favoráveis para sair de moto nas próximas 6 horas (probabilidade máxima de chuva de ${maxNext6}%).`;
  }

  return {
    willRainToday,
    firstRainWindowToday: firstRainWindow
      ? {
          hourLabel: firstRainWindow.hourLabel,
          probabilityPercent: firstRainWindow.rainProbabilityPercent,
          precipitationMm: firstRainWindow.precipitationMm,
          conditionLabel: firstRainWindow.conditionLabel,
        }
      : null,
    peakRainTodayPercent: peakRainToday,
    totalRainTodayMm: totalRainToday,
    next24hPeakRainPercent: next24hPeak,
    next24hTotalRainMm: next24hTotal,
    tomorrow,
    weekend,
    motorcycleAdvisory,
  };
}

function formatWeekdayPtBr(dateIso: string): string {
  const [y, m, d] = dateIso.split('-').map(Number);
  const dt = new Date(Date.UTC(y, (m || 1) - 1, d || 1, 12, 0, 0));
  return new Intl.DateTimeFormat('pt-BR', { weekday: 'long', timeZone: 'UTC' }).format(dt);
}

function formatShortDatePtBr(dateIso: string): string {
  const [, m, d] = dateIso.split('-');
  return `${d}/${m}`;
}

async function fetchFromOpenWeather(
  lat: number,
  lon: number,
  resolvedCityLabel: string,
  owKey: string
): Promise<Omit<WeatherForecastPayload, 'cached' | 'cacheAgeSeconds' | 'cacheExpiresAt'>> {
  const currentUrl = `https://api.openweathermap.org/data/2.5/weather?lat=${lat}&lon=${lon}&units=metric&lang=pt_br&appid=${encodeURIComponent(
    owKey
  )}`;
  const forecastUrl = `https://api.openweathermap.org/data/2.5/forecast?lat=${lat}&lon=${lon}&units=metric&lang=pt_br&appid=${encodeURIComponent(
    owKey
  )}`;

  const [curResp, fcResp] = await Promise.all([fetchWithTimeout(currentUrl), fetchWithTimeout(forecastUrl)]);
  if (!curResp.ok || !fcResp.ok) {
    throw new WeatherServiceError(
      'API_UNAVAILABLE',
      `OpenWeather respondeu com status ${curResp.status}/${fcResp.status}.`,
      502
    );
  }

  const cur = (await curResp.json()) as any;
  const fc = (await fcResp.json()) as any;
  const tzOffsetSec = Number(fc?.city?.timezone ?? cur?.timezone ?? 0);

  const toLocalParts = (unixSec: number) => {
    const d = new Date((unixSec + tzOffsetSec) * 1000);
    const iso = d.toISOString();
    return {
      dateIso: iso.slice(0, 10),
      timeIso: iso.slice(0, 16),
      hourLabel: iso.slice(11, 16),
    };
  };

  const nowParts = toLocalParts(Math.floor(Date.now() / 1000));
  const list: any[] = Array.isArray(fc?.list) ? fc.list : [];

  const hourlyRainForecast: HourlyRainPoint[] = list.slice(0, 16).map((item) => {
    const p = toLocalParts(Number(item.dt));
    const desc = String(item.weather?.[0]?.description || 'Estável');
    const capitalizedDesc = desc.charAt(0).toUpperCase() + desc.slice(1);
    return {
      timeIso: p.timeIso,
      hourLabel: p.hourLabel,
      temperatureC: Number((item.main?.temp ?? 0).toFixed(1)),
      apparentTemperatureC: Number((item.main?.feels_like ?? item.main?.temp ?? 0).toFixed(1)),
      rainProbabilityPercent: Math.round((Number(item.pop ?? 0)) * 100),
      precipitationMm: Number((Number(item.rain?.['3h'] ?? 0) / 3).toFixed(1)),
      weatherCode: Number(item.weather?.[0]?.id ?? 800),
      conditionLabel: capitalizedDesc,
    };
  });

  // Agrupa blocos de 3h por dia para construir previsão diária de 5 dias
  const byDay = new Map<string, any[]>();
  for (const item of list) {
    const p = toLocalParts(Number(item.dt));
    const arr = byDay.get(p.dateIso) || [];
    arr.push(item);
    byDay.set(p.dateIso, arr);
  }

  const dailyForecast: DailyWeatherPoint[] = Array.from(byDay.entries())
    .slice(0, 6)
    .map(([dateIso, items]) => {
      const temps = items.map((it) => Number(it.main?.temp ?? 0));
      const pops = items.map((it) => Math.round(Number(it.pop ?? 0) * 100));
      const rainSum = items.reduce((s, it) => s + Number(it.rain?.['3h'] ?? 0), 0);
      const mid = items[Math.floor(items.length / 2)] || items[0];
      const desc = String(mid?.weather?.[0]?.description || 'Variável');
      return {
        dateIso,
        weekdayLabel: formatWeekdayPtBr(dateIso),
        dateLabel: formatShortDatePtBr(dateIso),
        tempMinC: Number(Math.min(...temps).toFixed(1)),
        tempMaxC: Number(Math.max(...temps).toFixed(1)),
        rainProbabilityMaxPercent: Math.max(...pops, 0),
        precipitationSumMm: Number(rainSum.toFixed(1)),
        weatherCode: Number(mid?.weather?.[0]?.id ?? 800),
        conditionLabel: desc.charAt(0).toUpperCase() + desc.slice(1),
      };
    });

  const currentPrecip = Number(cur?.rain?.['1h'] ?? cur?.rain?.['3h'] ?? 0);
  const currentWindKmh = cur?.wind?.speed !== undefined ? Number((cur.wind.speed * 3.6).toFixed(1)) : null;
  const currentDesc = String(cur?.weather?.[0]?.description || 'Estável');
  const currentCondition = currentDesc.charAt(0).toUpperCase() + currentDesc.slice(1);
  const cityTitle = resolvedCityLabel || (cur?.name ? String(cur.name) : `Lat ${lat.toFixed(2)}, Lon ${lon.toFixed(2)}`);

  return {
    city: cityTitle,
    latitude: lat,
    longitude: lon,
    timezone: `UTC${tzOffsetSec >= 0 ? '+' : ''}${Math.round(tzOffsetSec / 3600)}`,
    temperatureC: cur?.main?.temp !== undefined ? Number(cur.main.temp.toFixed(1)) : null,
    apparentTemperatureC: cur?.main?.feels_like !== undefined ? Number(cur.main.feels_like.toFixed(1)) : null,
    humidityPercent: cur?.main?.humidity ?? null,
    windSpeedKmh: currentWindKmh,
    pressureHpa: cur?.main?.pressure ?? null,
    precipitationMm: Number(currentPrecip.toFixed(1)),
    rainProbabilityPercent: hourlyRainForecast[0]?.rainProbabilityPercent ?? (currentPrecip > 0 ? 100 : 0),
    weatherCode: Number(cur?.weather?.[0]?.id ?? 800),
    conditionLabel: currentCondition,
    isRainingNow: currentPrecip > 0.1 || Number(cur?.weather?.[0]?.id ?? 800) < 700,
    hourlyRainForecast,
    dailyForecast,
    rainSummary: buildRainSummary(hourlyRainForecast, dailyForecast, currentPrecip, currentWindKmh, nowParts.dateIso),
    provider: 'OpenWeather',
    updatedAt: new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
  };
}

async function fetchFromOpenMeteo(
  lat: number,
  lon: number,
  resolvedCityLabel: string
): Promise<Omit<WeatherForecastPayload, 'cached' | 'cacheAgeSeconds' | 'cacheExpiresAt'>> {
  const url =
    `https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lon}` +
    `&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,surface_pressure` +
    `&hourly=temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code` +
    `&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,precipitation_probability_max` +
    `&forecast_days=7&timezone=auto`;

  const resp = await fetchWithTimeout(url);
  if (!resp.ok) {
    throw new WeatherServiceError(
      'API_UNAVAILABLE',
      `Serviço Open-Meteo indisponível (HTTP ${resp.status}).`,
      502
    );
  }

  const data = (await resp.json()) as any;
  const current = data.current || {};
  const hourly = data.hourly || {};
  const daily = data.daily || {};

  const currentIso = String(current.time || new Date().toISOString().slice(0, 16));
  const currentDateIso = currentIso.slice(0, 10);
  const currentHourPrefix = currentIso.slice(0, 13);

  const times: string[] = Array.isArray(hourly.time) ? hourly.time : [];
  let startIdx = times.findIndex((t) => t.startsWith(currentHourPrefix));
  if (startIdx < 0) startIdx = 0;

  const hourlyRainForecast: HourlyRainPoint[] = times
    .slice(startIdx, startIdx + 24)
    .map((timeIso, offset) => {
      const idx = startIdx + offset;
      const code = Number(hourly.weather_code?.[idx] ?? 0);
      return {
        timeIso,
        hourLabel: timeIso.slice(11, 16),
        temperatureC: Number((hourly.temperature_2m?.[idx] ?? 0).toFixed(1)),
        apparentTemperatureC: Number((hourly.apparent_temperature?.[idx] ?? 0).toFixed(1)),
        rainProbabilityPercent: Math.round(Number(hourly.precipitation_probability?.[idx] ?? 0)),
        precipitationMm: Number(Number(hourly.precipitation?.[idx] ?? 0).toFixed(1)),
        weatherCode: code,
        conditionLabel: decodeWmoWeatherCode(code),
      };
    });

  const dailyDates: string[] = Array.isArray(daily.time) ? daily.time : [];
  const dailyForecast: DailyWeatherPoint[] = dailyDates.slice(0, 7).map((dateIso, idx) => {
    const code = Number(daily.weather_code?.[idx] ?? 0);
    return {
      dateIso,
      weekdayLabel: formatWeekdayPtBr(dateIso),
      dateLabel: formatShortDatePtBr(dateIso),
      tempMinC: Number(Number(daily.temperature_2m_min?.[idx] ?? 0).toFixed(1)),
      tempMaxC: Number(Number(daily.temperature_2m_max?.[idx] ?? 0).toFixed(1)),
      rainProbabilityMaxPercent: Math.round(Number(daily.precipitation_probability_max?.[idx] ?? 0)),
      precipitationSumMm: Number(Number(daily.precipitation_sum?.[idx] ?? 0).toFixed(1)),
      weatherCode: code,
      conditionLabel: decodeWmoWeatherCode(code),
    };
  });

  const currentPrecip = Number(Number(current.precipitation ?? 0).toFixed(1));
  const currentWind = current.wind_speed_10m !== undefined ? Number(current.wind_speed_10m) : null;
  const currentCode = Number(current.weather_code ?? 0);

  return {
    city: resolvedCityLabel || `Lat ${lat.toFixed(2)}, Lon ${lon.toFixed(2)}`,
    latitude: lat,
    longitude: lon,
    timezone: String(data.timezone || 'auto'),
    temperatureC: current.temperature_2m ?? null,
    apparentTemperatureC: current.apparent_temperature ?? null,
    humidityPercent: current.relative_humidity_2m ?? null,
    windSpeedKmh: currentWind,
    pressureHpa: current.surface_pressure ?? null,
    precipitationMm: currentPrecip,
    rainProbabilityPercent: hourlyRainForecast[0]?.rainProbabilityPercent ?? 0,
    weatherCode: currentCode,
    conditionLabel: decodeWmoWeatherCode(currentCode),
    isRainingNow: currentPrecip > 0.1 || [51, 53, 55, 61, 63, 65, 80, 81, 82, 95, 96, 99].includes(currentCode),
    hourlyRainForecast,
    dailyForecast,
    rainSummary: buildRainSummary(
      hourlyRainForecast,
      dailyForecast,
      currentPrecip,
      currentWind,
      currentDateIso
    ),
    provider: 'Open-Meteo',
    updatedAt: new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
  };
}

export async function getWeatherForecast(params: {
  lat?: number;
  lon?: number;
  city?: string;
  bypassCache?: boolean;
}): Promise<WeatherForecastPayload> {
  let targetLat = typeof params.lat === 'number' && Number.isFinite(params.lat) ? params.lat : NaN;
  let targetLon = typeof params.lon === 'number' && Number.isFinite(params.lon) ? params.lon : NaN;
  let resolvedCity = typeof params.city === 'string' ? params.city.trim() : '';

  if ((Number.isNaN(targetLat) || Number.isNaN(targetLon)) && resolvedCity) {
    const geo = await resolveCityCoordinates(resolvedCity);
    targetLat = geo.lat;
    targetLon = geo.lon;
    resolvedCity = geo.label;
  }

  if (Number.isNaN(targetLat) || Number.isNaN(targetLon)) {
    throw new WeatherServiceError(
      'LOCATION_REQUIRED',
      'Localização do dispositivo não autorizada e nenhuma cidade foi informada. Autorize o GPS ou informe a cidade.',
      400
    );
  }

  const cacheKey = `${targetLat.toFixed(2)},${targetLon.toFixed(2)}`;
  const now = Date.now();
  const hit = !params.bypassCache ? weatherCache.get(cacheKey) : undefined;
  if (hit && hit.expiresAt > now) {
    return {
      ...hit.value,
      cached: true,
      cacheAgeSeconds: Math.round((now - hit.createdAt) / 1000),
      cacheExpiresAt: new Date(hit.expiresAt).toLocaleTimeString('pt-BR', {
        hour: '2-digit',
        minute: '2-digit',
      }),
    };
  }

  if (!resolvedCity) {
    resolvedCity = (await reverseGeocodeLabel(targetLat, targetLon)) || '';
  }

  let fresh: Omit<WeatherForecastPayload, 'cached' | 'cacheAgeSeconds' | 'cacheExpiresAt'> | null = null;
  const owKey = getOpenWeatherKey();
  if (owKey) {
    try {
      fresh = await fetchFromOpenWeather(targetLat, targetLon, resolvedCity, owKey);
    } catch (err) {
      console.warn('[JARVIS Weather] OpenWeather indisponível, recorrendo ao Open-Meteo:', err);
    }
  }

  if (!fresh) {
    fresh = await fetchFromOpenMeteo(targetLat, targetLon, resolvedCity);
  }

  const expiresAt = now + WEATHER_CACHE_TTL_MS;
  const stored: WeatherForecastPayload = {
    ...fresh,
    cached: false,
    cacheAgeSeconds: 0,
    cacheExpiresAt: new Date(expiresAt).toLocaleTimeString('pt-BR', {
      hour: '2-digit',
      minute: '2-digit',
    }),
  };

  weatherCache.set(cacheKey, {
    value: stored,
    createdAt: now,
    expiresAt,
  });

  return stored;
}

export async function executeWeatherToolCall(
  args: Record<string, any> | undefined,
  fallbackLocation?: DeviceLocationHint
): Promise<{ ok: boolean; weather?: WeatherForecastPayload; error?: string; code?: string }> {
  const requestedCity = typeof args?.city === 'string' && args.city.trim() ? args.city.trim() : '';
  const explicitLat = typeof args?.latitude === 'number' && Number.isFinite(args.latitude) ? args.latitude : undefined;
  const explicitLon = typeof args?.longitude === 'number' && Number.isFinite(args.longitude) ? args.longitude : undefined;

  const useFallbackCoords = !requestedCity && explicitLat === undefined && explicitLon === undefined;
  const lat = explicitLat ?? (useFallbackCoords ? fallbackLocation?.lat : undefined);
  const lon = explicitLon ?? (useFallbackCoords ? fallbackLocation?.lon : undefined);
  const city = requestedCity || (lat === undefined || lon === undefined ? fallbackLocation?.city?.trim() : '');

  try {
    const weather = await getWeatherForecast({ lat, lon, city });
    return { ok: true, weather };
  } catch (err: any) {
    const code = err instanceof WeatherServiceError ? err.code : 'API_UNAVAILABLE';
    const message =
      err?.message || 'Não foi possível consultar os dados meteorológicos no momento.';
    console.warn(`[JARVIS Weather Tool] Falha (${code}): ${message}`);
    return { ok: false, code, error: message };
  }
}
