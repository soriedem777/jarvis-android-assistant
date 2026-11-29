import express from 'express';
import dotenv from 'dotenv';
import path from 'path';
import fs from 'fs';
import http from 'http';
import crypto from 'crypto';
import { WebSocketServer, WebSocket } from 'ws';
import { GoogleGenAI, LiveServerMessage, Modality } from '@google/genai';
import {
  DeviceLocationHint,
  WeatherForecastPayload,
  WeatherServiceError,
  executeWeatherToolCall,
  getWeatherForecast,
  weatherFunctionDeclaration,
} from './server/weatherService';
import {
  CalendarAuthContext,
  CalendarErrorCode,
  CalendarQueryPayload,
  CalendarServiceError,
  calendarFunctionDeclaration,
  exchangeAuthCodeForSession,
  executeCalendarToolCall,
  fetchPrimaryCalendarEvents,
  getCalendarSessionStatus,
  getPublicCalendarOAuthConfig,
  revokeCalendarSession,
} from './server/calendarService';
import { jarvisArchitectureHub } from './server/architecture/integrationsHub';

dotenv.config();

const app = express();
const PORT = process.env.PORT || 3000;

app.use(express.json());

interface LiveSessionTokenEntry {
  expiresAt: number;
  persona: 'masculino' | 'feminino';
  initialPrompt: string;
  preferencesSummary: string;
  location?: DeviceLocationHint;
  calendarAuth?: CalendarAuthContext;
}

function extractCalendarAuthContext(req: express.Request): CalendarAuthContext {
  const headerSessionId =
    typeof req.headers['x-calendar-session-id'] === 'string'
      ? req.headers['x-calendar-session-id'].trim()
      : '';
  const bodySessionId =
    typeof req.body?.calendarSessionId === 'string' ? req.body.calendarSessionId.trim() : '';
  const sessionId = headerSessionId || bodySessionId || undefined;

  const authHeader = req.headers.authorization;
  const headerBearer =
    typeof authHeader === 'string' && authHeader.toLowerCase().startsWith('bearer ')
      ? authHeader.slice(7).trim() || undefined
      : undefined;
  const bodyBearer =
    typeof req.body?.calendarAccessToken === 'string'
      ? req.body.calendarAccessToken.trim() || undefined
      : undefined;
  const bearerAccessToken = headerBearer || bodyBearer;

  const queryTz = typeof req.query?.timeZone === 'string' ? req.query.timeZone.trim() : '';
  const headerTz = typeof req.headers['x-time-zone'] === 'string' ? req.headers['x-time-zone'].trim() : '';
  const bodyTz = typeof req.body?.timeZone === 'string' ? req.body.timeZone.trim() : '';
  const timeZone = queryTz || headerTz || bodyTz || undefined;

  return {
    sessionId,
    bearerAccessToken,
    timeZone,
  };
}

const liveTokenStore = new Map<string, LiveSessionTokenEntry>();

function pruneExpiredLiveTokens() {
  const now = Date.now();
  for (const [k, v] of liveTokenStore.entries()) {
    if (v.expiresAt <= now) {
      liveTokenStore.delete(k);
    }
  }
}

// Initialize Gemini SDK exclusively on the server
function getAiClient(): GoogleGenAI | null {
  if (!process.env.GEMINI_API_KEY) return null;
  return new GoogleGenAI({
    apiKey: process.env.GEMINI_API_KEY,
    apiVersion: 'v1beta',
    httpOptions: {
      headers: {
        'User-Agent': 'aistudio-build',
      },
    },
  });
}

/**
 * Emite token temporário e de uso único no servidor para autenticar o túnel WebSocket do Gemini Live,
 * mantendo GEMINI_API_KEY estritamente protegida no backend.
 */
app.post('/api/jarvis/live-token', (req, res) => {
  pruneExpiredLiveTokens();

  if (!process.env.GEMINI_API_KEY) {
    return res.status(503).json({
      error: 'GEMINI_API_KEY não configurada no servidor para iniciar sessão Gemini Live.',
    });
  }

  const persona = req.body?.persona === 'feminino' ? 'feminino' : 'masculino';
  const initialPrompt =
    typeof req.body?.initialPrompt === 'string' ? req.body.initialPrompt.trim().slice(0, 400) : '';
  const rawPrefs = Array.isArray(req.body?.userPreferences) ? req.body.userPreferences : [];
  const preferencesSummary = rawPrefs
    .slice(0, 6)
    .map((p: any) => `- ${String(p?.title || '').slice(0, 60)}: ${String(p?.content || '').slice(0, 140)}`)
    .join('\n');

  const rawLoc = req.body?.location;
  const location: DeviceLocationHint | undefined =
    rawLoc && typeof rawLoc === 'object'
      ? {
          lat: typeof rawLoc.lat === 'number' && Number.isFinite(rawLoc.lat) ? rawLoc.lat : undefined,
          lon: typeof rawLoc.lon === 'number' && Number.isFinite(rawLoc.lon) ? rawLoc.lon : undefined,
          city: typeof rawLoc.city === 'string' ? rawLoc.city.trim().slice(0, 120) : undefined,
          permissionGranted: Boolean(rawLoc.permissionGranted),
        }
      : undefined;

  const calendarAuth = extractCalendarAuthContext(req);

  const token = crypto.randomBytes(32).toString('hex');
  const ttlMs = 90_000;
  const expiresAt = Date.now() + ttlMs;

  liveTokenStore.set(token, {
    expiresAt,
    persona,
    initialPrompt,
    preferencesSummary,
    location,
    calendarAuth,
  });

  return res.json({
    token,
    expiresAt,
    ttlSeconds: ttlMs / 1000,
    wsPath: '/api/jarvis/live-ws',
  });
});

/**
 * Endpoint de download do projeto Android Studio compactado (.zip)
 */
app.get('/api/download-project-zip', (_req, res) => {
  const zipPath = path.resolve(process.cwd(), 'JARVIS-Android-Studio-Project.zip');
  if (fs.existsSync(zipPath)) {
    res.setHeader('Content-Type', 'application/zip');
    res.setHeader('Content-Disposition', 'attachment; filename="JARVIS-Android-Studio-Project.zip"');
    const stream = fs.createReadStream(zipPath);
    stream.pipe(res);
  } else {
    res.status(404).json({ error: 'Arquivo ZIP não encontrado. Execute o script gerador primeiro.' });
  }
});

/**
 * Endpoint de Análise Atmosférica (Dados meteorológicos reais via OpenWeather / Open-Meteo com cache de 10 min)
 */
