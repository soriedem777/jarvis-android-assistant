import crypto from 'crypto';
import { FunctionDeclaration, Type } from '@google/genai';

export const CALENDAR_READONLY_SCOPE = 'https://www.googleapis.com/auth/calendar.events.readonly';
export const TARGET_CALENDAR_GCP_PROJECT_ID = 'pivotal-myth-399017';
const LEGACY_APPLET_CLIENT_PREFIX = '65547618706-';
const CALENDAR_API_BASE = 'https://www.googleapis.com/calendar/v3/calendars/primary/events';
const GOOGLE_TOKEN_URL = 'https://oauth2.googleapis.com/token';
const GOOGLE_REVOKE_URL = 'https://oauth2.googleapis.com/revoke';
const REQUEST_TIMEOUT_MS = 10_000;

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

export type CalendarErrorCode =
  | 'OAUTH_NOT_CONFIGURED'
  | 'INVALID_CODE'
  | 'NOT_CONNECTED'
  | 'AUTH_EXPIRED'
  | 'PERMISSION_DENIED'
  | 'NETWORK_ERROR'
  | 'API_UNAVAILABLE';

export class CalendarServiceError extends Error {
  code: CalendarErrorCode;
  statusCode: number;
  missingRequirements?: string[];

  constructor(
    code: CalendarErrorCode,
    message: string,
    statusCode = 502,
    missingRequirements?: string[]
  ) {
    super(message);
    this.code = code;
    this.statusCode = statusCode;
    this.missingRequirements = missingRequirements;
  }
}

interface EncryptedBlob {
  iv: string;
  tag: string;
  cipherText: string;
}

interface CalendarSessionRecord {
  sessionId: string;
  accessTokenEnc: EncryptedBlob;
  refreshTokenEnc?: EncryptedBlob;
  expiresAt: number;
  scope: string;
  calendarLabel: string;
  createdAt: number;
  updatedAt: number;
}

// Chave simétrica mantida exclusivamente em memória/process.env para cifrar tokens OAuth em RAM (sem gravar arquivos locais no Cloud Run).
const sessionEncryptionKey: Buffer = (() => {
  const envKey = process.env.CALENDAR_TOKEN_ENCRYPTION_KEY?.trim();
  if (envKey) {
    return crypto.createHash('sha256').update(envKey).digest();
  }
  return crypto.randomBytes(32);
})();

const calendarSessions = new Map<string, CalendarSessionRecord>();

function encryptToken(plain: string): EncryptedBlob {
  const iv = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', sessionEncryptionKey, iv);
  const encrypted = Buffer.concat([cipher.update(plain, 'utf8'), cipher.final()]);
  const tag = cipher.getAuthTag();
  return {
    iv: iv.toString('base64'),
    tag: tag.toString('base64'),
    cipherText: encrypted.toString('base64'),
  };
}

function decryptToken(blob: EncryptedBlob): string {
  const decipher = crypto.createDecipheriv(
    'aes-256-gcm',
    sessionEncryptionKey,
    Buffer.from(blob.iv, 'base64')
  );
  decipher.setAuthTag(Buffer.from(blob.tag, 'base64'));
  const plain = Buffer.concat([
    decipher.update(Buffer.from(blob.cipherText, 'base64')),
    decipher.final(),
  ]);
  return plain.toString('utf8');
}

function getOAuthServerCredentials() {
  const rawClientId = process.env.GOOGLE_OAUTH_CLIENT_ID?.trim() || '';
  const clientSecret = process.env.GOOGLE_OAUTH_CLIENT_SECRET?.trim() || '';
  const usesLegacyAppletProject = rawClientId.startsWith(LEGACY_APPLET_CLIENT_PREFIX);
  return {
    rawClientId,
    clientId: usesLegacyAppletProject ? '' : rawClientId,
    clientSecret,
    usesLegacyAppletProject,
  };
}

