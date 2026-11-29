import React, { useState, useEffect } from 'react';
import {
  Sparkles,
  Shield,
  Layers,
  Database,
  Cpu,
  Power,
  Scan,
  MessageSquare,
  AlertCircle,
  FileCode,
  Radio,
  Play,
  Home,
  X,
} from 'lucide-react';
import { ArcReactorCore } from './components/ArcReactorCore';
import { KartikCommandHome, LiveControlProps } from './components/KartikCommandHome';
import { VoiceAssistant } from './components/VoiceAssistant';
import { VoiceSettingsView } from './components/VoiceSettingsView';
import { ScreenContextSimulator } from './components/ScreenContextSimulator';
import { AuthorizationCenter } from './components/AuthorizationCenter';
import { AndroidControlCenter } from './components/AndroidControlCenter';
import { MemoryManager } from './components/MemoryManager';
import { NativeProjectHub } from './components/NativeProjectHub';
import { FloatingAssistantOverlay } from './components/FloatingAssistantOverlay';
import { IntegrationsConfigCenter } from './components/IntegrationsConfigCenter';
import {
  AndroidPermission,
  AuthorizationCard,
  MemoryItem,
  ActionLog,
  DeviceTelemetry,
  EngineMode,
} from './types/jarvis';
import { VoiceSettings, VOICE_PROFILES } from './types/voice';
import {
  AtmosphericData,
  CalendarConnectionUiState,
  CalendarQueryPayload,
  PersonalizationSettings,
} from './types/system';
import { voiceEngine } from './utils/voiceEngine';
import {
  CALENDAR_READONLY_SCOPE,
  connectGoogleCalendar,
  disconnectGoogleCalendar,
  getCalendarAccessToken,
  getCalendarTimeZone,
  subscribeCalendarAuthUser,
} from './utils/calendarAuth';
import { DeviceLocationState, useJarvisLiveSession } from './hooks/useJarvisLiveSession';

// Initial Seed Data for Permissions
const INITIAL_PERMISSIONS: AndroidPermission[] = [
  {
    id: 'accessibility',
    name: 'Serviço de Acessibilidade',
    androidName: 'android.permission.BIND_ACCESSIBILITY_SERVICE',
    category: 'accessibility',
    description: 'Permite percepção contextual e leitura não-invasiva da tela ativa para antecipar necessidades.',
    granted: true,
    requiredFor: 'Leitura de tela, detecção de perguntas em mensagens e contextos ativos',
    isSpecialAccess: true,
  },
  {
    id: 'overlay',
    name: 'Sobreposição de Aplicativos',
    androidName: 'android.permission.SYSTEM_ALERT_WINDOW',
    category: 'overlay',
    description: 'Permite exibir o botão flutuante holográfico sobre outros aplicativos para comandos instantâneos.',
    granted: true,
    requiredFor: 'Interface flutuante do assistente e HUD de voz',
    isSpecialAccess: true,
  },
  {
    id: 'microphone',
    name: 'Microfone & Voz',
    androidName: 'android.permission.RECORD_AUDIO',
    category: 'core',
    description: 'Permite interação natural por voz em português brasileiro e ativação por comando falado.',
    granted: true,
    requiredFor: 'Comandos de voz e escuta atenta',
    isSpecialAccess: false,
  },
  {
    id: 'notifications',
    name: 'Acesso a Notificações',
    androidName: 'android.permission.BIND_NOTIFICATION_LISTENER_SERVICE',
    category: 'core',
    description: 'Permite ao JARVIS identificar alertas relevantes e sugerir lembretes ou respostas.',
    granted: true,
    requiredFor: 'Monitoramento de alertas autorizados em segundo plano',
    isSpecialAccess: true,
  },
  {
    id: 'screen_capture',
    name: 'Captura de Tela (MediaProjection)',
    androidName: 'android.media.projection.MediaProjection',
    category: 'accessibility',
    description: 'Permite análise multimodal e visual detalhada da tela sob comando específico do usuário.',
    granted: false,
    requiredFor: 'Análise de gráficos e imagens na tela',
    isSpecialAccess: true,
  },
  {
    id: 'background',
    name: 'Execução em Segundo Plano',
    androidName: 'android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS',
    category: 'background',
    description: 'Garante que o JARVIS continue em vigília com notificação permanente no sistema.',
    granted: true,
    requiredFor: 'Operação ininterrupta em segundo plano',
    isSpecialAccess: false,
  },
  {
    id: 'calendar',
    name: 'Google Agenda (Somente Leitura)',
    androidName: 'https://www.googleapis.com/auth/calendar.events.readonly',
    category: 'data',
    description: 'Leitura autorizada do calendário principal via OAuth 2.0 (sem criação, edição ou exclusão).',
    granted: false,
    requiredFor: 'Consultar compromissos de hoje, amanhã ou dias da semana por voz',
    isSpecialAccess: false,
  },
  {
    id: 'location',
    name: 'Localização (GPS Meteorológico)',
    androidName: 'android.permission.ACCESS_FINE_LOCATION',
    category: 'data',
    description: 'Permite consultar a previsão do tempo exata e risco de chuva para sua posição atual.',
    granted: false,
    requiredFor: 'Previsão do tempo e alertas de chuva em tempo real por GPS',
    isSpecialAccess: false,
  },
];

// Initial Seed Data for Memories
const INITIAL_MEMORIES: MemoryItem[] = [
  {
    id: 'mem-1',
    category: 'preference',
    title: 'Estilo de Comunicação',
    content: 'Prefere respostas objetivas, polidas e diretas. Tratar por "Senhor". Evitar rodeios.',
    createdAt: '01/11/2026',
    lastUpdated: '01/11/2026',
    confidence: 1.0,
    sourceApp: 'Configurações de Personalidade',
  },
  {
    id: 'mem-2',
    category: 'routine',
    title: 'Rotina Matinal de Foco',
    content: 'Horário de trabalho focado das 09:00 às 12:00. Sugerir respostas rápidas e silenciar notificações não críticas.',
    createdAt: '02/11/2026',
    lastUpdated: '03/11/2026',
    confidence: 0.95,
    sourceApp: 'Aprendizado de Padrões',
  },
  {
    id: 'mem-3',
    category: 'task',
    title: 'Revisão da Minuta Stark Tech',
    content: 'Revisar custos anexos e encaminhar proposta consolidada até as 10:00 da manhã.',
    createdAt: '04/11/2026',
    lastUpdated: '04/11/2026',
    confidence: 1.0,
    sourceApp: 'WhatsApp / Carlos Mendes',
  },
  {
    id: 'mem-4',
    category: 'reminder',
    title: 'Manutenção do Dispositivo',
    content: 'Limpar caches de aplicativos e verificar integridade da memória local todo domingo.',
    createdAt: '03/11/2026',
    lastUpdated: '03/11/2026',
    confidence: 0.9,
    sourceApp: 'Central de Otimização',
  },
];