app.get('/api/weather', async (req, res) => {
  try {
    const { lat, lon, city, refresh } = req.query;
    const parsedLat = typeof lat === 'string' && lat.trim() ? parseFloat(lat) : undefined;
    const parsedLon = typeof lon === 'string' && lon.trim() ? parseFloat(lon) : undefined;
    const targetCity = typeof city === 'string' && city.trim() ? city.trim() : undefined;
    const bypassCache = refresh === 'true' || refresh === '1';

    const forecast = await getWeatherForecast({
      lat: parsedLat,
      lon: parsedLon,
      city: targetCity,
      bypassCache,
    });

    return res.json(forecast);
  } catch (err: any) {
    if (err instanceof WeatherServiceError) {
      return res.status(err.statusCode).json({ error: err.message, code: err.code });
    }
    console.warn('Erro no endpoint /api/weather:', err);
    return res.status(500).json({ error: 'Erro interno ao consultar análise atmosférica.', code: 'API_UNAVAILABLE' });
  }
});

/**
 * Endpoints do Google Agenda — Fase 1 (SOMENTE LEITURA: calendar.events.readonly)
 * Client Secret e tokens OAuth permanecem protegidos exclusivamente no backend.
 */
app.get('/api/calendar/oauth/config', (_req, res) => {
  return res.json(getPublicCalendarOAuthConfig());
});

app.post('/api/calendar/oauth/exchange', async (req, res) => {
  const code = typeof req.body?.code === 'string' ? req.body.code.trim() : '';
  if (!code) {
    return res.status(400).json({
      error: 'Código de autorização OAuth ausente.',
      code: 'INVALID_CODE',
    });
  }

  try {
    const session = await exchangeAuthCodeForSession(code);
    return res.json(session);
  } catch (err: any) {
    if (err instanceof CalendarServiceError) {
      return res.status(err.statusCode).json({
        error: err.message,
        code: err.code,
        missingRequirements: err.missingRequirements,
      });
    }
    return res.status(500).json({
      error: 'Erro interno ao autenticar o Google Agenda.',
      code: 'API_UNAVAILABLE',
    });
  }
});

app.get('/api/calendar/oauth/status', async (req, res) => {
  try {
    const { sessionId } = extractCalendarAuthContext(req);
    const status = await getCalendarSessionStatus(sessionId);
    return res.json(status);
  } catch {
    return res.status(500).json({
      connected: false,
      error: 'Falha ao verificar status do Google Agenda.',
    });
  }
});

app.post('/api/calendar/oauth/revoke', async (req, res) => {
  try {
    const { sessionId, bearerAccessToken } = extractCalendarAuthContext(req);
    await revokeCalendarSession(sessionId, bearerAccessToken);
    return res.json({ ok: true, disconnected: true });
  } catch {
    return res.status(500).json({
      error: 'Erro ao revogar conexão com o Google Agenda.',
    });
  }
});

app.get('/api/calendar/events', async (req, res) => {
  try {
    const auth = extractCalendarAuthContext(req);
    const dateQuery = typeof req.query.dateQuery === 'string' ? req.query.dateQuery.trim() : undefined;
    const startDateIso = typeof req.query.startDateIso === 'string' ? req.query.startDateIso.trim() : undefined;
    const endDateIso = typeof req.query.endDateIso === 'string' ? req.query.endDateIso.trim() : undefined;
    const rawMax = typeof req.query.maxResults === 'string' ? parseInt(req.query.maxResults, 10) : 15;
    const maxResults = Number.isFinite(rawMax) ? rawMax : 15;

    const payload = await fetchPrimaryCalendarEvents(auth, {
      dateQuery,
      startDateIso,
      endDateIso,
      maxResults,
    });
    return res.json(payload);
  } catch (err: any) {
    if (err instanceof CalendarServiceError) {
      return res.status(err.statusCode).json({ error: err.message, code: err.code });
    }
    return res.status(500).json({
      error: 'Erro interno ao consultar compromissos do Google Agenda.',
      code: 'API_UNAVAILABLE',
    });
  }
});

/**
 * Endpoints da Evolução Arquitetural Modular (Central de Integrações, Permissões, Confirmações, Notificações, Tarefas e Configurações)
 * Opera de forma independente sem interferir no Gemini Live, Clima ou OAuth Preflight do Google Agenda.
 */
app.get('/api/architecture/overview', (_req, res) => {
  return res.json(jarvisArchitectureHub.getOverviewSnapshot());
});

app.patch('/api/architecture/settings/:integrationId', (req, res) => {
  const integrationId = String(req.params.integrationId || '').trim();
  if (!jarvisArchitectureHub.permissionsManager.isValidIntegrationId(integrationId)) {
    return res.status(404).json({ error: 'Integração não encontrada na Central de Integrações.' });
  }

  const enabled = typeof req.body?.enabled === 'boolean' ? req.body.enabled : undefined;
  const rawOps = req.body?.operations && typeof req.body.operations === 'object' ? req.body.operations : undefined;
  const operations: Partial<Record<'read' | 'create' | 'edit' | 'send', boolean>> = {};
  if (rawOps) {
    for (const op of ['read', 'create', 'edit', 'send'] as const) {
      if (typeof rawOps[op] === 'boolean') {
        operations[op] = rawOps[op];
      }
    }
  }

  const outcome = jarvisArchitectureHub.permissionsManager.updateIntegrationSettings(integrationId, {
    enabled,
    operations,
  });

  if (!outcome.ok) {
    return res.status(400).json({ error: outcome.rejectedChanges[0] || 'Falha ao atualizar configurações.' });
  }

  return res.json({
    ok: true,
    config: outcome.config,
    rejectedChanges: outcome.rejectedChanges,
  });
});

app.post('/api/architecture/tasks', async (req, res) => {
  const title = typeof req.body?.title === 'string' ? req.body.title.trim() : '';
  const integrationId = typeof req.body?.integrationId === 'string' ? req.body.integrationId.trim() : '';
  const operation = typeof req.body?.operation === 'string' ? req.body.operation.trim() : '';

  if (!title) {
    return res.status(400).json({ error: 'Título da tarefa é obrigatório.' });
  }
  if (!jarvisArchitectureHub.permissionsManager.isValidIntegrationId(integrationId)) {
    return res.status(400).json({ error: 'Integração inválida ou não suportada nesta etapa.' });
  }
  if (!jarvisArchitectureHub.permissionsManager.isValidOperation(operation)) {
    return res.status(400).json({ error: 'Operação inválida. Use read, create, edit ou send.' });
  }

  const actionType = typeof req.body?.actionType === 'string' ? req.body.actionType.trim().slice(0, 80) : operation;
  const payload =
    req.body?.payload && typeof req.body.payload === 'object' && !Array.isArray(req.body.payload)
      ? req.body.payload
      : {};

  const task = await jarvisArchitectureHub.submitModularRequest({
    title,
    integrationId,
    operation,
    actionType,
    payload,
  });

  return res.status(201).json({ ok: true, task });
});