export function getPublicCalendarOAuthConfig() {
  const { clientId, clientSecret, usesLegacyAppletProject } = getOAuthServerCredentials();
  const encryptionKeyConfigured = Boolean(process.env.CALENDAR_TOKEN_ENCRYPTION_KEY?.trim());
  const missingRequirements: string[] = [];

  if (usesLegacyAppletProject) {
    missingRequirements.push(
      `GOOGLE_OAUTH_CLIENT_ID (substitua o ID de gen-lang-client-0249290346 pelo Web Client ID de ${TARGET_CALENDAR_GCP_PROJECT_ID})`
    );
  } else if (!clientId) {
    missingRequirements.push(`GOOGLE_OAUTH_CLIENT_ID (Web Client ID do projeto ${TARGET_CALENDAR_GCP_PROJECT_ID})`);
  }

  if (!clientSecret) {
    missingRequirements.push(`GOOGLE_OAUTH_CLIENT_SECRET (Client Secret do projeto ${TARGET_CALENDAR_GCP_PROJECT_ID})`);
  }

  const offlineAccessConfigured = Boolean(clientId && clientSecret && !usesLegacyAppletProject);
  const diagnosticMessage = offlineAccessConfigured
    ? 'Configuração OAuth do backend e acesso direto Android validados para somente leitura.'
    : `Autenticação direta Android habilitada em ${TARGET_CALENDAR_GCP_PROJECT_ID} (com.stark.jarvis · somente leitura, sem exigir GOOGLE_OAUTH_CLIENT_SECRET no servidor).`;

  return {
    projectId: TARGET_CALENDAR_GCP_PROJECT_ID,
    webClientId: clientId,
    scope: CALENDAR_READONLY_SCOPE,
    webClientIdConfigured: Boolean(clientId),
    clientSecretConfigured: Boolean(clientSecret),
    encryptionKeyConfigured,
    persistenceMode: 'memory' as const,
    offlineAccessConfigured,
    androidDirectAuthSupported: true,
    androidPackageName: 'com.stark.jarvis',
    missingRequirements,
    diagnosticMessage,
  };
}

async function fetchWithTimeout(url: string, init: RequestInit): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);
  try {
    return await fetch(url, { ...init, signal: controller.signal });
  } catch (err: any) {
    if (err?.name === 'AbortError') {
      throw new CalendarServiceError(
        'NETWORK_ERROR',
        'Tempo limite esgotado ao comunicar com o Google Agenda.',
        504
      );
    }
    throw new CalendarServiceError(
      'NETWORK_ERROR',
      'Falha de conexão com os servidores do Google.',
      502
    );
  } finally {
    clearTimeout(timer);
  }
}

async function fetchPrimaryCalendarLabel(accessToken: string): Promise<string> {
  try {
    const url = `${CALENDAR_API_BASE}?maxResults=1&singleEvents=true&fields=summary`;
    const resp = await fetchWithTimeout(url, {
      headers: { Authorization: `Bearer ${accessToken}` },
    });
    if (!resp.ok) return 'Calendário Principal';
    const data = (await resp.json()) as { summary?: string };
    return data?.summary?.trim() || 'Calendário Principal';
  } catch {
    return 'Calendário Principal';
  }
}

