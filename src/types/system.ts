export type AnimationIntensity = 'reduzida' | 'suave' | 'normal' | 'intensa';
export type InterfaceDensity = 'compacta' | 'completa';

export interface InternetShortcut {
  id: string;
  label: string;
  url: string;
  category: string;
}

export interface PersonalizationSettings {
  animationIntensity: AnimationIntensity;
  soundEffectsEnabled: boolean;
  interfaceDensity: InterfaceDensity;
  customCity: string;
  shortcuts: InternetShortcut[];
}

export interface RealSystemStatus {
  dateFormatted: string;
  timeFormatted: string;
  weekdayFormatted: string;
  batterySupported: boolean;
  batteryLevel: number | null;
  batteryCharging: boolean | null;
  storageSupported: boolean;
  storageUsedMb: number | null;
  storageTotalMb: number | null;
  storageAvailableMb: number | null;
  online: boolean;
  connectionType: string | null;
  downlinkMbps: number | null;
  cpuCores: number;
  deviceMemoryGb: number | null;
  platform: string;
}

export interface HourlyRainForecastItem {
  timeIso: string;
  hourLabel: string;
  temperatureC: number;
  apparentTemperatureC: number;
  rainProbabilityPercent: number;
  precipitationMm: number;
  weatherCode: number;
  conditionLabel: string;
}

export interface DailyForecastItem {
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
  tomorrow: DailyForecastItem | null;
  weekend: DailyForecastItem[];
  motorcycleAdvisory: string;
}

export interface AtmosphericData {
  city: string;
  latitude?: number;
  longitude?: number;
  timezone?: string;
  temperatureC: number | null;
  apparentTemperatureC: number | null;
  humidityPercent: number | null;
  windSpeedKmh: number | null;
  pressureHpa: number | null;
  precipitationMm?: number | null;
  rainProbabilityPercent?: number | null;
  weatherCode?: number;
  conditionLabel: string;
  isRainingNow?: boolean;
  hourlyRainForecast?: HourlyRainForecastItem[];
  dailyForecast?: DailyForecastItem[];
  rainSummary?: RainForecastSummary;
  provider?: 'OpenWeather' | 'Open-Meteo';
  cached?: boolean;
  cacheAgeSeconds?: number;
  cacheExpiresAt?: string;
  updatedAt: string;
}

export interface CalendarEventItem {
  id: string;
  title: string;
  dateIso: string;
  dateLabel: string;
  startTime: string;
  endTime: string;
  timeRangeLabel: string;
  isAllDay: boolean;
  description: string | null;
  location: string | null;
  status: string;
}

export interface CalendarQueryPayload {
  connected: boolean;
  calendarLabel: string;
  rangeLabel: string;
  timeZone: string;
  timeMin: string;
  timeMax: string;
  events: CalendarEventItem[];
  totalCount: number;
  fetchedAt: string;
}

export interface CalendarConnectionUiState {
  connected: boolean;
  loading: boolean;
  calendarLabel: string;
  accountEmail: string | null;
  error: string | null;
  expired: boolean;
  scope: string;
}