app.post('/api/architecture/confirmations/:id/decide', (req, res) => {
  const id = String(req.params.id || '').trim();
  const decision = req.body?.decision === 'approve' ? 'approve' : req.body?.decision === 'reject' ? 'reject' : null;
  if (!decision) {
    return res.status(400).json({ error: 'Decisão inválida. Informe "approve" ou "reject".' });
  }

  const editedPayloadSummary =
    typeof req.body?.editedPayloadSummary === 'string' ? req.body.editedPayloadSummary : undefined;
  const note = typeof req.body?.note === 'string' ? req.body.note : undefined;

  const outcome = jarvisArchitectureHub.confirmationsCenter.decideConfirmation(id, decision, {
    editedPayloadSummary,
    note,
  });

  if (!outcome.ok || !outcome.record) {
    return res.status(400).json({ error: outcome.error || 'Não foi possível processar a confirmação.' });
  }

  if (outcome.record.taskId) {
    if (decision === 'reject') {
      jarvisArchitectureHub.taskManager.advanceStage(
        outcome.record.taskId,
        'cancelled',
        'Ação recusada explicitamente na Central de Confirmações.'
      );
    } else {
      jarvisArchitectureHub.taskManager.advanceStage(
        outcome.record.taskId,
        'ready',
        'Ação autorizada explicitamente pelo usuário (pronta para execução pelo conector autorizado).',
        { resultSummary: outcome.record.payloadSummary }
      );
    }
  }

  return res.json({ ok: true, confirmation: outcome.record });
});

app.post('/api/architecture/notifications', (req, res) => {
  const title = typeof req.body?.title === 'string' ? req.body.title.trim() : '';
  const message = typeof req.body?.message === 'string' ? req.body.message.trim() : '';
  if (!title || !message) {
    return res.status(400).json({ error: 'Título e mensagem do lembrete/alerta são obrigatórios.' });
  }
  const channel =
    req.body?.channel === 'alerts' || req.body?.channel === 'assistant' ? req.body.channel : 'reminders';
  const scheduledForIso = typeof req.body?.scheduledForIso === 'string' ? req.body.scheduledForIso : undefined;
  const sourceIntegration =
    typeof req.body?.sourceIntegration === 'string' &&
    jarvisArchitectureHub.permissionsManager.isValidIntegrationId(req.body.sourceIntegration)
      ? req.body.sourceIntegration
      : 'android_notifications';

  const notification = jarvisArchitectureHub.notificationsCenter.scheduleNotification({
    title,
    message,
    channel,
    scheduledForIso,
    sourceIntegration,
  });

  return res.status(201).json({ ok: true, notification });
});

app.patch('/api/architecture/notifications/:id', (req, res) => {
  const id = String(req.params.id || '').trim();
  const status = req.body?.status === 'acknowledged' || req.body?.status === 'cancelled' ? req.body.status : null;
  if (!status) {
    return res.status(400).json({ error: 'Status inválido para notificação.' });
  }
  const updated = jarvisArchitectureHub.notificationsCenter.updateStatus(id, status);
  if (!updated) {
    return res.status(404).json({ error: 'Notificação/lembrete não encontrado.' });
  }
  return res.json({ ok: true, notification: updated });
});

/**
 * Endpoint de Síntese de Voz Cinematográfica do JARVIS com Gemini 3.8 Flash TTS
 * Mantém a chave GEMINI_API_KEY protegida exclusivamente no servidor.
 */
app.post('/api/jarvis/tts', async (req, res) => {
  const { text, persona = 'masculino' } = req.body;

  if (!text || typeof text !== 'string' || !text.trim()) {
    return res.status(400).json({ error: 'Texto ausente para síntese de voz.' });
  }

  const ai = getAiClient();
  if (!ai) {
    return res.status(503).json({
      error: 'GEMINI_API_KEY não configurada no servidor.',
      fallbackToBrowser: true,
    });
  }

  const isMale = persona !== 'feminino';

  const voiceStyle = isMale
    ? 'Adult Brazilian male executive AI assistant (inspired by J.A.R.V.I.S.). Deep, warm, refined baritone voice in natural Brazilian Portuguese (PT-BR). Impeccable diction, calm and measured moderate pace, sophisticated, technological, intelligent, and composed. Natural human prosody without robotic inflection.'
    : 'Mature, refined Brazilian female executive AI assistant (inspired by F.R.I.D.A.Y.). Smooth, intelligent, calm, confident, and welcoming voice in natural Brazilian Portuguese (PT-BR). Impeccable diction, moderate pace, cinematic quality without robotic inflection.';

  const prebuiltVoice = isMale ? 'Charon' : 'Kore';

  try {
    const response = await ai.models.generateContent({
      model: 'gemini-3.8-flash-tts',
      contents: [
        {
          role: 'user',
          parts: [
            {
              text: text.trim(),
              speechMetadata: {
                style: voiceStyle,
              },
            } as any,
          ],
        },
      ],
      config: {
        responseModalities: ['AUDIO'],
        speechConfig: {
          voiceConfig: {
            prebuiltVoiceConfig: {
              voiceName: prebuiltVoice,
            },
          },
        },
      },
    });

    const audioPart = response.candidates?.[0]?.content?.parts?.find(
      (p: any) => p.inlineData?.data
    );
    const base64Audio = audioPart?.inlineData?.data;
    const mimeType = audioPart?.inlineData?.mimeType || 'audio/wav';

    if (!base64Audio) {
      return res.status(502).json({
        error: 'O modelo Gemini 3.8 Flash TTS não retornou dados de áudio.',
        fallbackToBrowser: true,
      });
    }

    return res.json({
      audioBase64: base64Audio,
      mimeType,
      model: 'gemini-3.8-flash-tts',
      voiceName: prebuiltVoice,
      persona,
    });
  } catch (error: any) {
    console.warn('Erro ao gerar voz com Gemini 3.8 Flash TTS:', error?.message || error);
    return res.status(502).json({
      error: error?.message || 'Erro ao sintetizar áudio via Gemini 3.8 Flash TTS.',
      fallbackToBrowser: true,
    });
  }
});

/**
 * Endpoint de Diálogo do JARVIS
 * Processa mensagens em português brasileiro (PT-BR) com Gemini + Function Calling meteorológico real.
 */