export async function exchangeAuthCodeForSession(authCode: string): Promise<{
  sessionId: string;
  connected: true;
  calendarLabel: string;
  expiresAt: number;
  hasRefreshToken: boolean;
  scope: string;
}> {
  const cleanCode = authCode.trim();
  if (!cleanCode || cleanCode.length > 2048) {
    throw new CalendarServiceError('INVALID_CODE', 'Código de autorização inválido.', 400);
  }

  const publicConfig = getPublicCalendarOAuthConfig();
  const { clientId, clientSecret } = getOAuthServerCredentials();
  if (!publicConfig.offlineAccessConfigured || !clientId || !clientSecret) {
    throw new CalendarServiceError(
      'OAUTH_NOT_CONFIGURED',
      publicConfig.diagnosticMessage,
      503,
      publicConfig.missingRequirements
    );
  }

  const body = new URLSearchParams({
    code: cleanCode,
    client_id: clientId,
    client_secret: clientSecret,
    redirect_uri: '',
    grant_type: 'authorization_code',
  });

  const resp = await fetchWithTimeout(GOOGLE_TOKEN_URL, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: body.toString(),
  });

  const payload = (await resp.json().catch(() => ({}))) as {
    access_token?: string;
    refresh_token?: string;
    expires_in?: number;
    scope?: string;
    error?: string;
    error_description?: string;
  };

  if (!resp.ok || !payload.access_token) {
    const errDetail = payload.error_description || payload.error || `HTTP ${resp.status}`;
    throw new CalendarServiceError(
      'INVALID_CODE',
      `Não foi possível validar a autorização do Google Agenda (${errDetail}).`,
      401
    );
  }

  const grantedScope = payload.scope || CALENDAR_READONLY_SCOPE;
  if (!grantedScope.includes('calendar.events.readonly') && !grantedScope.includes('calendar.readonly')) {
    throw new CalendarServiceError(
      'PERMISSION_DENIED',
      'A permissão somente leitura do Google Agenda não foi concedida.',
      403
    );
  }

  const expiresInSec = typeof payload.expires_in === 'number' && payload.expires_in > 0 ? payload.expires_in : 3600;
  const expiresAt = Date.now() + expiresInSec * 1000;
  const calendarLabel = await fetchPrimaryCalendarLabel(payload.access_token);
  const sessionId = crypto.randomBytes(32).toString('hex');

  calendarSessions.set(sessionId, {
    sessionId,
    accessTokenEnc: encryptToken(payload.access_token),
    refreshTokenEnc: payload.refresh_token ? encryptToken(payload.refresh_token) : undefined,
    expiresAt,
    scope: CALENDAR_READONLY_SCOPE,
    calendarLabel,
    createdAt: Date.now(),
    updatedAt: Date.now(),
  });

  return {
    sessionId,
    connected: true,
    calendarLabel,
    expiresAt,
    hasRefreshToken: Boolean(payload.refresh_token),
    scope: CALENDAR_READONLY_SCOPE,
  };
}

async function refreshSessionToken(record: CalendarSessionRecord): Promise<string> {
  if (!record.refreshTokenEnc) {
    calendarSessions.delete(record.sessionId);
    throw new CalendarServiceError(
      'AUTH_EXPIRED',
      'Sua sessão do Google Agenda expirou. Toque em "Conectar Google Agenda" para renovar.',
      401
    );
  }

  const { clientId, clientSecret } = getOAuthServerCredentials();
  if (!clientId || !clientSecret) {
    throw new CalendarServiceError(
      'OAUTH_NOT_CONFIGURED',
      'Credenciais OAuth do servidor ausentes para renovar o token.',
      503
    );
  }

  const refreshToken = decryptToken(record.refreshTokenEnc);
  const body = new URLSearchParams({
    client_id: clientId,
    client_secret: clientSecret,
    refresh_token: refreshToken,
    grant_type: 'refresh_token',
  });

  const resp = await fetchWithTimeout(GOOGLE_TOKEN_URL, {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: body.toString(),
  });

  const payload = (await resp.json().catch(() => ({}))) as {
    access_token?: string;
    expires_in?: number;
    error?: string;
  };

  if (!resp.ok || !payload.access_token) {
    calendarSessions.delete(record.sessionId);
    throw new CalendarServiceError(
      'AUTH_EXPIRED',
      'A autorização do Google Agenda foi revogada ou expirou. Conecte novamente sua conta.',
      401
    );
  }

  const expiresInSec = typeof payload.expires_in === 'number' && payload.expires_in > 0 ? payload.expires_in : 3600;
  record.accessTokenEnc = encryptToken(payload.access_token);
  record.expiresAt = Date.now() + expiresInSec * 1000;
  record.updatedAt = Date.now();
  return payload.access_token;
}

export async function getCalendarSessionStatus(sessionId?: string): Promise<{
  connected: boolean;
  calendarLabel?: string;
  expiresAt?: number;
  hasRefreshToken?: boolean;
  expired?: boolean;
  scope: string;
}> {
  if (!sessionId) {
    return { connected: false, scope: CALENDAR_READONLY_SCOPE };
  }
  const record = calendarSessions.get(sessionId);
  if (!record) {
    return { connected: false, expired: true, scope: CALENDAR_READONLY_SCOPE };
  }
  if (Date.now() >= record.expiresAt - 60_000) {
    if (!record.refreshTokenEnc) {
      calendarSessions.delete(sessionId);
      return { connected: false, expired: true, scope: CALENDAR_READONLY_SCOPE };
    }
    try {
      await refreshSessionToken(record);
    } catch {
      return { connected: false, expired: true, scope: CALENDAR_READONLY_SCOPE };
    }
  }
  return {
    connected: true,
    calendarLabel: record.calendarLabel,
    expiresAt: record.expiresAt,
    hasRefreshToken: Boolean(record.refreshTokenEnc),
    scope: record.scope,
  };
}