// Initial Seed Authorization Card
const INITIAL_AUTH_CARDS: AuthorizationCard[] = [
  {
    id: 'auth-initial-1',
    title: 'Sugestão de Resposta Pendente',
    description: 'Carlos Mendes enviou uma pergunta no WhatsApp aguardando confirmação da proposta comercial.',
    reason: 'Identificada pergunta direta com prazo estipulado para amanhã às 10h.',
    targetApp: 'WhatsApp / Chat de Carlos',
    usedData: 'Mensagem recebida: "Você pode me confirmar se está tudo pronto para eu anexar os custos?"',
    proposedAction: 'Enviar mensagem: "Olá Carlos! Revisei a proposta comercial e os termos estão validados. Pode prosseguir com o anexo."',
    isSensitive: false,
    isFinancial: false,
    status: 'pending',
    timestamp: '14:35',
  },
];

const INITIAL_VOICE_SETTINGS: VoiceSettings = {
  persona: 'masculino',
  speed: VOICE_PROFILES.masculino.defaultRate,
  pitch: VOICE_PROFILES.masculino.defaultPitch,
  volume: VOICE_PROFILES.masculino.defaultVolume,
  autoSpeak: true,
  neuralEngine: 'gemini_3_8_flash_tts',
  enableAudioVisualizer: true,
};

const INITIAL_PERSONALIZATION: PersonalizationSettings = {
  animationIntensity: 'normal',
  soundEffectsEnabled: true,
  interfaceDensity: 'completa',
  customCity: 'São Paulo',
  shortcuts: [
    { id: 'sc-wiki', label: 'Wikipedia', url: 'https://pt.wikipedia.org', category: 'Conhecimento' },
    { id: 'sc-yt', label: 'YouTube', url: 'https://www.youtube.com', category: 'Mídia' },
    { id: 'sc-li', label: 'LinkedIn', url: 'https://www.linkedin.com', category: 'Profissional' },
    { id: 'sc-x', label: 'X / Rede Social', url: 'https://x.com', category: 'Social' },
    { id: 'sc-google', label: 'Navegador Web', url: 'https://www.google.com', category: 'Pesquisa' },
  ],
};