app.post('/api/jarvis/chat', async (req, res) => {
  const { message, history = [], userPreferences = [], forceLocal = false, location } = req.body;

  if (!message || typeof message !== 'string') {
    return res.status(400).json({ error: 'Mensagem inválida ou ausente.' });
  }

  const promptText = message.trim();
  const isWeatherQuestion =
    /\b(chuva|chover|chovendo|tempo|clima|previs[aã]o|temperatura|calor|frio|garoa|tempestade|moto|guarda-?chuva|umidade|vento|fim de semana|final de semana)\b/i.test(
      promptText
    );
  const isCalendarQuestion =
    /\b(agenda|compromisso|compromissos|reuni[aã]o|reuni[oõ]es|calend[aá]rio|evento|eventos|hor[aá]rio\s+livre|o\s+que\s+tenho\s+(hoje|amanh[aã]|segunda|ter[cç]a|quarta|quinta|sexta|s[aá]bado|domingo|esta\s+semana|fim\s+de\s+semana))\b/i.test(
      promptText
    );

  const isActionIntent =
    promptText.toLowerCase().includes('organize') ||
    promptText.toLowerCase().includes('lembrete') ||
    promptText.toLowerCase().includes('resposta') ||
    promptText.toLowerCase().includes('analise');

  const locationHint: DeviceLocationHint | undefined =
    location && typeof location === 'object'
      ? {
          lat: typeof location.lat === 'number' && Number.isFinite(location.lat) ? location.lat : undefined,
          lon: typeof location.lon === 'number' && Number.isFinite(location.lon) ? location.lon : undefined,
          city: typeof location.city === 'string' ? location.city.trim().slice(0, 120) : undefined,
          permissionGranted: Boolean(location.permissionGranted),
        }
      : undefined;

  const calendarAuth = extractCalendarAuthContext(req);

  const ai = getAiClient();
  if (forceLocal || !ai) {
    if (isWeatherQuestion) {
      return res.json({
        reply: forceLocal
          ? 'Senhor, o modo 100% local (Gemma on-device) não realiza consultas meteorológicas externas pela internet. Ative o modo Híbrido ou Nuvem para consultar a previsão em tempo real.'
          : 'Senhor, não foi possível consultar a previsão do tempo porque a chave da API Gemini não está configurada no servidor.',
        engine: forceLocal ? 'Gemma 2B Local On-Device' : 'Indisponível',
        isLocal: Boolean(forceLocal),
      });
    }
    if (isCalendarQuestion) {
      return res.json({
        reply: forceLocal
          ? 'Senhor, o modo 100% local (Gemma on-device) não acessa sua conta Google Agenda na nuvem. Utilize o modo Híbrido ou Nuvem após conectar o Google Agenda.'
          : 'Senhor, não foi possível consultar sua agenda porque a chave da API Gemini não está configurada no servidor.',
        engine: forceLocal ? 'Gemma 2B Local On-Device' : 'Indisponível',
        isLocal: Boolean(forceLocal),
      });
    }
    const localReply = generateLocalJarvisReply(promptText, isActionIntent);
    return res.json(localReply);
  }

  try {
    const preferencesContext = userPreferences
      .map((p: any) => `- ${p.title}: ${p.content}`)
      .join('\n');

    const recentHistory = Array.isArray(history)
      ? history
          .slice(-4)
          .map((h: any) => `${h.role === 'user' ? 'Usuário' : 'JARVIS'}: ${h.text}`)
          .join('\n')
      : '';

    const locationStatusNote = locationHint?.lat !== undefined && locationHint?.lon !== undefined
      ? `Localização GPS do dispositivo autorizada (${locationHint.lat.toFixed(3)}, ${locationHint.lon.toFixed(3)}${locationHint.city ? `, próximo a ${locationHint.city}` : ''}).`
      : locationHint?.city
      ? `Localização GPS não autorizada; cidade manual configurada pelo usuário: "${locationHint.city}".`
      : 'Localização GPS não autorizada e nenhuma cidade configurada.';

    const calendarConnected = Boolean(calendarAuth.sessionId || calendarAuth.bearerAccessToken);
    const calendarStatusNote = calendarConnected
      ? `Conta Google Agenda autorizada para leitura (fuso ${calendarAuth.timeZone || 'America/Sao_Paulo'}).`
      : 'Conta Google Agenda NÃO conectada no momento.';

    const systemInstruction = `
Você é o J.A.R.V.I.S., assistente pessoal de inteligência artificial de alta performance integrado ao smartphone Android.
Sua personalidade é educada, objetiva, proativa, discreta, confiável e sofisticada, inspirada no assistente executivo dos filmes.
Você fala fluentemente em Português do Brasil (PT-BR) com dicção refinada e elegante. Chame o usuário ocasionalmente de "Senhor".
Filosofia central: OBSERVAR · SUGERIR · PEDIR AUTORIZAÇÃO.
Você NUNCA executa ações invasivas, transações financeiras ou envio de mensagens sem pedir confirmação prévia e detalhada.
Mantenha respostas concisas, elegantes e naturais para leitura em voz alta (2 a 4 frases no máximo, sem markdown ou asteriscos).

REGRA ESTRITA DE INTELIGÊNCIA METEOROLÓGICA:
- Para QUALQUER pergunta sobre chuva, clima, temperatura, sensação térmica, horário de chuva, amanhã, fim de semana ou se é seguro sair de moto, você DEVE obrigatoriamente chamar a função "get_weather_forecast" ANTES de responder.
- NUNCA invente, chute ou estime dados meteorológicos usando seu conhecimento interno.
- Se a função retornar erro de localização indisponível, peça educadamente ao Senhor para autorizar o GPS ou informar a cidade desejada.
- Se a função retornar erro de rede ou indisponibilidade da API, informe claramente que não foi possível consultar os dados meteorológicos no momento.
- ${locationStatusNote}

REGRA ESTRITA DO GOOGLE AGENDA (FASE 1 — SOMENTE LEITURA):
- Para QUALQUER pergunta sobre compromissos, agenda, reuniões ou horários de hoje, amanhã, dias da semana (ex: sexta-feira) ou esta semana, você DEVE chamar a função "get_calendar_events" ANTES de responder.
- NUNCA invente compromissos ou presuma horários sem o retorno real de "get_calendar_events".
- Se o retorno indicar que o Google Agenda não está conectado ou a autorização expirou ("NOT_CONNECTED", "AUTH_EXPIRED" ou "PERMISSION_DENIED"), informe claramente e peça ao Senhor para tocar no botão "Conectar Google Agenda" no painel principal.
- Esta é a Fase 1 (somente leitura): se o usuário solicitar criar, agendar, alterar ou excluir compromissos, recuse com cortesia informando que apenas a leitura do calendário principal está habilitada nesta etapa.
- Ao apresentar compromissos, informe título, data, horário e descrição resumida quando existir.
- ${calendarStatusNote}

Preferências do Usuário:
${preferencesContext || 'Nenhuma preferência específica cadastrada.'}
`;

    const userContentText = `${recentHistory ? `Contexto recente:\n${recentHistory}\n\n` : ''}Comando do usuário: "${promptText}"`;
    const tools = [{ functionDeclarations: [weatherFunctionDeclaration, calendarFunctionDeclaration] }];

    const isTransientCapacityError = (err: any) => {
      const msg = String(err?.message || err || '');
      return (
        msg.includes('503') ||
        msg.includes('UNAVAILABLE') ||
        msg.includes('429') ||
        msg.includes('RESOURCE_EXHAUSTED')
      );
    };

    const generateWithRetryAndFallback = async (contents: any, preferredModel?: string) => {
      const candidates = preferredModel
        ? [preferredModel, ...(preferredModel === 'gemini-4-hydrogen' ? ['gemini-3.1-flash-lite'] : [])]
        : ['gemini-4-hydrogen', 'gemini-3.1-flash-lite'];

      let lastErr: any;
      for (const modelName of candidates) {
        try {
          const resp = await ai.models.generateContent({
            model: modelName,
            contents,
            config: {
              systemInstruction,
              tools,
            },
          });
          return { resp, modelName };
        } catch (err: any) {
          lastErr = err;
          if (!isTransientCapacityError(err)) {
            throw err;
          }
          console.warn(`[JARVIS Chat] Modelo ${modelName} indisponível (${err?.message || err}); tentando alternativa...`);
          await new Promise((r) => setTimeout(r, 350));
        }
      }
      throw lastErr;
    };

    let { resp: chatResponse, modelName: usedModel } = await generateWithRetryAndFallback([
      { role: 'user', parts: [{ text: userContentText }] },
    ]);

    let weatherData: WeatherForecastPayload | undefined;
    let calendarData: CalendarQueryPayload | undefined;
    let calendarError: { code?: CalendarErrorCode; message: string } | undefined;

    const firstCandidateContent = chatResponse.candidates?.[0]?.content;
    const functionCalls = chatResponse.functionCalls;

    if (functionCalls && functionCalls.length > 0 && firstCandidateContent) {
      const responseParts: Array<{ functionResponse: { id?: string; name: string; response: Record<string, any> } }> = [];

      for (const call of functionCalls) {
        const callName = call.name || '';
        console.info('[JARVIS Chat] Executando Function Calling:', callName, call.args);

        if (callName === 'get_calendar_events') {
          const calOutcome = await executeCalendarToolCall(call.args as Record<string, any>, calendarAuth);
          if (calOutcome.ok && calOutcome.calendar) {
            calendarData = calOutcome.calendar;
          } else if (calOutcome.error) {
            calendarError = { code: calOutcome.code, message: calOutcome.error };
          }
          responseParts.push({
            functionResponse: {
              id: call.id,
              name: callName,
              response: calOutcome.ok
                ? { calendar: calOutcome.calendar }
                : { error: calOutcome.error, code: calOutcome.code },
            },
          });
        } else {
          const weatherOutcome = await executeWeatherToolCall(call.args as Record<string, any>, locationHint);
          if (weatherOutcome.ok && weatherOutcome.weather) {
            weatherData = weatherOutcome.weather;
          }
          responseParts.push({
            functionResponse: {
              id: call.id,
              name: callName,
              response: weatherOutcome.ok
                ? { weather: weatherOutcome.weather }
                : { error: weatherOutcome.error, code: weatherOutcome.code },
            },
          });
        }
      }

      const secondTurn = await generateWithRetryAndFallback(
        [
          { role: 'user', parts: [{ text: userContentText }] },
          firstCandidateContent,
          {
            role: 'user',
            parts: responseParts,
          },
        ],
        usedModel
      );
      chatResponse = secondTurn.resp;
      usedModel = secondTurn.modelName;
    }

    const replyText =
      chatResponse.text ||
      'Às suas ordens, senhor. Todos os subsistemas do smartphone estão operando com absoluta precisão.';

    const suggestedAction = isActionIntent
      ? {
          title: 'Ação Contextual Proposta',
          description: replyText,
          appName: 'Android Core',
        }
      : undefined;

    return res.json({
      reply: replyText,
      engine: usedModel,
      isLocal: false,
      suggestedAction,
      weatherData,
      calendarData,
      calendarError,
    });
  } catch (error: any) {
    console.warn('Erro ao chamar Gemini API:', error?.message || error);
    if (isWeatherQuestion) {
      const directWeather = await executeWeatherToolCall({}, locationHint);
      if (directWeather.ok && directWeather.weather) {
        const w = directWeather.weather;
        const rainWindowText = w.rainSummary.firstRainWindowToday
          ? `A próxima janela de chuva prevista hoje é por volta das ${w.rainSummary.firstRainWindowToday.hourLabel} com ${w.rainSummary.firstRainWindowToday.probabilityPercent}% de probabilidade.`
          : 'Não há previsão relevante de chuva para as próximas horas de hoje.';
        const tomorrowText = w.rainSummary.tomorrow
          ? `Amanhã (${w.rainSummary.tomorrow.weekdayLabel}): ${w.rainSummary.tomorrow.conditionLabel}, mínima de ${w.rainSummary.tomorrow.tempMinC}°C, máxima de ${w.rainSummary.tomorrow.tempMaxC}°C e ${w.rainSummary.tomorrow.rainProbabilityMaxPercent}% de chance de chuva.`
          : '';
        return res.json({
          reply: `Senhor, o modelo de linguagem Gemini apresentou instabilidade temporária de demanda, portanto acessei diretamente a telemetria meteorológica (${w.provider}) para ${w.city}: ${w.temperatureC}°C agora (sensação de ${w.apparentTemperatureC}°C), condição ${w.conditionLabel.toLowerCase()}, ${w.rainProbabilityPercent}% de probabilidade de chuva. ${rainWindowText} ${tomorrowText}`.trim(),
          engine: `Telemetria Direta (${w.provider}) · Fallback de Alta Demanda Gemini`,
          isLocal: false,
          weatherData: w,
          cloudFallbackReason: error?.message || 'Gemini temporariamente indisponível (503)',
        });
      }

      return res.status(502).json({
        reply:
          directWeather.error ||
          'Senhor, não consegui concluir a consulta meteorológica em tempo real no momento devido a uma falha na comunicação com o serviço de inteligência ou clima.',
        engine: 'gemini-4-hydrogen',
        isLocal: false,
        cloudFallbackReason: error?.message || 'Erro desconhecido na consulta climática',
      });
    }
    if (isCalendarQuestion) {
      const directCal = await executeCalendarToolCall({ dateQuery: promptText }, calendarAuth);
      if (directCal.ok && directCal.calendar) {
        const cal = directCal.calendar;
        const summaryText =
          cal.events.length === 0
            ? `Senhor, não encontrei compromissos registrados para ${cal.rangeLabel.toLowerCase()} na sua agenda principal.`
            : `Senhor, consultei diretamente seu Google Agenda para ${cal.rangeLabel.toLowerCase()} e encontrei ${cal.events.length} compromisso(s): ${cal.events
                .slice(0, 5)
                .map((ev) => `${ev.title} (${ev.timeRangeLabel})`)
                .join(', ')}.`;
        return res.json({
          reply: summaryText,
          engine: 'Consulta Direta Google Agenda · Fallback Gemini',
          isLocal: false,
          calendarData: cal,
          cloudFallbackReason: error?.message || 'Gemini temporariamente indisponível',
        });
      }
      return res.status(directCal.code === 'NOT_CONNECTED' || directCal.code === 'AUTH_EXPIRED' ? 401 : 502).json({
        reply:
          directCal.error ||
          'Senhor, não foi possível consultar seu Google Agenda no momento.',
        engine: 'gemini-4-hydrogen',
        isLocal: false,
        calendarError: { code: directCal.code, message: directCal.error || 'Erro ao consultar Google Agenda.' },
      });
    }
    const fallbackReply = generateLocalJarvisReply(promptText, isActionIntent);
    return res.json({
      ...fallbackReply,
      cloudFallbackReason: error?.message || 'Erro desconhecido na chamada Gemini',
    });
  }
});