export async function revokeCalendarSession(sessionId?: string, bearerAccessToken?: string): Promise<void> {
  let tokenToRevoke = bearerAccessToken?.trim() || '';
  if (sessionId) {
    const record = calendarSessions.get(sessionId);
    calendarSessions.delete(sessionId);
    if (record) {
      try {
        tokenToRevoke = record.refreshTokenEnc
          ? decryptToken(record.refreshTokenEnc)
          : decryptToken(record.accessTokenEnc);
      } catch {
        // Segue limpeza mesmo se não decriptar
      }
    }
  }

  if (tokenToRevoke) {
    try {
      const body = new URLSearchParams({ token: tokenToRevoke });
      await fetchWithTimeout(GOOGLE_REVOKE_URL, {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
        body: body.toString(),
      });
    } catch {
      // Mesmo se o Google já tiver revogado o token, sessão local foi encerrada
    }
  }
}

export interface CalendarAuthContext {
  sessionId?: string;
  bearerAccessToken?: string;
  timeZone?: string;
}

async function resolveAccessToken(auth: CalendarAuthContext): Promise<{
  accessToken: string;
  record?: CalendarSessionRecord;
}> {
  if (auth.sessionId) {
    const record = calendarSessions.get(auth.sessionId);
    if (!record) {
      throw new CalendarServiceError(
        'NOT_CONNECTED',
        'Google Agenda não está conectado ou a sessão expirou. Toque em "Conectar Google Agenda".',
        401
      );
    }
    if (Date.now() >= record.expiresAt - 60_000) {
      const refreshed = await refreshSessionToken(record);
      return { accessToken: refreshed, record };
    }
    return { accessToken: decryptToken(record.accessTokenEnc), record };
  }

  if (auth.bearerAccessToken?.trim()) {
    return { accessToken: auth.bearerAccessToken.trim() };
  }

  throw new CalendarServiceError(
    'NOT_CONNECTED',
    'Conta do Google Agenda não conectada. Toque em "Conectar Google Agenda" para autorizar a leitura.',
    401
  );
}

function sanitizeTimeZone(tz?: string): string {
  const candidate = (tz || '').trim() || 'America/Sao_Paulo';
  try {
    Intl.DateTimeFormat('en-US', { timeZone: candidate });
    return candidate;
  } catch {
    return 'America/Sao_Paulo';
  }
}

function getDatePartsInTimeZone(date: Date, timeZone: string): { year: number; month: number; day: number; weekday: number } {
  const fmt = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    weekday: 'short',
  });
  const parts = fmt.formatToParts(date);
  const year = Number(parts.find((p) => p.type === 'year')?.value || '2026');
  const month = Number(parts.find((p) => p.type === 'month')?.value || '1');
  const day = Number(parts.find((p) => p.type === 'day')?.value || '1');
  const wdStr = (parts.find((p) => p.type === 'weekday')?.value || 'Mon').toLowerCase();
  const weekdayMap: Record<string, number> = {
    sun: 0,
    mon: 1,
    tue: 2,
    wed: 3,
    thu: 4,
    fri: 5,
    sat: 6,
  };
  return { year, month, day, weekday: weekdayMap[wdStr.slice(0, 3)] ?? 1 };
}

function addDaysToYmd(ymd: { year: number; month: number; day: number }, deltaDays: number): string {
  const dt = new Date(Date.UTC(ymd.year, ymd.month - 1, ymd.day + deltaDays));
  const y = dt.getUTCFullYear();
  const m = String(dt.getUTCMonth() + 1).padStart(2, '0');
  const d = String(dt.getUTCDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function getTimeZoneOffsetString(date: Date, timeZone: string): string {
  try {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone,
      timeZoneName: 'longOffset',
    }).formatToParts(date);
    const offsetRaw = parts.find((p) => p.type === 'timeZoneName')?.value || 'GMT-03:00';
    if (offsetRaw === 'GMT' || offsetRaw === 'UTC') return 'Z';
    const match = offsetRaw.match(/GMT([+-]\d{2}:\d{2})/);
    return match ? match[1] : '-03:00';
  } catch {
    return '-03:00';
  }
}