export default function App() {
  const [activeTab, setActiveTab] = useState<
    'home' | 'assistant' | 'voice' | 'screen' | 'authorizations' | 'memory' | 'android' | 'integrations' | 'native_code'
  >('home');
  const [jarvisActive, setJarvisActive] = useState(true);
  const [engineMode, setEngineMode] = useState<EngineMode>('hybrid');
  const [coreStatus, setCoreStatus] = useState<
    'idle' | 'awaiting_wake' | 'listening' | 'thinking' | 'speaking' | 'disabled'
  >('idle');
  const [lastReply, setLastReply] = useState('Às suas ordens, senhor. Todos os módulos locais do JARVIS estão operando com 100% de estabilidade.');
  const [systemNotice, setSystemNotice] = useState<string | null>(null);
  const [chatHistory, setChatHistory] = useState<{ role: 'user' | 'assistant'; text: string; time: string }[]>([
    {
      role: 'assistant',
      text: 'Sistemas online. Estou em vigília em segundo plano, monitorando contextos autorizados e pronto para atendê-lo.',
      time: '14:30',
    },
  ]);

  // Voice Settings State
  const [voiceSettings, setVoiceSettings] = useState<VoiceSettings>(() => {
    const saved = localStorage.getItem('jarvis_voice_settings');
    if (!saved) return INITIAL_VOICE_SETTINGS;
    try {
      const parsed = JSON.parse(saved);
      return {
        ...INITIAL_VOICE_SETTINGS,
        ...parsed,
        neuralEngine: parsed.neuralEngine || 'gemini_3_8_flash_tts',
      };
    } catch {
      return INITIAL_VOICE_SETTINGS;
    }
  });

  // Personalization State
  const [personalization, setPersonalization] = useState<PersonalizationSettings>(() => {
    const saved = localStorage.getItem('jarvis_personalization');
    if (!saved) return INITIAL_PERSONALIZATION;
    try {
      return { ...INITIAL_PERSONALIZATION, ...JSON.parse(saved) };
    } catch {
      return INITIAL_PERSONALIZATION;
    }
  });

  // System State with LocalStorage Persistence
  const [permissions, setPermissions] = useState<AndroidPermission[]>(() => {
    const saved = localStorage.getItem('jarvis_permissions');
    if (!saved) return INITIAL_PERMISSIONS;
    try {
      const parsed: AndroidPermission[] = JSON.parse(saved);
      const missing = INITIAL_PERMISSIONS.filter((p) => !parsed.some((e) => e.id === p.id));
      return [...parsed, ...missing];
    } catch {
      return INITIAL_PERMISSIONS;
    }
  });

  const [memories, setMemories] = useState<MemoryItem[]>(() => {
    const saved = localStorage.getItem('jarvis_memories');
    return saved ? JSON.parse(saved) : INITIAL_MEMORIES;
  });

  const [authCards, setAuthCards] = useState<AuthorizationCard[]>(() => {
    const saved = localStorage.getItem('jarvis_auth_cards');
    return saved ? JSON.parse(saved) : INITIAL_AUTH_CARDS;
  });

  const [historyLogs, setHistoryLogs] = useState<ActionLog[]>(() => {
    const saved = localStorage.getItem('jarvis_history_logs');
    return saved ? JSON.parse(saved) : [];
  });

  const [showFloatingOverlay] = useState(true);
  const [isProcessing, setIsProcessing] = useState(false);

  const [weatherData, setWeatherData] = useState<AtmosphericData | null>(null);
  const [weatherLoading, setWeatherLoading] = useState(false);
  const [weatherError, setWeatherError] = useState<string | null>(null);
  const [deviceLocation, setDeviceLocation] = useState<DeviceLocationState>(() => ({
    city: personalization.customCity || 'São Paulo',
    permissionGranted: false,
  }));

  const [calendarConnection, setCalendarConnection] = useState<CalendarConnectionUiState>({
    connected: false,
    loading: false,
    calendarLabel: 'Calendário Principal',
    accountEmail: null,
    error: null,
    expired: false,
    scope: CALENDAR_READONLY_SCOPE,
  });
  const [calendarData, setCalendarData] = useState<CalendarQueryPayload | null>(null);
  const [calendarRangeQuery, setCalendarRangeQuery] = useState('hoje');

  const fetchWeatherByCity = async (cityName: string, refresh = false) => {
    const trimmed = cityName.trim();
    if (!trimmed) {
      setWeatherError('Informe uma cidade válida para consultar a previsão.');
      return;
    }
    setWeatherLoading(true);
    setWeatherError(null);
    try {
      const resp = await fetch(
        `/api/weather?city=${encodeURIComponent(trimmed)}${refresh ? '&refresh=true' : ''}`
      );
      const data = await resp.json();
      if (!resp.ok) {
        setWeatherError(data.error || 'Não foi possível consultar o clima.');
      } else {
        setWeatherData(data);
        setDeviceLocation((prev) => ({
          ...prev,
          city: data.city || trimmed,
        }));
      }
    } catch {
      setWeatherError('Sem conexão para consultar previsão meteorológica.');
    } finally {
      setWeatherLoading(false);
    }
  };

  const fetchWeatherByGps = (refresh = false) => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setWeatherError('Geolocalização não suportada neste navegador. Informe uma cidade manualmente.');
      return;
    }
    setWeatherLoading(true);
    setWeatherError(null);
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        const lat = pos.coords.latitude;
        const lon = pos.coords.longitude;
        setPermissions((prev) =>
          prev.map((p) => (p.id === 'location' ? { ...p, granted: true } : p))
        );
        try {
          const resp = await fetch(
            `/api/weather?lat=${lat}&lon=${lon}${refresh ? '&refresh=true' : ''}`
          );
          const data = await resp.json();
          if (!resp.ok) {
            setWeatherError(data.error || 'Falha na leitura meteorológica.');
            setDeviceLocation((prev) => ({ ...prev, lat, lon, permissionGranted: true }));
          } else {
            setWeatherData(data);
            setDeviceLocation({
              lat,
              lon,
              city: data.city || personalization.customCity,
              permissionGranted: true,
            });
          }
        } catch {
          setWeatherError('Sem conexão com o serviço meteorológico.');
          setDeviceLocation((prev) => ({ ...prev, lat, lon, permissionGranted: true }));
        } finally {
          setWeatherLoading(false);
        }
      },
      (geoErr) => {
        setPermissions((prev) =>
          prev.map((p) => (p.id === 'location' ? { ...p, granted: false } : p))
        );
        setDeviceLocation((prev) => ({ ...prev, lat: undefined, lon: undefined, permissionGranted: false }));
        const reason =
          geoErr?.code === 1
            ? 'Permissão de localização recusada. Informe uma cidade manualmente.'
            : 'Não foi possível obter sua localização atual. Informe uma cidade manualmente.';
        setWeatherError(reason);
        setWeatherLoading(false);
      },
      { enableHighAccuracy: false, timeout: 8000, maximumAge: 300_000 }
    );
  };

  useEffect(() => {
    let cancelled = false;
    const initWeather = async () => {
      if (typeof navigator !== 'undefined' && navigator.permissions?.query) {
        try {
          const perm = await navigator.permissions.query({ name: 'geolocation' as PermissionName });
          if (!cancelled && perm.state === 'granted') {
            fetchWeatherByGps(false);
            return;
          }
        } catch {
          // Segue para cidade configurada
        }
      }
      if (!cancelled) {
        fetchWeatherByCity(personalization.customCity || 'São Paulo', false);
      }
    };
    initWeather();
    return () => {
      cancelled = true;
    };
  }, []);

  const fetchCalendarEvents = async (dateQuery = calendarRangeQuery) => {
    const token = getCalendarAccessToken();
    setCalendarRangeQuery(dateQuery);
    if (!token) {
      setCalendarConnection((prev) => ({
        ...prev,
        connected: false,
        expired: Boolean(prev.accountEmail),
        loading: false,
        error: prev.accountEmail
          ? 'Sua autorização de leitura expirou. Toque em "Conectar Google Agenda" para renovar.'
          : null,
      }));
      return;
    }

    setCalendarConnection((prev) => ({ ...prev, loading: true, error: null }));
    try {
      const tz = getCalendarTimeZone();
      const resp = await fetch(
        `/api/calendar/events?dateQuery=${encodeURIComponent(dateQuery)}&timeZone=${encodeURIComponent(tz)}`,
        {
          headers: {
            Authorization: `Bearer ${token}`,
            'X-Time-Zone': tz,
          },
        }
      );
      const data = await resp.json();
      if (!resp.ok) {
        const isAuthErr = resp.status === 401 || resp.status === 403 || data.code === 'AUTH_EXPIRED' || data.code === 'NOT_CONNECTED';
        setCalendarConnection((prev) => ({
          ...prev,
          loading: false,
          connected: !isAuthErr && prev.connected,
          expired: isAuthErr,
          error: data.error || 'Não foi possível consultar o Google Agenda.',
        }));
        if (isAuthErr) {
          setPermissions((prev) => prev.map((p) => (p.id === 'calendar' ? { ...p, granted: false } : p)));
        }
      } else {
        setCalendarData(data);
        setCalendarConnection((prev) => ({
          ...prev,
          connected: true,
          loading: false,
          expired: false,
          error: null,
          calendarLabel: data.calendarLabel || prev.calendarLabel,
        }));
        setPermissions((prev) => prev.map((p) => (p.id === 'calendar' ? { ...p, granted: true } : p)));
      }
    } catch {
      setCalendarConnection((prev) => ({
        ...prev,
        loading: false,
        error: 'Sem conexão com o servidor para ler o Google Agenda.',
      }));
    }
  };

  const handleConnectGoogleCalendar = async () => {
    setCalendarConnection((prev) => ({ ...prev, loading: true, error: null }));
    try {
      const result = await connectGoogleCalendar();
      setCalendarConnection({
        connected: result.hasToken,
        loading: false,
        calendarLabel: result.email || 'Calendário Principal',
        accountEmail: result.email,
        error: null,
        expired: false,
        scope: CALENDAR_READONLY_SCOPE,
      });
      setPermissions((prev) => prev.map((p) => (p.id === 'calendar' ? { ...p, granted: true } : p)));
      await fetchCalendarEvents('hoje');
    } catch (err: any) {
      const msg =
        err?.code === 'auth/popup-closed-by-user'
          ? 'Autorização cancelada pelo usuário.'
          : err?.code === 'auth/popup-blocked'
          ? 'O navegador bloqueou a janela de autorização do Google. Permita popups para continuar.'
          : err?.message || 'Não foi possível conectar ao Google Agenda.';
      setCalendarConnection((prev) => ({
        ...prev,
        connected: false,
        loading: false,
        error: msg,
      }));
    }
  };

  const handleDisconnectGoogleCalendar = async () => {
    setCalendarConnection((prev) => ({ ...prev, loading: true }));
    await disconnectGoogleCalendar();
    setCalendarData(null);
    setCalendarConnection({
      connected: false,
      loading: false,
      calendarLabel: 'Calendário Principal',
      accountEmail: null,
      error: null,
      expired: false,
      scope: CALENDAR_READONLY_SCOPE,
    });
    setPermissions((prev) => prev.map((p) => (p.id === 'calendar' ? { ...p, granted: false } : p)));
  };

  useEffect(() => {
    return subscribeCalendarAuthUser((user, hasToken) => {
      if (!user) {
        setCalendarConnection((prev) => ({
          ...prev,
          connected: false,
          accountEmail: null,
          expired: false,
        }));
        setCalendarData(null);
      } else {
        setCalendarConnection((prev) => ({
          ...prev,
          accountEmail: user.email || prev.accountEmail,
          connected: hasToken,
          expired: !hasToken,
        }));
      }
    });
  }, []);

  // Sync to localStorage
  useEffect(() => {
    localStorage.setItem('jarvis_permissions', JSON.stringify(permissions));
  }, [permissions]);

  useEffect(() => {
    localStorage.setItem('jarvis_memories', JSON.stringify(memories));
  }, [memories]);

  useEffect(() => {
    localStorage.setItem('jarvis_auth_cards', JSON.stringify(authCards));
  }, [authCards]);

  useEffect(() => {
    localStorage.setItem('jarvis_history_logs', JSON.stringify(historyLogs));
  }, [historyLogs]);

  useEffect(() => {
    localStorage.setItem('jarvis_voice_settings', JSON.stringify(voiceSettings));
  }, [voiceSettings]);

  useEffect(() => {
    localStorage.setItem('jarvis_personalization', JSON.stringify(personalization));
  }, [personalization]);

  // Telemetry computation
  const telemetry: DeviceTelemetry = {
    jarvisActive,
    engineMode,
    batteryUsageHourly: 1.4,
    ramAllocatedMb: 78,
    backgroundUptimeMinutes: 142,
    lastHeartbeat: new Date().toLocaleTimeString('pt-BR'),
    localInferenceSpeedMs: 24,
  };

  const liveSession = useJarvisLiveSession({
    jarvisActive,
    voiceSettings,
    soundEffectsEnabled: personalization.soundEffectsEnabled,
    memories,
    deviceLocation,
    getCalendarBearerToken: getCalendarAccessToken,
    calendarTimeZone: getCalendarTimeZone(),
    onTurnCommitted: (role, text) => {
      const time = new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
      setChatHistory((prev) => [...prev, { role, text, time }]);
    },
    onReplyUpdated: (reply) => {
      setLastReply(reply);
    },
    onWeatherUpdated: (weather) => {
      setWeatherData(weather);
      setWeatherError(null);
    },
    onCalendarUpdated: (calendar) => {
      setCalendarData(calendar);
      setCalendarConnection((prev) => ({
        ...prev,
        connected: true,
        expired: false,
        error: null,
        calendarLabel: calendar.calendarLabel || prev.calendarLabel,
      }));
    },
    onCalendarAuthError: (code, message) => {
      const isAuthErr = code === 'NOT_CONNECTED' || code === 'AUTH_EXPIRED' || code === 'PERMISSION_DENIED';
      setCalendarConnection((prev) => ({
        ...prev,
        connected: !isAuthErr && prev.connected,
        expired: isAuthErr,
        error: message || prev.error,
      }));
    },
  });

  const liveControl: LiveControlProps = {
    liveState: liveSession.liveState,
    wakeStandbyEnabled: liveSession.wakeStandbyEnabled,
    micPermission: liveSession.micPermission,
    liveUserTranscript: liveSession.liveUserTranscript,
    liveAssistantTranscript: liveSession.liveAssistantTranscript,
    liveError: liveSession.liveError,
    micLevel: liveSession.micLevel,
    diagnosticLogs: liveSession.diagnosticLogs,
    diagnostics: liveSession.diagnostics,
    onToggleWakeStandby: liveSession.toggleWakeStandby,
    onStartLiveSession: () => liveSession.startLiveSession(),
    onEndLiveSession: liveSession.endLiveSession,
    onInterruptSpeech: liveSession.interruptAssistantSpeech,
    onPauseWakeForManualMic: liveSession.pauseWakeMonitorForManualMic,
  };

  const effectiveCoreStatus: typeof coreStatus = !jarvisActive
    ? 'disabled'
    : liveSession.liveState === 'awaiting_wake'
    ? 'awaiting_wake'
    : liveSession.liveState === 'listening'
    ? 'listening'
    : liveSession.liveState === 'connecting' ||
      liveSession.liveState === 'processing' ||
      liveSession.liveState === 'reconnecting'
    ? 'thinking'
    : liveSession.liveState === 'speaking'
    ? 'speaking'
    : coreStatus;

  // Toggle master status
  const handleToggleMasterJarvis = () => {
    const next = !jarvisActive;
    setJarvisActive(next);
    if (!next) {
      liveSession.stopAllVoiceActivity();
      voiceEngine.stop();
      setCoreStatus('disabled');
      setLastReply('JARVIS desativado. Serviços em segundo plano interrompidos.');
    } else {
      setCoreStatus('idle');
      setLastReply('JARVIS reativado. Monitoramento em segundo plano restabelecido.');
    }
  };

  const handleEmergencyStop = () => {
    liveSession.stopAllVoiceActivity();
    voiceEngine.stop();
    setJarvisActive(false);
    setCoreStatus('disabled');
    setAuthCards((prev) => prev.map((c) => (c.status === 'pending' ? { ...c, status: 'rejected' } : c)));
    const emergencyLog: ActionLog = {
      id: 'log-' + Date.now(),
      action: 'PARADA DE EMERGÊNCIA ACIONADA',
      app: 'Android Core / JARVIS Daemon',
      timestamp: new Date().toLocaleTimeString('pt-BR'),
      status: 'auto_blocked',
      details: 'Todas as tarefas, escutas e serviços foram interrompidos instantaneamente pelo usuário.',
    };
    setHistoryLogs((prev) => [emergencyLog, ...prev]);
    setSystemNotice('PARADA DE EMERGÊNCIA EXECUTADA: Todos os serviços do JARVIS foram encerrados.');
  };

  // Queue authorization request from modules
  const handleQueueAuthorization = (
    title: string,
    targetApp: string,
    proposedAction: string,
    reason: string
  ) => {
    const newCard: AuthorizationCard = {
      id: 'auth-' + Date.now(),
      title,
      description: proposedAction,
      reason,
      targetApp,
      usedData: `Solicitação manual via Central de Comando (${targetApp})`,
      proposedAction,
      isSensitive: targetApp.toLowerCase().includes('telefone') || targetApp.toLowerCase().includes('sms'),
      isFinancial: false,
      status: 'pending',
      timestamp: new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
    };
    setAuthCards((prev) => [newCard, ...prev]);
    setSystemNotice(`Ação para ${targetApp} enviada à Central de Autorizações para seu consentimento.`);
  };

  // Handle message sending (Voice or Text)
  const handleSendMessage = async (text: string) => {
    if (!jarvisActive) {
      setSystemNotice('O JARVIS está em espera. Reative o sistema no botão superior direito para enviar comandos.');
      return;
    }

    setIsProcessing(true);
    setCoreStatus('thinking');

    // Add user message to history
    const userMsg = {
      role: 'user' as const,
      text,
      time: new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
    };
    setChatHistory((prev) => [...prev, userMsg]);

    try {
      const calendarToken = getCalendarAccessToken();
      const tz = getCalendarTimeZone();
      const headers: Record<string, string> = {
        'Content-Type': 'application/json',
        'X-Time-Zone': tz,
      };
      if (calendarToken) {
        headers.Authorization = `Bearer ${calendarToken}`;
      }

      const response = await fetch('/api/jarvis/chat', {
        method: 'POST',
        headers,
        body: JSON.stringify({
          message: text,
          history: chatHistory.slice(-4),
          userPreferences: memories.filter((m) => m.category === 'preference'),
          forceLocal: engineMode === 'local',
          location: deviceLocation,
          timeZone: tz,
        }),
      });

      const data = await response.json();
      if (data.weatherData) {
        setWeatherData(data.weatherData);
        setWeatherError(null);
      }
      if (data.calendarData) {
        setCalendarData(data.calendarData);
        setCalendarConnection((prev) => ({
          ...prev,
          connected: true,
          expired: false,
          error: null,
          calendarLabel: data.calendarData.calendarLabel || prev.calendarLabel,
        }));
      } else if (data.calendarError?.message) {
        const isAuthErr =
          data.calendarError.code === 'NOT_CONNECTED' ||
          data.calendarError.code === 'AUTH_EXPIRED' ||
          data.calendarError.code === 'PERMISSION_DENIED';
        setCalendarConnection((prev) => ({
          ...prev,
          connected: !isAuthErr && prev.connected,
          expired: isAuthErr,
          error: data.calendarError.message,
        }));
      }
      const reply = data.reply || 'Às suas ordens, senhor.';
      setLastReply(reply);

      // Add assistant response to history
      const assistantMsg = {
        role: 'assistant' as const,
        text: reply,
        time: new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
      };
      setChatHistory((prev) => [...prev, assistantMsg]);

      // If action was suggested by AI, add to pending authorizations
      if (data.suggestedAction) {
        const newCard: AuthorizationCard = {
          id: 'auth-' + Date.now(),
          title: data.suggestedAction.title || 'Ação Proposta por Voz',
          description: data.suggestedAction.description || reply,
          reason: 'Solicitação efetuada via comando em linguagem natural.',
          targetApp: data.suggestedAction.appName || 'Android OS',
          usedData: text,
          proposedAction: data.suggestedAction.description || reply,
          isSensitive: false,
          isFinancial: false,
          status: 'pending',
          timestamp: new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
        };
        setAuthCards((prev) => [newCard, ...prev]);
      }

      setCoreStatus('idle');
      return reply;
    } catch (err) {
      console.warn('Erro ao processar mensagem:', err);
      const fallback = 'Compreendido, senhor. Registrei seu comando internamente.';
      setLastReply(fallback);
      setCoreStatus('idle');
      return fallback;
    } finally {
      setIsProcessing(false);
    }
  };

  // Authorize action from the Central de Autorizações
  const handleAuthorizeAction = (id: string, updatedAction?: string) => {
    const card = authCards.find((c) => c.id === id);
    if (!card) return;

    setAuthCards((prev) =>
      prev.map((c) =>
        c.id === id
          ? {
              ...c,
              status: updatedAction ? 'edited' : 'authorized',
              proposedAction: updatedAction || c.proposedAction,
            }
          : c
      )
    );

    const log: ActionLog = {
      id: 'log-' + Date.now(),
      action: card.title,
      app: card.targetApp,
      timestamp: new Date().toLocaleTimeString('pt-BR'),
      status: 'executed',
      details: updatedAction
        ? `Ação editada e executada: "${updatedAction}"`
        : `Ação executada com consentimento explícito: "${card.proposedAction}"`,
    };
    setHistoryLogs((prev) => [log, ...prev]);

    const ack = `Ação "${card.title}" autorizada e executada com sucesso no ${card.targetApp}.`;
    setLastReply(ack);
  };

  const handleRejectAction = (id: string) => {
    const card = authCards.find((c) => c.id === id);
    if (!card) return;

    setAuthCards((prev) => prev.map((c) => (c.id === id ? { ...c, status: 'rejected' } : c)));

    const log: ActionLog = {
      id: 'log-' + Date.now(),
      action: card.title,
      app: card.targetApp,
      timestamp: new Date().toLocaleTimeString('pt-BR'),
      status: 'declined',
      details: 'Ação cancelada pelo proprietário.',
    };
    setHistoryLogs((prev) => [log, ...prev]);
    setLastReply(`Ação cancelada conforme sua determinação, senhor.`);
  };

  // Memory Handlers
  const handleAddMemory = (item: Omit<MemoryItem, 'id' | 'createdAt' | 'lastUpdated'>) => {
    const newMem: MemoryItem = {
      ...item,
      id: 'mem-' + Date.now(),
      createdAt: new Date().toLocaleDateString('pt-BR'),
      lastUpdated: new Date().toLocaleDateString('pt-BR'),
    };
    setMemories((prev) => [newMem, ...prev]);
  };

  const handleUpdateMemory = (id: string, updated: Partial<MemoryItem>) => {
    setMemories((prev) => prev.map((m) => (m.id === id ? { ...m, ...updated } : m)));
  };

  const handleDeleteMemory = (id: string) => {
    setMemories((prev) => prev.filter((m) => m.id !== id));
  };

  const handleClearAllMemories = () => {
    setMemories([]);
  };

  const handleTogglePermission = (id: string) => {
    setPermissions((prev) =>
      prev.map((p) => (p.id === id ? { ...p, granted: !p.granted } : p))
    );
  };

  const pendingAuthCount = authCards.filter((c) => c.status === 'pending').length;

  return (
    <div className="min-h-screen bg-[#05080e] text-slate-100 flex flex-col selection:bg-cyan-500/30 selection:text-cyan-200">
      {/* Top Bar Contract (1 row, 3 zones: Brand, 4-5 single-line links, 1 primary action) */}
      <header className="sticky top-0 z-40 bg-[#070b13]/90 border-b border-cyan-500/20 backdrop-blur-md">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between gap-8">
          {/* Zone 1: Brand Wordmark (Single text element) */}
          <div className="flex items-center gap-2 shrink-0">
            <span className="text-xl font-bold tracking-widest text-transparent bg-clip-text bg-gradient-to-r from-cyan-400 via-cyan-200 to-sky-400 font-mono whitespace-nowrap">
              J.A.R.V.I.S.
            </span>
            <span className="hidden sm:inline-block text-[10px] font-mono text-cyan-400/80 px-2 py-0.5 rounded bg-cyan-950/60 border border-cyan-500/30">
              Android OS
            </span>
          </div>

          {/* Zone 2: Navigation Links (Single-line, no two-line wraps) */}
          <nav className="hidden lg:flex items-center gap-4 text-xs font-mono overflow-x-auto">
            <button
              onClick={() => setActiveTab('home')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer flex items-center gap-1.5 ${
                activeTab === 'home' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              <Home className="w-3.5 h-3.5" />
              <span>Central Kartik</span>
            </button>
            <button
              onClick={() => setActiveTab('assistant')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer ${
                activeTab === 'assistant' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              Assistente
            </button>
            <button
              onClick={() => setActiveTab('voice')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer flex items-center gap-1 ${
                activeTab === 'voice' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              <span>Voz</span>
              <span className="text-[10px] font-mono text-cyan-400/80">({voiceSettings.persona === 'masculino' ? 'Mark-V' : 'Friday'})</span>
            </button>
            <button
              onClick={() => setActiveTab('screen')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer ${
                activeTab === 'screen' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              Tela
            </button>
            <button
              onClick={() => setActiveTab('authorizations')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer flex items-center gap-1.5 ${
                activeTab === 'authorizations' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              <span>Autorizações</span>
              {pendingAuthCount > 0 && (
                <span className="text-[10px] font-bold px-1.5 py-0.2 rounded-full bg-amber-400 text-slate-950">
                  {pendingAuthCount}
                </span>
              )}
            </button>
            <button
              onClick={() => setActiveTab('memory')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer ${
                activeTab === 'memory' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              Memória
            </button>
            <button
              onClick={() => setActiveTab('android')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer ${
                activeTab === 'android' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              Android
            </button>
            <button
              onClick={() => setActiveTab('integrations')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer ${
                activeTab === 'integrations' ? 'text-cyan-400 font-bold border-b border-cyan-400 pb-0.5' : 'text-slate-400'
              }`}
            >
              Integrações
            </button>
            <button
              onClick={() => setActiveTab('native_code')}
              className={`hover:text-cyan-300 transition-colors whitespace-nowrap cursor-pointer flex items-center gap-1 text-emerald-400 ${
                activeTab === 'native_code' ? 'font-bold border-b border-emerald-400 pb-0.5' : ''
              }`}
            >
              <FileCode className="w-3.5 h-3.5" />
              <span>APK Kotlin</span>
            </button>
          </nav>

          {/* Zone 3: 1 Primary Action (Master State Switch) */}
          <div className="flex items-center gap-3 shrink-0">
            <button
              onClick={handleToggleMasterJarvis}
              className={`px-3.5 py-1.5 rounded-xl text-xs font-mono font-bold flex items-center gap-2 transition-all cursor-pointer whitespace-nowrap ${
                jarvisActive
                  ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/50 hover:bg-cyan-500/30'
                  : 'bg-slate-800 text-slate-400 border border-slate-700 hover:text-slate-200'
              }`}
              title="Ativar/Desativar serviços do JARVIS"
            >
              <Power className="w-3.5 h-3.5" />
              <span>{jarvisActive ? 'JARVIS ATIVADO' : 'JARVIS EM ESPERA'}</span>
            </button>
          </div>
        </div>

        {/* Mobile Sub-Navigation Bar */}
        <div className="lg:hidden flex items-center gap-2 px-4 py-2 border-t border-slate-800/80 overflow-x-auto text-xs font-mono scrollbar-none">
          <button
            onClick={() => setActiveTab('home')}
            className={`px-2.5 py-1 rounded-lg shrink-0 ${activeTab === 'home' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            Central Kartik
          </button>
          <button
            onClick={() => setActiveTab('assistant')}
            className={`px-2.5 py-1 rounded-lg shrink-0 ${activeTab === 'assistant' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            Assistente
          </button>
          <button
            onClick={() => setActiveTab('voice')}
            className={`px-2.5 py-1 rounded-lg shrink-0 ${activeTab === 'voice' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            Voz & Áudio
          </button>
          <button
            onClick={() => setActiveTab('screen')}
            className={`px-2.5 py-1 rounded-lg shrink-0 ${activeTab === 'screen' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            Leitura de Tela
          </button>
          <button
            onClick={() => setActiveTab('authorizations')}
            className={`px-2.5 py-1 rounded-lg shrink-0 flex items-center gap-1 ${activeTab === 'authorizations' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            <span>Autorizações</span>
            {pendingAuthCount > 0 && <span className="bg-amber-400 text-slate-950 px-1 rounded-full text-[10px]">{pendingAuthCount}</span>}
          </button>
          <button
            onClick={() => setActiveTab('memory')}
            className={`px-2.5 py-1 rounded-lg shrink-0 ${activeTab === 'memory' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            Memória
          </button>
          <button
            onClick={() => setActiveTab('android')}
            className={`px-2.5 py-1 rounded-lg shrink-0 ${activeTab === 'android' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            Controle Android
          </button>
          <button
            onClick={() => setActiveTab('integrations')}
            className={`px-2.5 py-1 rounded-lg shrink-0 ${activeTab === 'integrations' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400'}`}
          >
            Integrações
          </button>
          <button
            onClick={() => setActiveTab('native_code')}
            className={`px-2.5 py-1 rounded-lg shrink-0 text-emerald-400 ${activeTab === 'native_code' ? 'bg-emerald-500 text-slate-950 font-bold' : ''}`}
          >
            Projeto APK
          </button>
        </div>
      </header>

      {/* Main Content Area */}
      <main className="flex-1 max-w-7xl w-full mx-auto p-4 sm:p-6 lg:p-8 space-y-4">
        {systemNotice && (
          <div className="flex items-center justify-between gap-3 bg-cyan-950/60 border border-cyan-500/40 rounded-xl px-4 py-2.5 text-xs font-mono text-cyan-100">
            <span>{systemNotice}</span>
            <button
              onClick={() => setSystemNotice(null)}
              aria-label="Fechar aviso"
              className="p-1 text-cyan-300 hover:text-white cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          </div>
        )}

        {activeTab === 'home' && (
          <KartikCommandHome
            jarvisActive={jarvisActive}
            engineMode={engineMode}
            coreStatus={effectiveCoreStatus}
            onStatusChange={(st) => setCoreStatus(st)}
            onSendMessage={handleSendMessage}
            isProcessing={isProcessing}
            chatHistory={chatHistory}
            lastReply={lastReply}
            voiceSettings={voiceSettings}
            onUpdateVoiceSettings={(newSettings) => setVoiceSettings(newSettings)}
            personalization={personalization}
            onUpdatePersonalization={(newPers) => setPersonalization(newPers)}
            onNavigateTab={(tab) => setActiveTab(tab)}
            onQueueAuthorization={handleQueueAuthorization}
            pendingAuthCount={pendingAuthCount}
            memoryCount={memories.length}
            liveControl={liveControl}
            weatherState={{
              weather: weatherData,
              loading: weatherLoading,
              error: weatherError,
              onFetchByCity: (city, refresh) => {
                setDeviceLocation((prev) => ({ ...prev, city }));
                fetchWeatherByCity(city, refresh);
              },
              onFetchByGps: (refresh) => fetchWeatherByGps(refresh),
            }}
            calendarState={{
              connection: calendarConnection,
              data: calendarData,
              activeRangeQuery: calendarRangeQuery,
              onConnect: handleConnectGoogleCalendar,
              onDisconnect: handleDisconnectGoogleCalendar,
              onFetchEvents: fetchCalendarEvents,
            }}
          />
        )}

        {activeTab === 'assistant' && (
          <div className="space-y-6">
            {/* Holographic Arc Reactor Hero Section */}
            <div className="bg-gradient-to-b from-[#09111c] to-[#060a12] border border-cyan-500/30 rounded-3xl p-6 sm:p-8 shadow-2xl relative overflow-hidden">
              <div className="relative z-10 flex flex-col lg:flex-row items-center justify-between gap-8">
                {/* Left: Personality & Status */}
                <div className="space-y-4 max-w-xl text-center lg:text-left">
                  <div className="inline-flex items-center gap-2 text-xs font-mono text-cyan-400 bg-cyan-950/60 border border-cyan-500/30 px-3 py-1.5 rounded-full">
                    <Sparkles className="w-3.5 h-3.5" />
                    <span>Personalidade: Educado, Objetivo, Proativo e Confiável</span>
                  </div>

                  <h1 className="text-3xl sm:text-4xl font-extrabold text-slate-100 tracking-tight font-sans">
                    Seu Assistente Pessoal Inteligente para Android
                  </h1>

                  <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
                    Inspirado no lendário sistema JARVIS. Integrado nativamente ao smartphone, 
                    compreende contextos em tempo real, monitora em segundo plano e prepara ações que somente são executadas mediante o seu consentimento.
                  </p>

                  {/* Mode and Status Indicators */}
                  <div className="flex flex-wrap items-center justify-center lg:justify-start gap-3 pt-2 text-xs font-mono">
                    <div className="flex items-center gap-2 px-3 py-1.5 rounded-xl bg-slate-950/80 border border-cyan-500/30">
                      <span className="text-slate-400">Motor:</span>
                      <span className="text-cyan-300 font-bold uppercase">
                        {engineMode === 'local' ? 'Gemma 2B Local (Int4 GPU)' : engineMode === 'cloud' ? 'Gemini 4 Hydrogen' : 'Híbrido Autônomo'}
                      </span>
                    </div>

                    <div className="flex items-center gap-2 px-3 py-1.5 rounded-xl bg-slate-950/80 border border-slate-800">
                      <span className="text-slate-400">Voz:</span>
                      <span className="text-cyan-400 font-bold uppercase">
                        {voiceSettings.persona === 'masculino' ? 'JARVIS (Mark-V)' : 'Friday (Mark-II)'}
                      </span>
                    </div>

                    <div className="flex items-center gap-2 px-3 py-1.5 rounded-xl bg-slate-950/80 border border-slate-800">
                      <span className="text-slate-400">Memória Local:</span>
                      <span className="text-emerald-400 font-bold">{memories.length} registros seguros</span>
                    </div>

                    <div className="flex items-center gap-2 px-3 py-1.5 rounded-xl bg-slate-950/80 border border-slate-800">
                      <span className="text-slate-400">Autorizações:</span>
                      <span className="text-amber-400 font-bold">{pendingAuthCount} pendentes</span>
                    </div>
                  </div>
                </div>

                {/* Right: Interactive Arc Reactor Core */}
                <div className="shrink-0 flex flex-col items-center">
                  <ArcReactorCore
                    status={effectiveCoreStatus}
                    engineMode={engineMode}
                    animationIntensity={personalization.animationIntensity}
                    onClick={() => {
                      if (liveSession.liveState === 'speaking') {
                        liveSession.interruptAssistantSpeech();
                        return;
                      }
                      if (liveSession.liveState === 'awaiting_wake') {
                        liveSession.startLiveSession();
                        return;
                      }
                      if (coreStatus === 'idle') {
                        setCoreStatus('listening');
                      } else {
                        voiceEngine.stop();
                        setCoreStatus('idle');
                      }
                    }}
                    size={220}
                  />
                  <div className="text-[11px] font-mono text-slate-400 mt-2">
                    Toque no reator para alternar escuta ou interromper fala
                  </div>
                </div>
              </div>
            </div>

            {/* Split Grid: Voice & Text Interaction + Recent Conversation History */}
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
              {/* Voice & Manual Assistant Console */}
              <div className="lg:col-span-7">
                <VoiceAssistant
                  onSendMessage={handleSendMessage}
                  isProcessing={isProcessing}
                  onStatusChange={(st: 'idle' | 'listening' | 'thinking' | 'speaking') => setCoreStatus(st)}
                  lastReply={lastReply}
                  voiceSettings={voiceSettings}
                  onUpdateVoiceSettings={(newSettings) => setVoiceSettings(newSettings)}
                  onOpenVoiceSettings={() => setActiveTab('voice')}
                  onToggleAutoSpeak={() =>
                    setVoiceSettings((prev) => ({ ...prev, autoSpeak: !prev.autoSpeak }))
                  }
                  jarvisActive={jarvisActive}
                  liveControl={liveControl}
                />
              </div>

              {/* Chat and Action Stream */}
              <div className="lg:col-span-5 bg-slate-900/60 border border-slate-800 rounded-2xl p-5 backdrop-blur-md flex flex-col h-[480px]">
                <div className="flex items-center justify-between pb-3 border-b border-slate-800 mb-3">
                  <div className="flex items-center gap-2">
                    <MessageSquare className="w-4 h-4 text-cyan-400" />
                    <span className="text-xs font-mono text-cyan-300 uppercase font-semibold">
                      Registro de Diálogo & Contexto
                    </span>
                  </div>
                  <span className="text-[10px] font-mono text-slate-500">
                    Memória de Sessão
                  </span>
                </div>

                {/* Messages Feed */}
                <div className="flex-1 overflow-y-auto space-y-3 pr-1">
                  {chatHistory.map((msg, i) => (
                    <div
                      key={i}
                      className={`p-3 rounded-2xl text-xs leading-relaxed ${
                        msg.role === 'user'
                          ? 'bg-cyan-950/50 border border-cyan-500/30 text-slate-100 ml-6'
                          : 'bg-slate-950/80 border border-slate-800 text-slate-200 mr-6'
                      }`}
                    >
                      <div className="flex items-center justify-between text-[10px] font-mono text-slate-400 mb-1">
                        <span>{msg.role === 'user' ? 'Você' : 'JARVIS'} · {msg.time}</span>
                        {msg.role === 'assistant' && (
                          <button
                            type="button"
                            onClick={() => voiceEngine.speak(msg.text, voiceSettings)}
                            className="inline-flex items-center gap-1 text-cyan-400 hover:text-cyan-200 cursor-pointer"
                            title="Ouvir resposta do JARVIS"
                          >
                            <Play className="w-3 h-3 fill-current" />
                            <span>Ouvir</span>
                          </button>
                        )}
                      </div>
                      <p>{msg.text}</p>
                    </div>
                  ))}
                </div>

                {/* Footer status notice */}
                <div className="pt-3 border-t border-slate-800 text-[11px] font-mono text-slate-400 flex items-center justify-between">
                  <span>Filosofia: OBSERVAR · SUGERIR · PEDIR AUTORIZAÇÃO</span>
                  <span className="text-cyan-400">100% Auditável</span>
                </div>
              </div>
            </div>
          </div>
        )}

        {activeTab === 'voice' && (
          <VoiceSettingsView
            settings={voiceSettings}
            onUpdateSettings={(newSettings: VoiceSettings) => setVoiceSettings(newSettings)}
          />
        )}

        {activeTab === 'screen' && (
          <ScreenContextSimulator
            onSuggestAction={(card) => {
              setAuthCards((prev) => [card, ...prev]);
              setActiveTab('authorizations');
            }}
            onScreenScanned={(data) => {
              setLastReply(`Tela do ${data.appName} examinada com sucesso. Identifiquei os elementos e preparei uma sugestão contextual.`);
            }}
            isScanning={isProcessing}
            engineMode={engineMode}
          />
        )}

        {activeTab === 'authorizations' && (
          <AuthorizationCenter
            cards={authCards}
            onAuthorize={handleAuthorizeAction}
            onReject={handleRejectAction}
            historyLogs={historyLogs}
          />
        )}

        {activeTab === 'memory' && (
          <MemoryManager
            memories={memories}
            onAddMemory={handleAddMemory}
            onUpdateMemory={handleUpdateMemory}
            onDeleteMemory={handleDeleteMemory}
            onClearAll={handleClearAllMemories}
          />
        )}

        {activeTab === 'android' && (
          <AndroidControlCenter
            permissions={permissions}
            onTogglePermission={handleTogglePermission}
            telemetry={telemetry}
            onToggleMasterJarvis={handleToggleMasterJarvis}
            onEmergencyStop={handleEmergencyStop}
            onToggleEngineMode={(mode) => setEngineMode(mode)}
          />
        )}

        {activeTab === 'integrations' && <IntegrationsConfigCenter />}

        {activeTab === 'native_code' && <NativeProjectHub />}
      </main>

      {/* Floating Assistant Overlay (simulating Android SYSTEM_ALERT_WINDOW) */}
      {showFloatingOverlay && jarvisActive && (
        <FloatingAssistantOverlay
          onSendMessage={handleSendMessage}
          onTriggerScreenAnalysis={() => setActiveTab('screen')}
          onOpenSettings={() => setActiveTab('android')}
          lastReply={lastReply}
        />
      )}

      {/* Footer */}
      <footer className="border-t border-slate-900 bg-[#04060a] py-6 px-4">
        <div className="max-w-7xl mx-auto flex flex-col sm:flex-row items-center justify-between gap-4 text-xs font-mono text-slate-500">
          <div>
            <span>JARVIS — Seu Assistente Pessoal Inteligente</span>
            <span className="mx-2">·</span>
            <span>Arquitetura Nativa Android em Kotlin & Compose</span>
          </div>

          <div className="flex items-center gap-4">
            <button
              onClick={() => setActiveTab('native_code')}
              className="text-cyan-400 hover:underline cursor-pointer"
            >
              Baixar Projeto Android Studio
            </button>
            <span>·</span>
            <span>Licença de Uso Pessoal</span>
          </div>
        </div>
      </footer>
    </div>
  );
}