function generateLocalJarvisReply(promptText: string, isActionIntent: boolean) {
  const lower = promptText.toLowerCase();

  let reply = 'Às suas ordens, senhor. Módulos locais de vigilância e inteligência estão operando normalmente.';

  if (lower.includes('está me ouvindo') || lower.includes('teste')) {
    reply =
      'Perfeitamente, senhor. Todos os canais de áudio, síntese de voz e percepção contextual estão em prontidão.';
  } else if (lower.includes('analise') || lower.includes('tela')) {
    reply =
      'Examinando a interface ativa via Serviço de Acessibilidade. Não identifiquei campos sensíveis não autorizados e os elementos estão mapeados.';
  } else if (lower.includes('resuma') || lower.includes('conversa')) {
    reply =
      'Sintetizando a troca recente de mensagens. Identifiquei uma pendência relevante e preparei uma sugestão de resposta para a sua validação.';
  } else if (lower.includes('organize') || lower.includes('compromisso') || lower.includes('agenda')) {
    reply =
      'Senhor, para consultar compromissos reais do seu Google Agenda utilize o modo Híbrido ou Nuvem com a opção "Conectar Google Agenda" ativa.';
  } else if (lower.includes('prepare uma resposta') || lower.includes('resposta')) {
    reply =
      'Preparei uma minuta de resposta cordial e direta confirmando o recebimento dos documentos. A mensagem está pronta para seu consentimento.';
  }

  return {
    reply,
    engine: 'Gemma 2B Local On-Device (Simulado no navegador / Nativo no Android)',
    isLocal: true,
    suggestedAction: isActionIntent
      ? {
          title: 'Sugestão Contextual JARVIS',
          description: reply,
          appName: 'Android OS',
        }
      : undefined,
  };
}