function normalizePt(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

export function resolveDateWindow(
  params: { dateQuery?: string; startDateIso?: string; endDateIso?: string },
  timeZone: string
): { startYmd: string; endYmd: string; timeMin: string; timeMax: string; rangeLabel: string } {
  const now = new Date();
  const today = getDatePartsInTimeZone(now, timeZone);
  const todayStr = addDaysToYmd(today, 0);
  let startYmd = todayStr;
  let endYmd = todayStr;
  let rangeLabel = 'Hoje';

  const isoRegex = /^\d{4}-\d{2}-\d{2}$/;
  if (params.startDateIso && isoRegex.test(params.startDateIso.trim())) {
    startYmd = params.startDateIso.trim();
    endYmd =
      params.endDateIso && isoRegex.test(params.endDateIso.trim())
        ? params.endDateIso.trim()
        : startYmd;
    rangeLabel = startYmd === endYmd ? startYmd : `${startYmd} a ${endYmd}`;
  } else if (params.dateQuery?.trim()) {
    const q = normalizePt(params.dateQuery);
    if (isoRegex.test(q)) {
      startYmd = q;
      endYmd = q;
      rangeLabel = q;
    } else if (q.includes('depois de amanha')) {
      startYmd = addDaysToYmd(today, 2);
      endYmd = startYmd;
      rangeLabel = 'Depois de amanhã';
    } else if (q.includes('amanha')) {
      startYmd = addDaysToYmd(today, 1);
      endYmd = startYmd;
      rangeLabel = 'Amanhã';
    } else if (q.includes('ontem')) {
      startYmd = addDaysToYmd(today, -1);
      endYmd = startYmd;
      rangeLabel = 'Ontem';
    } else if (q.includes('proxima semana') || q.includes('semana que vem')) {
      const daysUntilNextMonday = ((8 - today.weekday) % 7) || 7;
      startYmd = addDaysToYmd(today, daysUntilNextMonday);
      endYmd = addDaysToYmd(today, daysUntilNextMonday + 6);
      rangeLabel = 'Próxima semana';
    } else if (q.includes('esta semana') || q.includes('essa semana') || q.includes('semana')) {
      startYmd = todayStr;
      endYmd = addDaysToYmd(today, 6);
      rangeLabel = 'Próximos 7 dias';
    } else if (q.includes('fim de semana') || q.includes('final de semana')) {
      const daysToSat = (6 - today.weekday + 7) % 7;
      startYmd = addDaysToYmd(today, daysToSat);
      endYmd = addDaysToYmd(today, daysToSat + 1);
      rangeLabel = 'Fim de semana';
    } else {
      const weekdayTargets: Array<{ keys: string[]; dayIndex: number; label: string }> = [
        { keys: ['domingo'], dayIndex: 0, label: 'Domingo' },
        { keys: ['segunda'], dayIndex: 1, label: 'Segunda-feira' },
        { keys: ['terca'], dayIndex: 2, label: 'Terça-feira' },
        { keys: ['quarta'], dayIndex: 3, label: 'Quarta-feira' },
        { keys: ['quinta'], dayIndex: 4, label: 'Quinta-feira' },
        { keys: ['sexta'], dayIndex: 5, label: 'Sexta-feira' },
        { keys: ['sabado'], dayIndex: 6, label: 'Sábado' },
      ];
      const matched = weekdayTargets.find((w) => w.keys.some((k) => q.includes(k)));
      if (matched) {
        let delta = (matched.dayIndex - today.weekday + 7) % 7;
        if (delta === 0 && (q.includes('proxima') || q.includes('que vem'))) {
          delta = 7;
        }
        startYmd = addDaysToYmd(today, delta);
        endYmd = startYmd;
        rangeLabel = matched.label;
      }
    }
  }

  const startDateObj = new Date(`${startYmd}T12:00:00Z`);
  const endDateObj = new Date(`${endYmd}T12:00:00Z`);
  const startOffset = getTimeZoneOffsetString(startDateObj, timeZone);
  const endOffset = getTimeZoneOffsetString(endDateObj, timeZone);

  return {
    startYmd,
    endYmd,
    timeMin: `${startYmd}T00:00:00${startOffset}`,
    timeMax: `${endYmd}T23:59:59${endOffset}`,
    rangeLabel,
  };
}

function formatDatePtBr(ymd: string, timeZone: string): string {
  try {
    const dt = new Date(`${ymd}T12:00:00Z`);
    const formatted = new Intl.DateTimeFormat('pt-BR', {
      timeZone,
      weekday: 'long',
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    }).format(dt);
    return formatted.charAt(0).toUpperCase() + formatted.slice(1);
  } catch {
    return ymd;
  }
}

function formatTimePtBr(dateTimeIso: string, timeZone: string): { dateIso: string; timeStr: string } {
  const dt = new Date(dateTimeIso);
  if (Number.isNaN(dt.getTime())) {
    return { dateIso: dateTimeIso.slice(0, 10), timeStr: '--:--' };
  }
  const dateIso = new Intl.DateTimeFormat('en-CA', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(dt);
  const timeStr = new Intl.DateTimeFormat('pt-BR', {
    timeZone,
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(dt);
  return { dateIso, timeStr };
}

function cleanDescription(raw?: string): string | null {
  if (!raw || !raw.trim()) return null;
  const stripped = raw.replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
  if (!stripped) return null;
  return stripped.length > 360 ? `${stripped.slice(0, 357)}...` : stripped;
}

export async function fetchPrimaryCalendarEvents(
  auth: CalendarAuthContext,
  options: {
    dateQuery?: string;
    startDateIso?: string;
    endDateIso?: string;
    maxResults?: number;
  } = {}
): Promise<CalendarQueryPayload> {
  const timeZone = sanitizeTimeZone(auth.timeZone);
  const windowInfo = resolveDateWindow(options, timeZone);
  const maxResults = Math.min(30, Math.max(1, options.maxResults || 15));

  const callGoogleCalendar = async (accessToken: string) => {
    const url = new URL(CALENDAR_API_BASE);
    url.searchParams.set('singleEvents', 'true');
    url.searchParams.set('orderBy', 'startTime');
    url.searchParams.set('timeMin', windowInfo.timeMin);
    url.searchParams.set('timeMax', windowInfo.timeMax);
    url.searchParams.set('timeZone', timeZone);
    url.searchParams.set('maxResults', String(maxResults));
    url.searchParams.set(
      'fields',
      'summary,timeZone,items(id,summary,description,location,status,start,end)'
    );

    return fetchWithTimeout(url.toString(), {
      method: 'GET',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        Accept: 'application/json',
      },
    });
  };

  const resolved = await resolveAccessToken(auth);
  let resp = await callGoogleCalendar(resolved.accessToken);

  if (resp.status === 401 && resolved.record) {
    const refreshed = await refreshSessionToken(resolved.record);
    resp = await callGoogleCalendar(refreshed);
  }

  if (resp.status === 401) {
    if (auth.sessionId) {
      calendarSessions.delete(auth.sessionId);
    }
    throw new CalendarServiceError(
      'AUTH_EXPIRED',
      'A autorização do Google Agenda expirou ou foi revogada. Toque em "Conectar Google Agenda" novamente.',
      401
    );
  }

  if (resp.status === 403) {
    throw new CalendarServiceError(
      'PERMISSION_DENIED',
      'Acesso negado ao Google Agenda. Verifique se a Google Calendar API está habilitada e o escopo somente leitura autorizado.',
      403
    );
  }

  if (!resp.ok) {
    throw new CalendarServiceError(
      'API_UNAVAILABLE',
      `Erro ao consultar Google Agenda (HTTP ${resp.status}).`,
      502
    );
  }

  const data = (await resp.json()) as {
    summary?: string;
    items?: Array<{
      id?: string;
      summary?: string;
      description?: string;
      location?: string;
      status?: string;
      start?: { dateTime?: string; date?: string };
      end?: { dateTime?: string; date?: string };
    }>;
  };

  if (resolved.record && data.summary) {
    resolved.record.calendarLabel = data.summary;
  }

  const rawItems = Array.isArray(data.items) ? data.items : [];
  const events: CalendarEventItem[] = rawItems
    .filter((item) => item.status !== 'cancelled')
    .map((item) => {
      const isAllDay = Boolean(item.start?.date && !item.start?.dateTime);
      let dateIso = windowInfo.startYmd;
      let startTime = 'Dia inteiro';
      let endTime = '';
      let timeRangeLabel = 'Dia inteiro';

      if (isAllDay && item.start?.date) {
        dateIso = item.start.date;
      } else if (item.start?.dateTime) {
        const startFmt = formatTimePtBr(item.start.dateTime, timeZone);
        dateIso = startFmt.dateIso;
        startTime = startFmt.timeStr;
        if (item.end?.dateTime) {
          const endFmt = formatTimePtBr(item.end.dateTime, timeZone);
          endTime = endFmt.timeStr;
          timeRangeLabel = `${startTime} às ${endTime}`;
        } else {
          timeRangeLabel = startTime;
        }
      }

      return {
        id: item.id || `${dateIso}-${item.summary || 'evento'}`,
        title: item.summary?.trim() || 'Compromisso sem título',
        dateIso,
        dateLabel: formatDatePtBr(dateIso, timeZone),
        startTime,
        endTime,
        timeRangeLabel,
        isAllDay,
        description: cleanDescription(item.description),
        location: item.location?.trim() || null,
        status: item.status || 'confirmed',
      };
    });

  return {
    connected: true,
    calendarLabel: data.summary?.trim() || resolved.record?.calendarLabel || 'Calendário Principal',
    rangeLabel: windowInfo.rangeLabel,
    timeZone,
    timeMin: windowInfo.timeMin,
    timeMax: windowInfo.timeMax,
    events,
    totalCount: events.length,
    fetchedAt: new Date().toLocaleTimeString('pt-BR', {
      timeZone,
      hour: '2-digit',
      minute: '2-digit',
    }),
  };
}

export const calendarFunctionDeclaration: FunctionDeclaration = {
  name: 'get_calendar_events',
  description:
    'Consulta SOMENTE LEITURA dos compromissos reais no Google Agenda principal do usuário (título, data, horário e descrição). Use SEMPRE que o usuário perguntar sobre agenda, compromissos de hoje, amanhã, sexta-feira, semana ou horários livres. Nunca cria, altera ou exclui eventos.',
  parameters: {
    type: Type.OBJECT,
    properties: {
      dateQuery: {
        type: Type.STRING,
        description:
          'Expressão natural ou data da consulta em português, como "hoje", "amanhã", "depois de amanhã", "sexta-feira", "segunda-feira", "esta semana", "fim de semana" ou "YYYY-MM-DD".',
      },
      startDateIso: {
        type: Type.STRING,
        description: 'Data inicial opcional no formato YYYY-MM-DD.',
      },
      endDateIso: {
        type: Type.STRING,
        description: 'Data final opcional no formato YYYY-MM-DD.',
      },
      maxResults: {
        type: Type.NUMBER,
        description: 'Limite máximo de eventos retornados (padrão 15).',
      },
    },
  },
};

export async function executeCalendarToolCall(
  args: Record<string, any> | undefined,
  auth: CalendarAuthContext
): Promise<{
  ok: boolean;
  calendar?: CalendarQueryPayload;
  error?: string;
  code?: CalendarErrorCode;
}> {
  try {
    const calendar = await fetchPrimaryCalendarEvents(auth, {
      dateQuery: typeof args?.dateQuery === 'string' ? args.dateQuery : undefined,
      startDateIso: typeof args?.startDateIso === 'string' ? args.startDateIso : undefined,
      endDateIso: typeof args?.endDateIso === 'string' ? args.endDateIso : undefined,
      maxResults: typeof args?.maxResults === 'number' ? args.maxResults : 15,
    });
    return { ok: true, calendar };
  } catch (err: any) {
    if (err instanceof CalendarServiceError) {
      return { ok: false, error: err.message, code: err.code };
    }
    return {
      ok: false,
      error: 'Não foi possível consultar o Google Agenda no momento.',
      code: 'API_UNAVAILABLE',
    };
  }
}