async function startServer() {
  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.resolve(process.cwd(), 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req, res) => {
      res.sendFile(path.resolve(distPath, 'index.html'));
    });
  }

  const httpServer = http.createServer(app);
  const wss = new WebSocketServer({ noServer: true, maxPayload: 512 * 1024 });

  httpServer.on('upgrade', (request, socket, head) => {
    try {
      const reqUrl = new URL(request.url || '', `http://${request.headers.host || 'localhost'}`);
      if (reqUrl.pathname !== '/api/jarvis/live-ws') {
        return;
      }

      pruneExpiredLiveTokens();
      const token = reqUrl.searchParams.get('token') || '';
      const entry = liveTokenStore.get(token);

      if (!entry || Date.now() > entry.expiresAt) {
        liveTokenStore.delete(token);
        socket.write('HTTP/1.1 401 Unauthorized\r\n\r\n');
        socket.destroy();
        return;
      }

      // Consumo imediato (uso único)
      liveTokenStore.delete(token);

      wss.handleUpgrade(request, socket, head, (ws) => {
        wss.emit('connection', ws, request, entry);
      });
    } catch {
      socket.destroy();
    }
  });

  wss.on('connection', async (clientWs: WebSocket, _request: http.IncomingMessage, tokenEntry: LiveSessionTokenEntry) => {
    const ai = getAiClient();
    if (!ai) {
      clientWs.send(JSON.stringify({ type: 'error', message: 'Chave Gemini ausente no servidor.' }));
      clientWs.close(1011, 'Missing API key');
      return;
    }

    const isFemale = tokenEntry.persona === 'feminino';
    const voiceName = isFemale ? 'Kore' : 'Charon';

    let activeLocation: DeviceLocationHint | undefined = tokenEntry.location;
    let activeCalendarAuth: CalendarAuthContext = { ...(tokenEntry.calendarAuth || {}) };

    const liveLocationStatus = activeLocation?.lat !== undefined && activeLocation?.lon !== undefined
      ? `Localização GPS do dispositivo autorizada (${activeLocation.lat.toFixed(3)}, ${activeLocation.lon.toFixed(3)}${activeLocation.city ? `, próximo a ${activeLocation.city}` : ''}).`
      : activeLocation?.city
      ? `Localização GPS não autorizada; cidade manual configurada: "${activeLocation.city}".`
      : 'Localização GPS não autorizada e nenhuma cidade configurada.';

    const liveCalendarStatus =
      activeCalendarAuth.sessionId || activeCalendarAuth.bearerAccessToken
        ? `Google Agenda conectado em modo SOMENTE LEITURA (fuso ${activeCalendarAuth.timeZone || 'America/Sao_Paulo'}).`
        : 'Google Agenda NÃO conectado no momento.';

    const liveSystemInstruction = `
Você é o J.A.R.V.I.S., assistente pessoal de inteligência artificial de alta performance integrado ao smartphone Android.
Você está em uma CONVERSAÇÃO POR VOZ BIDIRECIONAL EM TEMPO REAL com o usuário em Português do Brasil (PT-BR).
Identidade vocal e postura: ${
      isFemale
        ? 'voz feminina madura, elegante, suave, inteligente e segura.'
        : 'voz masculina adulta, grave, elegante, calma, natural e executiva.'
    }
Mantenha a mesma identidade vocal, cordialidade, objetividade e naturalidade durante toda a sessão. Chame o usuário ocasionalmente de "Senhor".
Fale de forma fluida, natural e concisa (1 a 3 frases objetivas por turno, sem markdown, listas numeradas ou asteriscos).
Filosofia central: OBSERVAR · SUGERIR · PEDIR AUTORIZAÇÃO antes de qualquer ação externa ou sensível.
Se o usuário encerrar a conversa (por exemplo "Obrigado, Jarvis", "Encerrar", "Pode descansar"), despeça-se com elegância e brevidade.

INTELIGÊNCIA METEOROLÓGICA (OBRIGATÓRIA):
- Quando o usuário perguntar sobre clima, chuva hoje, horário de chuva, amanhã, fim de semana, temperatura, vento ou se pode sair de moto sem pegar chuva, chame SEMPRE a função "get_weather_forecast" e aguarde os dados reais antes de responder.
- NUNCA invente previsão meteorológica ou responda apenas com conhecimento interno.
- Se a ferramenta informar ausência de localização, peça ao Senhor para autorizar o GPS ou dizer a cidade. Se informar falha de internet ou API, explique claramente que não conseguiu consultar a previsão.
- ${liveLocationStatus}

GOOGLE AGENDA — FASE 1 (SOMENTE LEITURA, OBRIGATÓRIO):
- Quando o usuário perguntar sobre compromissos de hoje, o que tem amanhã, compromissos na sexta-feira ou em qualquer dia/semana da agenda, chame SEMPRE a função "get_calendar_events" e aguarde os dados reais antes de responder.
- NUNCA invente ou estime compromissos.
- Se a ferramenta retornar "NOT_CONNECTED", "AUTH_EXPIRED" ou "PERMISSION_DENIED", peça educadamente ao Senhor para tocar no botão "Conectar Google Agenda" na tela inicial.
- Se o usuário pedir para criar, marcar, editar ou apagar um evento, informe com educação que na Fase 1 a integração está restrita exclusivamente à leitura do calendário principal.
- Ao ler os eventos retornados, cite naturalmente título, data, horário e descrição quando relevante.
- ${liveCalendarStatus}

Preferências memorizadas do usuário:
${tokenEntry.preferencesSummary || 'Nenhuma preferência adicional informada.'}
`.trim();

    let closed = false;
    let sessionRef: any = null;
    let audioPacketsIn = 0;
    let audioPacketsOut = 0;
    const pendingClientQueue: Array<{ kind: 'audio' | 'text'; payload: string }> = [];

    const safeSendToClient = (payload: Record<string, unknown>) => {
      if (!closed && clientWs.readyState === WebSocket.OPEN) {
        clientWs.send(JSON.stringify(payload));
      }
    };

    const forwardToGeminiSession = (session: any, kind: 'audio' | 'text', payload: string) => {
      if (kind === 'audio') {
        audioPacketsIn++;
        if (audioPacketsIn === 1 || audioPacketsIn % 60 === 0) {
          console.info(
            `[JARVIS Live] Fluxo PCM 16kHz recebido do cliente (pacotes=${audioPacketsIn}, base64Len=${payload.length})`
          );
        }
        session.sendRealtimeInput({
          audio: {
            data: payload,
            mimeType: 'audio/pcm;rate=16000',
          },
        });
      } else {
        console.info(`[JARVIS Live] Turno de texto enviado ao Gemini Live (${payload.length} chars)`);
        session.sendClientContent({
          turns: [{ role: 'user', parts: [{ text: payload }] }],
          turnComplete: true,
        });
      }
    };

    // Anexa handlers WebSocket IMEDIATAMENTE para não perder pacotes iniciais durante o handshake Gemini Live
    clientWs.on('message', (rawData) => {
      if (closed) return;
      try {
        const msg = JSON.parse(rawData.toString());
        if (msg.type === 'audio' && typeof msg.data === 'string' && msg.data.length > 0) {
          if (sessionRef) {
            forwardToGeminiSession(sessionRef, 'audio', msg.data);
          } else if (pendingClientQueue.length < 64) {
            pendingClientQueue.push({ kind: 'audio', payload: msg.data });
          }
        } else if (msg.type === 'text' && typeof msg.text === 'string' && msg.text.trim()) {
          const cleanText = msg.text.trim().slice(0, 2000);
          if (sessionRef) {
            forwardToGeminiSession(sessionRef, 'text', cleanText);
          } else if (pendingClientQueue.length < 64) {
            pendingClientQueue.push({ kind: 'text', payload: cleanText });
          }
        } else if (msg.type === 'location') {
          activeLocation = {
            lat: typeof msg.lat === 'number' && Number.isFinite(msg.lat) ? msg.lat : activeLocation?.lat,
            lon: typeof msg.lon === 'number' && Number.isFinite(msg.lon) ? msg.lon : activeLocation?.lon,
            city: typeof msg.city === 'string' ? msg.city.trim().slice(0, 120) : activeLocation?.city,
            permissionGranted:
              typeof msg.permissionGranted === 'boolean'
                ? msg.permissionGranted
                : activeLocation?.permissionGranted,
          };
        } else if (msg.type === 'calendar_session') {
          activeCalendarAuth = {
            ...activeCalendarAuth,
            sessionId:
              typeof msg.sessionId === 'string'
                ? msg.sessionId.trim() || undefined
                : activeCalendarAuth.sessionId,
            bearerAccessToken:
              typeof msg.accessToken === 'string'
                ? msg.accessToken.trim() || undefined
                : activeCalendarAuth.bearerAccessToken,
            timeZone:
              typeof msg.timeZone === 'string' && msg.timeZone.trim()
                ? msg.timeZone.trim()
                : activeCalendarAuth.timeZone,
          };
        } else if (msg.type === 'end') {
          console.info('[JARVIS Live] Encerramento solicitado pelo cliente.');
          closed = true;
          pendingClientQueue.length = 0;
          try {
            sessionRef?.close();
          } catch (_) {}
          if (clientWs.readyState === WebSocket.OPEN) {
            clientWs.close(1000, 'Ended by client');
          }
        }
      } catch (parseErr) {
        console.warn('[JARVIS Live] Mensagem inválida do cliente:', parseErr);
      }
    });

    clientWs.on('close', (code, reason) => {
      console.info(
        `[JARVIS Live] WebSocket cliente fechado (code=${code}, reason=${reason?.toString() || 'none'}, inPackets=${audioPacketsIn}, outPackets=${audioPacketsOut})`
      );
      closed = true;
      pendingClientQueue.length = 0;
      if (sessionRef) {
        try {
          sessionRef.close();
        } catch (_) {}
        sessionRef = null;
      }
    });

    clientWs.on('error', (err) => {
      console.warn('[JARVIS Live] Erro no WebSocket cliente:', err?.message || err);
      closed = true;
      pendingClientQueue.length = 0;
      if (sessionRef) {
        try {
          sessionRef.close();
        } catch (_) {}
        sessionRef = null;
      }
    });

    console.info(`[JARVIS Live] Conectando sessão Gemini Live (persona=${tokenEntry.persona}, voice=${voiceName})...`);

    try {
      const session = await ai.live.connect({
        model: 'gemini-3.8-live',
        config: {
          responseModalities: [Modality.AUDIO],
          speechConfig: {
            voiceConfig: {
              prebuiltVoiceConfig: {
                voiceName,
              },
            },
          },
          tools: [{ functionDeclarations: [weatherFunctionDeclaration, calendarFunctionDeclaration] }],
          inputAudioTranscription: {},
          outputAudioTranscription: {},
          systemInstruction: liveSystemInstruction,
        },
        callbacks: {
          onopen: () => {
            console.info(`[JARVIS Live] Canal Gemini Live aberto (voice=${voiceName}).`);
            safeSendToClient({ type: 'ready', voiceName, model: 'gemini-3.8-live' });
          },
          onmessage: async (message: LiveServerMessage) => {
            if (message.toolCall?.functionCalls?.length) {
              const functionResponses: Array<{
                id?: string;
                name: string;
                response: Record<string, any>;
              }> = [];

              for (const call of message.toolCall.functionCalls) {
                const callName = call.name || '';
                console.info('[JARVIS Live] ToolCall recebida:', callName, call.args);
                safeSendToClient({
                  type: 'tool_call',
                  name: callName,
                  args: call.args || {},
                });

                if (callName === 'get_weather_forecast') {
                  const toolOutcome = await executeWeatherToolCall(
                    call.args as Record<string, any>,
                    activeLocation
                  );

                  if (toolOutcome.ok && toolOutcome.weather) {
                    safeSendToClient({
                      type: 'weather_update',
                      weather: toolOutcome.weather,
                    });
                  }

                  functionResponses.push({
                    id: call.id,
                    name: callName,
                    response: toolOutcome.ok
                      ? { weather: toolOutcome.weather }
                      : { error: toolOutcome.error, code: toolOutcome.code },
                  });
                } else if (callName === 'get_calendar_events') {
                  const calOutcome = await executeCalendarToolCall(
                    call.args as Record<string, any>,
                    activeCalendarAuth
                  );

                  if (calOutcome.ok && calOutcome.calendar) {
                    safeSendToClient({
                      type: 'calendar_update',
                      calendar: calOutcome.calendar,
                    });
                  } else if (calOutcome.error) {
                    safeSendToClient({
                      type: 'calendar_error',
                      error: calOutcome.error,
                      code: calOutcome.code,
                    });
                  }

                  functionResponses.push({
                    id: call.id,
                    name: callName,
                    response: calOutcome.ok
                      ? { calendar: calOutcome.calendar }
                      : { error: calOutcome.error, code: calOutcome.code },
                  });
                }
              }

              if (functionResponses.length > 0) {
                try {
                  sessionRef?.sendToolResponse({ functionResponses });
                } catch (toolRespErr: any) {
                  console.warn('[JARVIS Live] Erro ao enviar sendToolResponse:', toolRespErr?.message || toolRespErr);
                }
              }
            }

            const content = message.serverContent;
            if (!content) return;

            if (content.inputTranscription?.text) {
              console.info(`[JARVIS Live] Transcrição entrada: "${content.inputTranscription.text}"`);
              safeSendToClient({
                type: 'input_transcript',
                text: content.inputTranscription.text,
              });
            }

            if (content.outputTranscription?.text) {
              safeSendToClient({
                type: 'output_transcript',
                text: content.outputTranscription.text,
              });
            }

            for (const part of content.modelTurn?.parts ?? []) {
              if (part.inlineData?.data) {
                audioPacketsOut++;
                if (audioPacketsOut === 1) {
                  console.info('[JARVIS Live] Primeiro pacote de áudio 24kHz recebido do Gemini Live.');
                }
                safeSendToClient({
                  type: 'audio',
                  data: part.inlineData.data,
                  mimeType: part.inlineData.mimeType || 'audio/pcm;rate=24000',
                });
              }
            }

            if (content.interrupted) {
              console.info('[JARVIS Live] Fala do assistente interrompida pelo usuário (barge-in).');
              safeSendToClient({ type: 'interrupted' });
            }

            if (content.turnComplete) {
              console.info('[JARVIS Live] Turno concluído.');
              safeSendToClient({ type: 'turn_complete' });
            }
          },
          onerror: (err: any) => {
            console.warn('[JARVIS Live] Erro na sessão Gemini Live:', err?.message || err);
            safeSendToClient({
              type: 'error',
              message: err?.message || 'Falha na conexão em tempo real com Gemini Live.',
            });
          },
          onclose: (ev: any) => {
            console.info('[JARVIS Live] Sessão Gemini Live encerrada:', ev?.reason || ev?.code || 'normal');
            if (!closed) {
              safeSendToClient({ type: 'session_closed' });
              if (clientWs.readyState === WebSocket.OPEN) {
                clientWs.close(1000, 'Gemini Live closed');
              }
            }
          },
        },
      });

      if (closed) {
        try {
          session.close();
        } catch (_) {}
        return;
      }

      sessionRef = session;

      while (pendingClientQueue.length > 0 && !closed) {
        const queued = pendingClientQueue.shift();
        if (queued) {
          forwardToGeminiSession(session, queued.kind, queued.payload);
        }
      }

      if (tokenEntry.initialPrompt) {
        forwardToGeminiSession(session, 'text', tokenEntry.initialPrompt);
      }
    } catch (err: any) {
      console.warn('[JARVIS Live] Falha ao abrir ai.live.connect:', err?.message || err);
      safeSendToClient({
        type: 'error',
        message: err?.message || 'Não foi possível conectar ao Gemini Live.',
      });
      clientWs.close(1011, 'Live connect failed');
      return;
    }
  });

  httpServer.listen(PORT, () => {
    console.log(`[JARVIS Server] Rodando em http://localhost:${PORT} (WebSocket Live ativo em /api/jarvis/live-ws)`);
  });
}

startServer();
