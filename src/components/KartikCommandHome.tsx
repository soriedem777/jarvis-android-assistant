import React, { useState, useEffect, useRef } from 'react';
import {
  Mic,
  MicOff,
  Send,
  Volume2,
  VolumeX,
  Square,
  Play,
  Cpu,
  Battery,
  BatteryCharging,
  HardDrive,
  Wifi,
  WifiOff,
  FolderOpen,
  FileText,
  Film,
  Music,
  Image as ImageIcon,
  Download,
  Mail,
  MessageCircle,
  Phone,
  MessageSquare,
  Globe,
  ExternalLink,
  CloudSun,
  MapPin,
  RefreshCw,
  Sliders,
  Plus,
  Trash2,
  AppWindow,
  ShieldCheck,
  Maximize2,
  Minimize2,
  Loader2,
  CloudRain,
  Droplets,
  CalendarDays,
  CheckCircle2,
  LogOut,
  Clock,
  Lock,
} from 'lucide-react';
import { ArcReactorCore } from './ArcReactorCore';
import { LiveConversationBar } from './LiveConversationBar';
import {
  AudioDiagnosticEntry,
  AudioDiagnosticsSummary,
  LiveVoiceState,
  MicPermissionState,
} from '../hooks/useJarvisLiveSession';
import { EngineMode } from '../types/jarvis';
import { VoiceSettings, VOICE_PROFILES } from '../types/voice';
import {
  PersonalizationSettings,
  RealSystemStatus,
  AtmosphericData,
  CalendarConnectionUiState,
  CalendarQueryPayload,
  AnimationIntensity,
  InterfaceDensity,
  InternetShortcut,
} from '../types/system';
import { voiceEngine, VoicePlaybackState } from '../utils/voiceEngine';

interface ChatMessageItem {
  role: 'user' | 'assistant';
  text: string;
  time: string;
}

export interface LiveControlProps {
  liveState: LiveVoiceState;
  wakeStandbyEnabled: boolean;
  micPermission: MicPermissionState;
  liveUserTranscript: string;
  liveAssistantTranscript: string;
  liveError: string | null;
  micLevel: number;
  diagnosticLogs?: AudioDiagnosticEntry[];
  diagnostics?: AudioDiagnosticsSummary;
  onToggleWakeStandby: () => void;
  onStartLiveSession: () => void;
  onEndLiveSession: () => void;
  onInterruptSpeech: () => void;
  onPauseWakeForManualMic?: () => void;
}

export interface SharedWeatherState {
  weather: AtmosphericData | null;
  loading: boolean;
  error: string | null;
  onFetchByCity: (city: string, refresh?: boolean) => void;
  onFetchByGps: (refresh?: boolean) => void;
}

export interface SharedCalendarState {
  connection: CalendarConnectionUiState;
  data: CalendarQueryPayload | null;
  activeRangeQuery: string;
  onConnect: () => void;
  onDisconnect: () => void;
  onFetchEvents: (dateQuery: string) => void;
}

interface KartikCommandHomeProps {
  jarvisActive: boolean;
  engineMode: EngineMode;
  coreStatus: 'idle' | 'awaiting_wake' | 'listening' | 'thinking' | 'speaking' | 'disabled';
  onStatusChange: (status: 'idle' | 'listening' | 'thinking' | 'speaking') => void;
  onSendMessage: (text: string) => Promise<string | void>;
  isProcessing: boolean;
  chatHistory: ChatMessageItem[];
  lastReply: string;
  voiceSettings: VoiceSettings;
  onUpdateVoiceSettings: (settings: VoiceSettings) => void;
  personalization: PersonalizationSettings;
  onUpdatePersonalization: (settings: PersonalizationSettings) => void;
  onNavigateTab: (
    tab: 'home' | 'assistant' | 'voice' | 'screen' | 'authorizations' | 'memory' | 'android' | 'native_code'
  ) => void;
  onQueueAuthorization: (title: string, targetApp: string, proposedAction: string, reason: string) => void;
  pendingAuthCount: number;
  memoryCount: number;
  liveControl?: LiveControlProps;
  weatherState?: SharedWeatherState;
  calendarState?: SharedCalendarState;
}

function formatStorageMb(mb: number | null): string {
  if (mb === null || Number.isNaN(mb)) return 'Indisponível';
  if (mb >= 1024) return `${(mb / 1024).toFixed(1)} GB`;
  return `${Math.round(mb)} MB`;
}

export const KartikCommandHome: React.FC<KartikCommandHomeProps> = ({
  jarvisActive,
  engineMode,
  coreStatus,
  onStatusChange,
  onSendMessage,
  isProcessing,
  chatHistory,
  lastReply,
  voiceSettings,
  onUpdateVoiceSettings,
  personalization,
  onUpdatePersonalization,
  onNavigateTab,
  onQueueAuthorization,
  pendingAuthCount,
  memoryCount,
  liveControl,
  weatherState,
  calendarState,
}) => {
  const [systemStatus, setSystemStatus] = useState<RealSystemStatus>(() => {
    const now = new Date();
    return {
      dateFormatted: now.toLocaleDateString('pt-BR'),
      timeFormatted: now.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit', second: '2-digit' }),
      weekdayFormatted: now.toLocaleDateString('pt-BR', { weekday: 'long' }),
      batterySupported: false,
      batteryLevel: null,
      batteryCharging: null,
      storageSupported: false,
      storageUsedMb: null,
      storageTotalMb: null,
      storageAvailableMb: null,
      online: typeof navigator !== 'undefined' ? navigator.onLine : true,
      connectionType: null,
      downlinkMbps: null,
      cpuCores: typeof navigator !== 'undefined' ? navigator.hardwareConcurrency || 1 : 1,
      deviceMemoryGb: typeof navigator !== 'undefined' ? (navigator as any).deviceMemory ?? null : null,
      platform: typeof navigator !== 'undefined' ? navigator.platform || 'Dispositivo Web/Android' : 'Sistema',
    };
  });

  const [localWeather, setLocalWeather] = useState<AtmosphericData | null>(null);
  const [localWeatherLoading, setLocalWeatherLoading] = useState(false);
  const [localWeatherError, setLocalWeatherError] = useState<string | null>(null);
  const [cityInput, setCityInput] = useState(personalization.customCity || 'São Paulo');

  const weather = weatherState ? weatherState.weather : localWeather;
  const weatherLoading = weatherState ? weatherState.loading : localWeatherLoading;
  const weatherError = weatherState ? weatherState.error : localWeatherError;

  const [isListening, setIsListening] = useState(false);
  const [transcript, setTranscript] = useState('');
  const [inputText, setInputText] = useState('');
  const [playbackState, setPlaybackState] = useState<VoicePlaybackState>(voiceEngine.getPlaybackState());
  const [showPersonalization, setShowPersonalization] = useState(false);
  const [newShortcutLabel, setNewShortcutLabel] = useState('');
  const [newShortcutUrl, setNewShortcutUrl] = useState('');
  const [selectedLocalFiles, setSelectedLocalFiles] = useState<{ name: string; sizeKb: number; type: string }[]>([]);
  const [speechNotice, setSpeechNotice] = useState<string | null>(null);

  const recognitionRef = useRef<any>(null);
  const transcriptRef = useRef('');
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const commandInputRef = useRef<HTMLInputElement | null>(null);
  const chatScrollRef = useRef<HTMLDivElement | null>(null);

  // 1. Live Clock, Real Battery, Real Storage & Real Network Telemetry
  useEffect(() => {
    const updateClockAndNetwork = () => {
      const now = new Date();
      const conn = (navigator as any).connection || (navigator as any).mozConnection || (navigator as any).webkitConnection;
      setSystemStatus((prev) => ({
        ...prev,
        dateFormatted: now.toLocaleDateString('pt-BR'),
        timeFormatted: now.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit', second: '2-digit' }),
        weekdayFormatted: now.toLocaleDateString('pt-BR', { weekday: 'long' }),
        online: navigator.onLine,
        connectionType: conn?.effectiveType ? String(conn.effectiveType).toUpperCase() : null,
        downlinkMbps: typeof conn?.downlink === 'number' ? conn.downlink : null,
      }));
    };

    updateClockAndNetwork();
    const timer = setInterval(updateClockAndNetwork, 1000);
    window.addEventListener('online', updateClockAndNetwork);
    window.addEventListener('offline', updateClockAndNetwork);

    // Real Battery Status API
    let batteryObj: any = null;
    const updateBattery = () => {
      if (!batteryObj) return;
      setSystemStatus((prev) => ({
        ...prev,
        batterySupported: true,
        batteryLevel: Math.round(batteryObj.level * 100),
        batteryCharging: Boolean(batteryObj.charging),
      }));
    };

    if (typeof (navigator as any).getBattery === 'function') {
      (navigator as any)
        .getBattery()
        .then((bat: any) => {
          batteryObj = bat;
          updateBattery();
          bat.addEventListener('levelchange', updateBattery);
          bat.addEventListener('chargingchange', updateBattery);
        })
        .catch(() => {});
    }

    // Real Storage Estimate API
    if (navigator.storage && typeof navigator.storage.estimate === 'function') {
      navigator.storage
        .estimate()
        .then((est) => {
          const totalMb = est.quota ? est.quota / (1024 * 1024) : null;
          const usedMb = est.usage !== undefined ? est.usage / (1024 * 1024) : null;
          const availMb = totalMb !== null && usedMb !== null ? Math.max(0, totalMb - usedMb) : null;
          setSystemStatus((prev) => ({
            ...prev,
            storageSupported: true,
            storageTotalMb: totalMb,
            storageUsedMb: usedMb,
            storageAvailableMb: availMb,
          }));
        })
        .catch(() => {});
    }

    return () => {
      clearInterval(timer);
      window.removeEventListener('online', updateClockAndNetwork);
      window.removeEventListener('offline', updateClockAndNetwork);
      if (batteryObj) {
        batteryObj.removeEventListener('levelchange', updateBattery);
        batteryObj.removeEventListener('chargingchange', updateBattery);
      }
    };
  }, []);

  // 2. Sync voice playback state
  useEffect(() => {
    const unsub = voiceEngine.onStateChange((st) => {
      setPlaybackState(st);
      if (st === 'speaking') {
        onStatusChange('speaking');
      } else if (st === 'loading') {
        onStatusChange('thinking');
      } else if (!isListening && !isProcessing) {
        onStatusChange('idle');
      }
    });
    return () => unsub();
  }, [isListening, isProcessing, onStatusChange]);

  // 3. Auto-scroll chat feed
  useEffect(() => {
    if (chatScrollRef.current) {
      chatScrollRef.current.scrollTop = chatScrollRef.current.scrollHeight;
    }
  }, [chatHistory]);

  // 4. Weather actions (uses shared App state when provided)
  const fetchWeatherByCity = async (cityName: string, refresh = false) => {
    if (weatherState) {
      weatherState.onFetchByCity(cityName, refresh);
      return;
    }
    if (!cityName.trim()) return;
    setLocalWeatherLoading(true);
    setLocalWeatherError(null);
    try {
      const resp = await fetch(
        `/api/weather?city=${encodeURIComponent(cityName.trim())}${refresh ? '&refresh=true' : ''}`
      );
      const data = await resp.json();
      if (!resp.ok) {
        setLocalWeatherError(data.error || 'Não foi possível consultar o clima.');
      } else {
        setLocalWeather(data);
      }
    } catch {
      setLocalWeatherError('Sem conexão para consultar previsão meteorológica.');
    } finally {
      setLocalWeatherLoading(false);
    }
  };

  const fetchWeatherByGps = () => {
    if (weatherState) {
      weatherState.onFetchByGps(true);
      return;
    }
    if (!navigator.geolocation) {
      setLocalWeatherError('Geolocalização não suportada neste navegador.');
      return;
    }
    setLocalWeatherLoading(true);
    setLocalWeatherError(null);
    navigator.geolocation.getCurrentPosition(
      async (pos) => {
        try {
          const resp = await fetch(
            `/api/weather?lat=${pos.coords.latitude}&lon=${pos.coords.longitude}`
          );
          const data = await resp.json();
          if (!resp.ok) {
            setLocalWeatherError(data.error || 'Falha na leitura meteorológica.');
          } else {
            setLocalWeather(data);
          }
        } catch {
          setLocalWeatherError('Erro ao consultar serviço atmosférico.');
        } finally {
          setLocalWeatherLoading(false);
        }
      },
      () => {
        setLocalWeatherError('Permissão de localização recusada. Informe uma cidade manualmente.');
        setLocalWeatherLoading(false);
      },
      { timeout: 8000 }
    );
  };

  useEffect(() => {
    if (!weatherState) {
      fetchWeatherByCity(personalization.customCity || 'São Paulo');
    }
  }, []);

  // 5. Speech Recognition (PT-BR)
  useEffect(() => {
    const SpeechRecognition =
      (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;

    if (!SpeechRecognition) return;

    const recognition = new SpeechRecognition();
    recognition.lang = 'pt-BR';
    recognition.continuous = false;
    recognition.interimResults = true;

    recognition.onstart = () => {
      setIsListening(true);
      onStatusChange('listening');
    };

    recognition.onresult = (event: any) => {
      let current = '';
      for (let i = 0; i < event.results.length; i++) {
        current += event.results[i][0].transcript;
      }
      transcriptRef.current = current;
      setTranscript(current);
    };

    recognition.onerror = () => {
      setIsListening(false);
      onStatusChange('idle');
    };

    recognition.onend = () => {
      setIsListening(false);
      const finalPrompt = transcriptRef.current.trim();
      transcriptRef.current = '';
      setTranscript('');
      if (finalPrompt) {
        handleSubmitCommand(finalPrompt);
      } else {
        onStatusChange('idle');
      }
    };

    recognitionRef.current = recognition;

    return () => {
      try {
        recognition.abort();
      } catch (_) {}
    };
  }, []);

  const handleSubmitCommand = async (text: string) => {
    if (!text.trim() || isProcessing) return;
    voiceEngine.playUiTone(personalization.soundEffectsEnabled, 'confirm');
    onStatusChange('thinking');
    const reply = await onSendMessage(text.trim());
    // Reproduzir APENAS respostas do assistente JARVIS (nunca mensagens do usuário)
    if (reply && typeof reply === 'string' && voiceSettings.autoSpeak) {
      await voiceEngine.speak(reply, voiceSettings);
    }
  };

  const handleCoreClick = () => {
    if (!jarvisActive) return;
    voiceEngine.playUiTone(personalization.soundEffectsEnabled, 'activate');

    // Se estiver falando em sessão Live, interrompe imediatamente
    if (liveControl?.liveState === 'speaking') {
      liveControl.onInterruptSpeech();
      return;
    }
    // Se sessão Live estiver ativa (ouvindo/processando/conectando), não abre segundo SpeechRecognition concorrente
    if (
      liveControl?.liveState === 'connecting' ||
      liveControl?.liveState === 'listening' ||
      liveControl?.liveState === 'processing' ||
      liveControl?.liveState === 'reconnecting'
    ) {
      liveControl.onEndLiveSession();
      return;
    }
    if (liveControl?.liveState === 'awaiting_wake') {
      liveControl.onStartLiveSession();
      return;
    }

    // Se estiver falando via TTS, interrompe a reprodução ao tocar no núcleo
    if (playbackState === 'speaking' || playbackState === 'loading') {
      voiceEngine.stop();
      onStatusChange('idle');
      return;
    }

    if (!recognitionRef.current) {
      setSpeechNotice('Reconhecimento contínuo de microfone indisponível neste navegador. Use "Conversar ao Vivo" ou digite abaixo.');
      commandInputRef.current?.focus();
      return;
    }

    liveControl?.onPauseWakeForManualMic?.();
    setSpeechNotice(null);
    if (isListening) {
      recognitionRef.current.stop();
    } else {
      transcriptRef.current = '';
      setTranscript('');
      try {
        recognitionRef.current.start();
      } catch (err: any) {
        console.warn('[JARVIS-MIC] Falha ao iniciar reconhecimento manual:', err?.message || err);
        setSpeechNotice('Não foi possível iniciar o reconhecimento manual. Experimente "Conversar ao Vivo".');
      }
    }
  };

  const handleTextFormSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputText.trim() || isProcessing) return;
    const cmd = inputText;
    setInputText('');
    handleSubmitCommand(cmd);
  };

  const handleReplayAssistantReply = (replyText: string) => {
    voiceEngine.playUiTone(personalization.soundEffectsEnabled, 'click');
    voiceEngine.speak(replyText, voiceSettings);
  };

  const handleFilePick = (categoryLabel: string) => {
    voiceEngine.playUiTone(personalization.soundEffectsEnabled, 'click');
    if (fileInputRef.current) {
      fileInputRef.current.setAttribute('data-category', categoryLabel);
      fileInputRef.current.click();
    }
  };

  const onFilesSelected = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;
    const list = Array.from(files).slice(0, 5).map((f) => ({
      name: f.name,
      sizeKb: Math.max(1, Math.round(f.size / 1024)),
      type: f.type || 'arquivo',
    }));
    setSelectedLocalFiles(list);
  };

  const handleAddShortcut = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newShortcutLabel.trim() || !newShortcutUrl.trim()) return;
    const normalizedUrl = newShortcutUrl.startsWith('http')
      ? newShortcutUrl.trim()
      : `https://${newShortcutUrl.trim()}`;
    const updated: InternetShortcut[] = [
      ...personalization.shortcuts,
      {
        id: 'sc-' + Date.now(),
        label: newShortcutLabel.trim(),
        url: normalizedUrl,
        category: 'Personalizado',
      },
    ];
    onUpdatePersonalization({ ...personalization, shortcuts: updated });
    setNewShortcutLabel('');
    setNewShortcutUrl('');
  };

  const handleRemoveShortcut = (id: string) => {
    onUpdatePersonalization({
      ...personalization,
      shortcuts: personalization.shortcuts.filter((s) => s.id !== id),
    });
  };

  const isCompact = personalization.interfaceDensity === 'compacta';

  return (
    <div className="space-y-6">
      {/* Hidden input for real file inspection */}
      <input
        ref={fileInputRef}
        type="file"
        multiple
        className="hidden"
        onChange={onFilesSelected}
      />

      {/* 1. PAINEL PRINCIPAL — SYSTEM STATUS (Kartik's System HUD Bar) */}
      <section
        aria-label="System Status"
        className="bg-[#060c18]/90 border border-cyan-500/30 rounded-2xl p-5 backdrop-blur-md shadow-2xl relative overflow-hidden"
      >
        <div className="grid grid-cols-1 md:grid-cols-12 gap-4 items-center">
          {/* Identity & Clock */}
          <div className="md:col-span-5 space-y-1">
            <div className="flex items-center gap-3 text-xs font-mono text-cyan-400">
              <span className="font-bold tracking-widest">J.A.R.V.I.S.</span>
              <span aria-hidden="true">·</span>
              <span className={jarvisActive ? 'text-emerald-400' : 'text-slate-400'}>
                {jarvisActive ? 'SISTEMA OPERACIONAL ATIVO' : 'EM ESPERA'}
              </span>
            </div>
            <div className="flex items-baseline gap-3">
              <span className="text-3xl sm:text-4xl font-bold font-mono tracking-tight text-white tabular-nums">
                {systemStatus.timeFormatted}
              </span>
              <span className="text-xs sm:text-sm text-cyan-300 capitalize">
                {systemStatus.weekdayFormatted}
              </span>
            </div>
            <div className="text-xs font-mono text-slate-400 tabular-nums">
              {systemStatus.dateFormatted} · {systemStatus.platform}
            </div>
          </div>

          {/* Real Device Telemetry Grid */}
          <div className="md:col-span-7 grid grid-cols-2 sm:grid-cols-3 gap-3">
            {/* Battery */}
            <div className="bg-slate-950/80 border border-cyan-500/20 rounded-xl p-3 space-y-1">
              <div className="flex items-center justify-between text-[11px] font-mono text-slate-400">
                <span>BATERIA</span>
                {systemStatus.batteryCharging ? (
                  <BatteryCharging className="w-4 h-4 text-emerald-400" />
                ) : (
                  <Battery className="w-4 h-4 text-cyan-400" />
                )}
              </div>
              <div className="text-lg font-bold font-mono text-slate-100 tabular-nums">
                {systemStatus.batterySupported && systemStatus.batteryLevel !== null
                  ? `${systemStatus.batteryLevel}%`
                  : 'API Nativa'}
              </div>
              <div className="text-[11px] text-slate-400 truncate">
                {systemStatus.batterySupported
                  ? systemStatus.batteryCharging
                    ? 'Carregando'
                    : 'Em uso'
                  : 'Requer APK Android'}
              </div>
            </div>

            {/* Storage */}
            <div className="bg-slate-950/80 border border-cyan-500/20 rounded-xl p-3 space-y-1">
              <div className="flex items-center justify-between text-[11px] font-mono text-slate-400">
                <span>ARMAZENAMENTO</span>
                <HardDrive className="w-4 h-4 text-cyan-400" />
              </div>
              <div className="text-lg font-bold font-mono text-slate-100 tabular-nums">
                {systemStatus.storageSupported
                  ? formatStorageMb(systemStatus.storageAvailableMb)
                  : 'Indisponível'}
              </div>
              <div className="text-[11px] text-slate-400 truncate tabular-nums">
                {systemStatus.storageSupported
                  ? `Uso: ${formatStorageMb(systemStatus.storageUsedMb)} / ${formatStorageMb(systemStatus.storageTotalMb)}`
                  : 'Cota web indisponível'}
              </div>
            </div>

            {/* Connectivity */}
            <div className="bg-slate-950/80 border border-cyan-500/20 rounded-xl p-3 space-y-1 col-span-2 sm:col-span-1">
              <div className="flex items-center justify-between text-[11px] font-mono text-slate-400">
                <span>CONECTIVIDADE</span>
                {systemStatus.online ? (
                  <Wifi className="w-4 h-4 text-emerald-400" />
                ) : (
                  <WifiOff className="w-4 h-4 text-rose-400" />
                )}
              </div>
              <div className="text-lg font-bold font-mono text-slate-100">
                {systemStatus.online ? 'ONLINE' : 'OFFLINE'}
              </div>
              <div className="text-[11px] text-slate-400 truncate tabular-nums">
                {systemStatus.online
                  ? `${systemStatus.connectionType || 'Conectado'}${
                      systemStatus.downlinkMbps ? ` · ${systemStatus.downlinkMbps} Mbps` : ''
                    }`
                  : 'Modo local ativo'}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* 2. TOOLBAR DE CONTROLES RÁPIDOS DE INTERFACE & VOZ */}
      <div className="flex flex-wrap items-center justify-between gap-3 bg-[#060c18]/70 border border-slate-800 rounded-2xl px-4 py-3">
        <div className="flex flex-wrap items-center gap-3 text-xs font-mono">
          {/* Ativar / Desativar Voz */}
          <button
            onClick={() => {
              const next = !voiceSettings.autoSpeak;
              if (!next) voiceEngine.stop();
              onUpdateVoiceSettings({ ...voiceSettings, autoSpeak: next });
            }}
            className={`min-h-[40px] px-3.5 py-2 rounded-xl flex items-center gap-2 transition-colors cursor-pointer whitespace-nowrap shrink-0 ${
              voiceSettings.autoSpeak
                ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40'
                : 'bg-slate-900 text-slate-400 border border-slate-700'
            }`}
          >
            {voiceSettings.autoSpeak ? (
              <Volume2 className="w-4 h-4 text-cyan-400" />
            ) : (
              <VolumeX className="w-4 h-4" />
            )}
            <span>{voiceSettings.autoSpeak ? 'Voz Ativada' : 'Voz Desativada'}</span>
          </button>

          {/* Controle de Volume */}
          <div className="flex items-center gap-2 bg-slate-950/90 border border-slate-800 rounded-xl px-3 py-2 min-h-[40px]">
            <span className="text-slate-400 text-[11px]">Volume:</span>
            <input
              type="range"
              min="0"
              max="1"
              step="0.05"
              aria-label="Volume da voz do JARVIS"
              value={voiceSettings.volume}
              onChange={(e) => {
                const vol = parseFloat(e.target.value);
                voiceEngine.setLiveVolume(vol);
                onUpdateVoiceSettings({ ...voiceSettings, volume: vol });
              }}
              className="w-24 h-1.5 bg-slate-800 rounded-lg appearance-none cursor-pointer accent-cyan-400"
            />
            <span className="text-cyan-300 font-bold tabular-nums w-9 text-right">
              {Math.round(voiceSettings.volume * 100)}%
            </span>
          </div>

          {/* Botão Interromper Reprodução */}
          {(playbackState === 'speaking' || playbackState === 'loading') && (
            <button
              onClick={() => voiceEngine.stop()}
              className="min-h-[40px] px-3.5 py-2 rounded-xl bg-amber-500 text-slate-950 font-bold flex items-center gap-1.5 transition-colors cursor-pointer whitespace-nowrap shrink-0"
            >
              <Square className="w-3.5 h-3.5 fill-current" />
              <span>Interromper Áudio</span>
            </button>
          )}
        </div>

        <div className="flex items-center gap-2 text-xs font-mono">
          {/* Compact / Complete toggle */}
          <button
            onClick={() =>
              onUpdatePersonalization({
                ...personalization,
                interfaceDensity: isCompact ? 'completa' : 'compacta',
              })
            }
            className="min-h-[40px] px-3 py-2 rounded-xl bg-slate-900 border border-slate-700 text-slate-200 hover:border-cyan-500/40 flex items-center gap-1.5 transition-colors cursor-pointer whitespace-nowrap shrink-0"
          >
            {isCompact ? <Maximize2 className="w-3.5 h-3.5 text-cyan-400" /> : <Minimize2 className="w-3.5 h-3.5 text-cyan-400" />}
            <span>{isCompact ? 'Modo Completo' : 'Modo Compacto'}</span>
          </button>

          {/* Personalization toggle */}
          <button
            onClick={() => setShowPersonalization(!showPersonalization)}
            className={`min-h-[40px] px-3.5 py-2 rounded-xl border flex items-center gap-1.5 transition-colors cursor-pointer whitespace-nowrap shrink-0 ${
              showPersonalization
                ? 'bg-cyan-500 text-slate-950 font-bold border-cyan-400'
                : 'bg-slate-900 text-cyan-300 border-cyan-500/30 hover:bg-slate-800'
            }`}
          >
            <Sliders className="w-3.5 h-3.5" />
            <span>Personalização</span>
          </button>
        </div>
      </div>

      {/* 2B. CONVERSAÇÃO BIDIRECIONAL GEMINI LIVE & ATIVAÇÃO POR "JARVIS" */}
      {liveControl && (
        <LiveConversationBar
          jarvisActive={jarvisActive}
          liveState={liveControl.liveState}
          wakeStandbyEnabled={liveControl.wakeStandbyEnabled}
          micPermission={liveControl.micPermission}
          liveUserTranscript={liveControl.liveUserTranscript}
          liveAssistantTranscript={liveControl.liveAssistantTranscript}
          liveError={liveControl.liveError}
          micLevel={liveControl.micLevel}
          diagnosticLogs={liveControl.diagnosticLogs}
          diagnostics={liveControl.diagnostics}
          onToggleWakeStandby={liveControl.onToggleWakeStandby}
          onStartLiveSession={liveControl.onStartLiveSession}
          onEndLiveSession={liveControl.onEndLiveSession}
          onInterruptSpeech={liveControl.onInterruptSpeech}
        />
      )}

      {/* Painel Expansível de Personalização */}
      {showPersonalization && (
        <section
          aria-label="Personalização da Interface e Voz"
          className="bg-[#081020] border border-cyan-500/40 rounded-2xl p-5 grid grid-cols-1 md:grid-cols-3 gap-5 shadow-xl"
        >
          {/* Voz & Cadência */}
          <div className="space-y-3">
            <h3 className="text-xs font-mono text-cyan-300 font-bold uppercase">
              Identidade Vocal (Gemini 3.8 Flash TTS)
            </h3>
            <div className="grid grid-cols-2 gap-2">
              <button
                onClick={() =>
                  onUpdateVoiceSettings({
                    ...voiceSettings,
                    persona: 'masculino',
                    pitch: VOICE_PROFILES.masculino.defaultPitch,
                    speed: VOICE_PROFILES.masculino.defaultRate,
                  })
                }
                className={`min-h-[40px] px-3 py-2 rounded-xl text-xs font-mono border cursor-pointer ${
                  voiceSettings.persona === 'masculino'
                    ? 'bg-cyan-500/20 border-cyan-400 text-cyan-200 font-bold'
                    : 'bg-slate-950 border-slate-800 text-slate-400'
                }`}
              >
                JARVIS Masculino
              </button>
              <button
                onClick={() =>
                  onUpdateVoiceSettings({
                    ...voiceSettings,
                    persona: 'feminino',
                    pitch: VOICE_PROFILES.feminino.defaultPitch,
                    speed: VOICE_PROFILES.feminino.defaultRate,
                  })
                }
                className={`min-h-[40px] px-3 py-2 rounded-xl text-xs font-mono border cursor-pointer ${
                  voiceSettings.persona === 'feminino'
                    ? 'bg-cyan-500/20 border-cyan-400 text-cyan-200 font-bold'
                    : 'bg-slate-950 border-slate-800 text-slate-400'
                }`}
              >
                JARVIS Feminino
              </button>
            </div>
            <div className="space-y-1.5 text-xs font-mono">
              <div className="flex justify-between text-slate-300">
                <span>Velocidade</span>
                <span className="text-cyan-400 tabular-nums">{voiceSettings.speed.toFixed(2)}x</span>
              </div>
              <input
                type="range"
                min="0.7"
                max="1.35"
                step="0.02"
                value={voiceSettings.speed}
                onChange={(e) =>
                  onUpdateVoiceSettings({ ...voiceSettings, speed: parseFloat(e.target.value) })
                }
                className="w-full h-1.5 bg-slate-800 rounded-lg appearance-none cursor-pointer accent-cyan-400"
              />
            </div>
            <div className="space-y-1.5 text-xs font-mono">
              <div className="flex justify-between text-slate-300">
                <span>Tom (Dispositivo / Fallback)</span>
                <span className="text-cyan-400 tabular-nums">{voiceSettings.pitch.toFixed(2)}</span>
              </div>
              <input
                type="range"
                min="0.6"
                max="1.4"
                step="0.02"
                value={voiceSettings.pitch}
                onChange={(e) =>
                  onUpdateVoiceSettings({ ...voiceSettings, pitch: parseFloat(e.target.value) })
                }
                className="w-full h-1.5 bg-slate-800 rounded-lg appearance-none cursor-pointer accent-cyan-400"
              />
            </div>
          </div>

          {/* Animações & Efeitos Sonoros */}
          <div className="space-y-3">
            <h3 className="text-xs font-mono text-cyan-300 font-bold uppercase">
              Animações & Efeitos Sonoros
            </h3>
            <div className="grid grid-cols-2 gap-2 text-xs font-mono">
              {(['reduzida', 'suave', 'normal', 'intensa'] as AnimationIntensity[]).map((level) => (
                <button
                  key={level}
                  onClick={() =>
                    onUpdatePersonalization({ ...personalization, animationIntensity: level })
                  }
                  className={`min-h-[40px] px-3 py-2 rounded-xl border capitalize cursor-pointer ${
                    personalization.animationIntensity === level
                      ? 'bg-cyan-500/20 border-cyan-400 text-cyan-200 font-bold'
                      : 'bg-slate-950 border-slate-800 text-slate-400'
                  }`}
                >
                  {level}
                </button>
              ))}
            </div>
            <button
              onClick={() =>
                onUpdatePersonalization({
                  ...personalization,
                  soundEffectsEnabled: !personalization.soundEffectsEnabled,
                })
              }
              className={`w-full min-h-[40px] px-3 py-2 rounded-xl border text-xs font-mono flex items-center justify-between cursor-pointer ${
                personalization.soundEffectsEnabled
                  ? 'bg-cyan-500/15 border-cyan-500/40 text-cyan-200'
                  : 'bg-slate-950 border-slate-800 text-slate-400'
              }`}
            >
              <span>Efeitos Sonoros de Sistema</span>
              <span className="font-bold">
                {personalization.soundEffectsEnabled ? 'ATIVADOS' : 'DESATIVADOS'}
              </span>
            </button>
            <button
              onClick={() => onNavigateTab('voice')}
              className="w-full min-h-[40px] px-3 py-2 rounded-xl bg-slate-900 border border-slate-700 hover:border-cyan-400 text-xs font-mono text-slate-200 cursor-pointer"
            >
              Abrir Painel Completo de Voz & Testes
            </button>
          </div>

          {/* Atalhos Personalizáveis */}
          <div className="space-y-3">
            <h3 className="text-xs font-mono text-cyan-300 font-bold uppercase">
              Personalizar Atalhos da Internet
            </h3>
            <form onSubmit={handleAddShortcut} className="space-y-2">
              <input
                type="text"
                value={newShortcutLabel}
                onChange={(e) => setNewShortcutLabel(e.target.value)}
                placeholder="Nome (ex: GitHub)"
                className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-100 focus:outline-none focus:border-cyan-400"
              />
              <div className="flex gap-2">
                <input
                  type="text"
                  value={newShortcutUrl}
                  onChange={(e) => setNewShortcutUrl(e.target.value)}
                  placeholder="URL (ex: github.com)"
                  className="flex-1 bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-100 focus:outline-none focus:border-cyan-400"
                />
                <button
                  type="submit"
                  className="min-h-[40px] px-3 bg-cyan-500 text-slate-950 rounded-xl font-bold text-xs flex items-center gap-1 cursor-pointer"
                >
                  <Plus className="w-4 h-4" />
                  <span>Add</span>
                </button>
              </div>
            </form>
          </div>
        </section>
      )}

      {/* 3. CORE CENTRAL DE IA + INTERAÇÃO & TRANSCRIÇÃO (3-Column Command Deck on Desktop) */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
        {/* Left: System & Atmospheric Analysis (3 cols) */}
        <div className="lg:col-span-3 flex flex-col gap-5">
          {/* SYSTEM MODULE */}
          <div className="bg-[#060c18]/85 border border-cyan-500/25 rounded-2xl p-4 space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300">
                <Cpu className="w-4 h-4 text-cyan-400" />
                <span>SYSTEM</span>
              </div>
              <button
                onClick={() => onNavigateTab('android')}
                className="text-[11px] font-mono text-cyan-400 hover:underline cursor-pointer"
              >
                Gerenciar
              </button>
            </div>
            <div className="space-y-2 text-xs font-mono">
              <div className="flex justify-between">
                <span className="text-slate-400">Núcleos CPU:</span>
                <span className="text-slate-100 tabular-nums">{systemStatus.cpuCores} threads</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">RAM Detectada:</span>
                <span className="text-slate-100 tabular-nums">
                  {systemStatus.deviceMemoryGb ? `${systemStatus.deviceMemoryGb} GB` : 'Via Android SDK'}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Motor IA:</span>
                <span className="text-cyan-300">
                  {engineMode === 'local' ? 'Gemma Local' : engineMode === 'cloud' ? 'Gemini 4' : 'Híbrido'}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Memória Ativa:</span>
                <span className="text-emerald-400 tabular-nums">{memoryCount} registros</span>
              </div>
              <div className="flex justify-between">
                <span className="text-slate-400">Autorizações:</span>
                <button
                  onClick={() => onNavigateTab('authorizations')}
                  className="text-amber-400 font-bold hover:underline cursor-pointer tabular-nums"
                >
                  {pendingAuthCount} pendentes
                </button>
              </div>
            </div>
          </div>

          {/* ATMOSPHERIC ANALYSIS MODULE */}
          <div className="bg-[#060c18]/85 border border-cyan-500/25 rounded-2xl p-4 space-y-3 flex-1">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300">
                <CloudSun className="w-4 h-4 text-cyan-400" />
                <span>ATMOSPHERIC ANALYSIS</span>
              </div>
              <button
                onClick={() => fetchWeatherByCity(weather?.city || cityInput, true)}
                disabled={weatherLoading}
                aria-label="Atualizar clima"
                title="Atualizar previsão meteorológica (ignorar cache)"
                className="p-1.5 text-cyan-400 hover:text-cyan-200 cursor-pointer"
              >
                <RefreshCw className={`w-3.5 h-3.5 ${weatherLoading ? 'animate-spin' : ''}`} />
              </button>
            </div>

            {weatherLoading && !weather ? (
              <div className="py-6 text-center text-xs font-mono text-slate-400">
                Obtendo dados meteorológicos...
              </div>
            ) : weatherError ? (
              <div className="text-xs text-amber-300 bg-amber-950/30 border border-amber-500/30 rounded-xl p-3">
                {weatherError}
              </div>
            ) : weather ? (
              <div className="space-y-2.5">
                <div className="flex items-baseline justify-between gap-2">
                  <span className="text-3xl font-bold font-mono text-white tabular-nums">
                    {weather.temperatureC !== null ? `${Math.round(weather.temperatureC)}°C` : '--'}
                  </span>
                  <span className="text-xs text-cyan-300 font-medium text-right">{weather.conditionLabel}</span>
                </div>

                <div className="flex items-center justify-between gap-2 text-[11px] text-slate-300 font-mono">
                  <span className="truncate">{weather.city}</span>
                  <span className="text-slate-500 shrink-0">
                    {weather.updatedAt}
                    {weather.provider ? ` · ${weather.provider}` : ''}
                    {weather.cached ? ' (cache)' : ''}
                  </span>
                </div>

                <div className="grid grid-cols-2 gap-1.5 pt-1 text-[11px] font-mono text-slate-300">
                  <div>Sensação: {weather.apparentTemperatureC ?? '--'}°C</div>
                  <div className="flex items-center gap-1 text-sky-300">
                    <CloudRain className="w-3 h-3 shrink-0" />
                    <span>Chuva: {weather.rainProbabilityPercent ?? 0}%</span>
                  </div>
                  <div className="flex items-center gap-1 text-cyan-300">
                    <Droplets className="w-3 h-3 shrink-0" />
                    <span>Vol.: {(weather.precipitationMm ?? 0).toFixed(1)} mm</span>
                  </div>
                  <div>Vento: {weather.windSpeedKmh ?? '--'} km/h</div>
                  <div className="text-slate-400">Umidade: {weather.humidityPercent ?? '--'}%</div>
                  <div className="text-slate-400">Pressão: {weather.pressureHpa ?? '--'} hPa</div>
                </div>

                {/* Próximas Horas (Previsão de Chuva) */}
                {weather.hourlyRainForecast && weather.hourlyRainForecast.length > 0 && (
                  <div className="pt-2 border-t border-slate-800/80 space-y-1.5">
                    <div className="text-[10px] font-mono uppercase text-slate-400 flex items-center justify-between">
                      <span>Chuva · Próximas Horas</span>
                      {weather.rainSummary && (
                        <span className={weather.rainSummary.willRainToday ? 'text-sky-300' : 'text-emerald-400'}>
                          Pico hoje: {weather.rainSummary.peakRainTodayPercent}%
                        </span>
                      )}
                    </div>
                    <div className="flex gap-1.5 overflow-x-auto pb-1 scrollbar-none">
                      {weather.hourlyRainForecast.slice(0, 8).map((hr) => (
                        <div
                          key={hr.timeIso}
                          className="shrink-0 bg-slate-950/90 border border-slate-800 rounded-lg px-2 py-1 text-center font-mono min-w-[52px]"
                        >
                          <div className="text-[10px] text-slate-400">{hr.hourLabel}</div>
                          <div
                            className={`text-[11px] font-bold ${
                              hr.rainProbabilityPercent >= 45 ? 'text-sky-300' : 'text-slate-200'
                            }`}
                          >
                            {hr.rainProbabilityPercent}%
                          </div>
                          <div className="text-[9px] text-slate-500">{hr.precipitationMm.toFixed(1)}mm</div>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {/* Próximos Dias */}
                {weather.dailyForecast && weather.dailyForecast.length > 1 && (
                  <div className="pt-1.5 border-t border-slate-800/80 space-y-1">
                    <div className="text-[10px] font-mono uppercase text-slate-400">
                      Próximos Dias
                    </div>
                    <div className="space-y-1 text-[11px] font-mono">
                      {weather.dailyForecast.slice(1, 5).map((day) => (
                        <div key={day.dateIso} className="flex items-center justify-between text-slate-300">
                          <span className="capitalize truncate max-w-[92px]">
                            {day.weekdayLabel.split('-')[0]} ({day.dateLabel})
                          </span>
                          <span className="text-sky-300 tabular-nums">
                            {day.rainProbabilityMaxPercent}% · {day.precipitationSumMm.toFixed(0)}mm
                          </span>
                          <span className="text-slate-200 tabular-nums">
                            {Math.round(day.tempMinC)}°/{Math.round(day.tempMaxC)}°
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}
              </div>
            ) : null}

            <div className="pt-2 flex gap-1.5">
              <input
                type="text"
                value={cityInput}
                onChange={(e) => setCityInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    onUpdatePersonalization({ ...personalization, customCity: cityInput });
                    fetchWeatherByCity(cityInput, false);
                  }
                }}
                placeholder="Cidade..."
                className="flex-1 min-w-0 bg-slate-950 border border-slate-800 rounded-lg px-2.5 py-1.5 text-xs text-slate-200 focus:outline-none focus:border-cyan-400"
              />
              <button
                onClick={fetchWeatherByGps}
                title="Usar localização GPS autorizada"
                className="px-2.5 py-1.5 rounded-lg bg-slate-900 border border-slate-700 hover:border-cyan-400 text-cyan-300 text-xs cursor-pointer"
              >
                <MapPin className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        </div>

        {/* Center: Holographic Arc Reactor Core + Voice Input (5 cols) */}
        <div className="lg:col-span-5 bg-gradient-to-b from-[#081020] to-[#040812] border border-cyan-500/35 rounded-3xl p-6 flex flex-col items-center justify-between shadow-2xl">
          <div className="w-full flex items-center justify-between text-xs font-mono text-slate-400">
            <span>NÚCLEO CENTRAL DE IA</span>
            <span className="text-cyan-300">
              {voiceSettings.persona === 'masculino' ? 'Voz Masculina (Gemini TTS)' : 'Voz Feminina (Gemini TTS)'}
            </span>
          </div>

          <div className="my-4">
            <ArcReactorCore
              status={coreStatus}
              engineMode={engineMode}
              onClick={handleCoreClick}
              size={236}
              animationIntensity={personalization.animationIntensity}
              isLoadingAudio={playbackState === 'loading'}
            />
          </div>

          {/* Live Voice Status & Quick Voice Button */}
          <div className="w-full space-y-3">
            {isListening && (
              <div className="bg-cyan-950/50 border border-cyan-400/50 rounded-xl px-4 py-2.5 text-xs text-cyan-100 text-center font-mono">
                {transcript || 'Escutando em Português Brasileiro...'}
              </div>
            )}

            {speechNotice && !isListening && (
              <div className="bg-slate-900/90 border border-amber-500/30 rounded-xl px-3 py-2 text-[11px] text-amber-200 text-center font-mono">
                {speechNotice}
              </div>
            )}

            <form onSubmit={handleTextFormSubmit} className="flex items-center gap-2">
              <button
                type="button"
                onClick={handleCoreClick}
                disabled={isProcessing || !jarvisActive}
                title="Falar com JARVIS"
                className={`min-h-[44px] min-w-[44px] rounded-xl flex items-center justify-center transition-colors cursor-pointer shrink-0 ${
                  isListening
                    ? 'bg-cyan-400 text-slate-950'
                    : 'bg-slate-900 border border-cyan-500/40 text-cyan-300 hover:bg-slate-800'
                }`}
              >
                {isListening ? <MicOff className="w-5 h-5" /> : <Mic className="w-5 h-5" />}
              </button>

              <input
                ref={commandInputRef}
                type="text"
                value={inputText}
                onChange={(e) => {
                  setInputText(e.target.value);
                  if (speechNotice) setSpeechNotice(null);
                }}
                placeholder="Converse com o JARVIS ou dê uma ordem..."
                disabled={isProcessing || !jarvisActive}
                className="flex-1 min-w-0 min-h-[44px] bg-slate-950/90 border border-slate-700 rounded-xl px-4 text-sm text-slate-100 placeholder-slate-500 focus:outline-none focus:border-cyan-400"
              />

              <button
                type="submit"
                disabled={!inputText.trim() || isProcessing || !jarvisActive}
                aria-label="Enviar comando"
                className="min-h-[44px] min-w-[44px] rounded-xl bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-bold flex items-center justify-center disabled:opacity-40 cursor-pointer shrink-0"
              >
                {isProcessing ? <Loader2 className="w-4 h-4 animate-spin" /> : <Send className="w-4 h-4" />}
              </button>
            </form>
          </div>
        </div>

        {/* Right: Transcrição da Conversa & Playback por Resposta (4 cols) */}
        <div className="lg:col-span-4 bg-[#060c18]/85 border border-cyan-500/25 rounded-2xl p-4 flex flex-col h-[460px] lg:h-auto lg:max-h-[480px]">
          <div className="flex items-center justify-between pb-3 border-b border-slate-800 mb-3">
            <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300">
              <MessageSquare className="w-4 h-4 text-cyan-400" />
              <span>TRANSCRIÇÃO & DIÁLOGO</span>
            </div>
            <button
              onClick={() => onNavigateTab('assistant')}
              className="text-[11px] font-mono text-cyan-400 hover:underline cursor-pointer"
            >
              Console Completo
            </button>
          </div>

          <div ref={chatScrollRef} className="flex-1 overflow-y-auto space-y-3 pr-1">
            {chatHistory.map((msg, idx) => (
              <div
                key={idx}
                className={`p-3 rounded-xl text-xs leading-relaxed border ${
                  msg.role === 'user'
                    ? 'bg-cyan-950/35 border-cyan-500/30 text-slate-100 ml-5'
                    : 'bg-slate-950/90 border-slate-800 text-slate-200 mr-3'
                }`}
              >
                <div className="flex items-center justify-between text-[11px] font-mono text-slate-400 mb-1">
                  <span>
                    {msg.role === 'user' ? 'Você' : 'J.A.R.V.I.S.'} · {msg.time}
                  </span>

                  {/* Regra estrita: Somente respostas do assistente possuem reprodução de áudio */}
                  {msg.role === 'assistant' && (
                    <button
                      type="button"
                      onClick={() => handleReplayAssistantReply(msg.text)}
                      title="Reproduzir esta resposta com voz Gemini 3.8 Flash TTS"
                      className="inline-flex items-center gap-1 text-cyan-400 hover:text-cyan-200 cursor-pointer"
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

          <div className="pt-3 mt-2 border-t border-slate-800 flex items-center justify-between text-[11px] font-mono text-slate-400">
            <span>Observação · Sugestão · Consentimento</span>
            <ShieldCheck className="w-3.5 h-3.5 text-emerald-400" />
          </div>
        </div>
      </div>

      {/* 3B. GOOGLE AGENDA — FASE 1 (LEITURA EXCLUSIVA DO CALENDÁRIO PRINCIPAL) */}
      {calendarState && (
        <section
          aria-label="Google Agenda (Somente Leitura)"
          className="bg-[#060c18]/90 border border-cyan-500/30 rounded-2xl p-5 backdrop-blur-md space-y-4"
        >
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-800">
            <div className="flex items-center gap-2.5">
              <CalendarDays className="w-5 h-5 text-cyan-400 shrink-0" />
              <div>
                <div className="flex items-center gap-2 flex-wrap">
                  <span className="text-xs font-mono font-bold text-cyan-300 uppercase">
                    GOOGLE AGENDA · FASE 1
                  </span>
                  <span className="inline-flex items-center gap-1 text-[10px] font-mono px-2 py-0.5 rounded bg-slate-900 border border-slate-700 text-slate-300">
                    <Lock className="w-3 h-3 text-cyan-400" />
                    Somente Leitura (calendar.events.readonly)
                  </span>
                </div>
                <p className="text-[11px] text-slate-400 mt-0.5">
                  Consulta segura dos compromissos do calendário principal por voz e texto (sem criação ou alteração).
                </p>
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2 shrink-0">
              {calendarState.connection.connected ? (
                <>
                  <span className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-950/60 border border-emerald-500/40 text-emerald-300 text-xs font-mono font-bold">
                    <CheckCircle2 className="w-3.5 h-3.5 text-emerald-400" />
                    <span>
                      Google Agenda Conectado
                      {calendarState.connection.accountEmail
                        ? ` · ${calendarState.connection.accountEmail}`
                        : ` · ${calendarState.connection.calendarLabel}`}
                    </span>
                  </span>
                  <button
                    type="button"
                    onClick={() => calendarState.onFetchEvents(calendarState.activeRangeQuery)}
                    disabled={calendarState.connection.loading}
                    className="min-h-[38px] px-3 py-1.5 rounded-xl bg-slate-900 border border-cyan-500/40 hover:bg-slate-800 text-cyan-300 text-xs font-mono flex items-center gap-1.5 cursor-pointer"
                  >
                    <RefreshCw
                      className={`w-3.5 h-3.5 ${calendarState.connection.loading ? 'animate-spin' : ''}`}
                    />
                    <span>Atualizar</span>
                  </button>
                  <button
                    type="button"
                    onClick={calendarState.onDisconnect}
                    disabled={calendarState.connection.loading}
                    className="min-h-[38px] px-3 py-1.5 rounded-xl bg-slate-900 border border-rose-500/40 hover:bg-rose-950/40 text-rose-300 text-xs font-mono flex items-center gap-1.5 cursor-pointer"
                  >
                    <LogOut className="w-3.5 h-3.5" />
                    <span>Desconectar</span>
                  </button>
                </>
              ) : (
                <button
                  type="button"
                  onClick={calendarState.onConnect}
                  disabled={calendarState.connection.loading}
                  className="min-h-[42px] px-4 py-2 rounded-xl bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-mono font-bold text-xs flex items-center gap-2 transition-colors cursor-pointer disabled:opacity-50"
                >
                  {calendarState.connection.loading ? (
                    <Loader2 className="w-4 h-4 animate-spin" />
                  ) : (
                    <CalendarDays className="w-4 h-4" />
                  )}
                  <span>Conectar Google Agenda</span>
                </button>
              )}
            </div>
          </div>

          {calendarState.connection.error && (
            <div className="bg-amber-950/35 border border-amber-500/40 rounded-xl px-3.5 py-2.5 text-xs font-mono text-amber-200 flex items-center justify-between gap-3">
              <span>{calendarState.connection.error}</span>
              {!calendarState.connection.connected && (
                <button
                  type="button"
                  onClick={calendarState.onConnect}
                  className="px-2.5 py-1 rounded-lg bg-amber-400 text-slate-950 font-bold text-[11px] shrink-0 cursor-pointer"
                >
                  Reconectar
                </button>
              )}
            </div>
          )}

          {calendarState.connection.connected && (
            <div className="space-y-3">
              {/* Filtros rápidos + Comandos de voz preparados */}
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex flex-wrap items-center gap-2 text-xs font-mono">
                  {[
                    { key: 'hoje', label: 'Hoje' },
                    { key: 'amanha', label: 'Amanhã' },
                    { key: 'sexta-feira', label: 'Sexta-feira' },
                    { key: 'esta semana', label: 'Próximos 7 dias' },
                  ].map((filter) => (
                    <button
                      key={filter.key}
                      type="button"
                      onClick={() => calendarState.onFetchEvents(filter.key)}
                      disabled={calendarState.connection.loading}
                      className={`px-3 py-1.5 rounded-xl border transition-colors cursor-pointer ${
                        calendarState.activeRangeQuery === filter.key
                          ? 'bg-cyan-500/20 border-cyan-400 text-cyan-200 font-bold'
                          : 'bg-slate-950 border-slate-800 text-slate-400 hover:text-slate-200'
                      }`}
                    >
                      {filter.label}
                    </button>
                  ))}
                </div>

                {calendarState.data && (
                  <span className="text-[11px] font-mono text-slate-400">
                    {calendarState.data.rangeLabel} · {calendarState.data.totalCount} compromisso(s) ·{' '}
                    {calendarState.data.fetchedAt}
                  </span>
                )}
              </div>

              {/* Lista de Compromissos Reais */}
              {calendarState.connection.loading && !calendarState.data ? (
                <div className="py-5 text-center text-xs font-mono text-slate-400">
                  Consultando compromissos no calendário principal...
                </div>
              ) : calendarState.data && calendarState.data.events.length === 0 ? (
                <div className="bg-slate-950/70 border border-slate-800 rounded-xl p-4 text-xs font-mono text-slate-400">
                  Nenhum compromisso encontrado em {calendarState.data.rangeLabel.toLowerCase()} no calendário principal.
                </div>
              ) : calendarState.data ? (
                <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-3">
                  {calendarState.data.events.map((ev) => (
                    <div
                      key={ev.id}
                      className="bg-slate-950/90 border border-slate-800 rounded-xl p-3.5 space-y-1.5"
                    >
                      <div className="flex items-start justify-between gap-2">
                        <h4 className="text-xs font-bold text-slate-100 leading-snug">{ev.title}</h4>
                        <span className="text-[10px] font-mono px-2 py-0.5 rounded bg-cyan-950/70 border border-cyan-500/30 text-cyan-300 shrink-0 tabular-nums">
                          {ev.timeRangeLabel}
                        </span>
                      </div>
                      <div className="flex items-center gap-1.5 text-[11px] font-mono text-slate-400">
                        <Clock className="w-3 h-3 text-cyan-400 shrink-0" />
                        <span>{ev.dateLabel}</span>
                      </div>
                      {ev.description && (
                        <p className="text-[11px] text-slate-300 leading-relaxed line-clamp-2 pt-0.5">
                          {ev.description}
                        </p>
                      )}
                      {ev.location && (
                        <div className="text-[10px] font-mono text-slate-500 truncate">
                          Local: {ev.location}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              ) : null}
            </div>
          )}

          {/* Exemplos de Comandos de Voz (clicáveis para testar também por texto/TTS) */}
          <div className="pt-2 border-t border-slate-800/80 flex flex-wrap items-center gap-2 text-[11px] font-mono">
            <span className="text-slate-400">Comandos de voz preparados:</span>
            {[
              'Jarvis, quais são meus compromissos de hoje?',
              'Jarvis, o que tenho amanhã?',
              'Jarvis, tenho algum compromisso sexta-feira?',
            ].map((sample) => (
              <button
                key={sample}
                type="button"
                onClick={() => handleSubmitCommand(sample)}
                disabled={isProcessing || !jarvisActive}
                className="px-2.5 py-1 rounded-lg bg-slate-950 border border-slate-800 hover:border-cyan-500/40 text-cyan-300 cursor-pointer disabled:opacity-50"
              >
                "{sample}"
              </button>
            ))}
          </div>
        </section>
      )}

      {/* 4. MÓDULOS DO SISTEMA (FILES, COMMUNICATION, APPLICATIONS, INTERNET) */}
      {!isCompact && (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-5">
          {/* FILES MODULE */}
          <div className="bg-[#060c18]/85 border border-cyan-500/25 rounded-2xl p-4 space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300">
                <FolderOpen className="w-4 h-4 text-cyan-400" />
                <span>FILES</span>
              </div>
              <span className="text-[11px] font-mono text-slate-400">Acesso Local</span>
            </div>

            <div className="grid grid-cols-2 gap-2 text-xs">
              {[
                { label: 'Documentos', icon: FileText },
                { label: 'Vídeos', icon: Film },
                { label: 'Música', icon: Music },
                { label: 'Imagens', icon: ImageIcon },
                { label: 'Downloads', icon: Download },
                { label: 'Programas', icon: FolderOpen },
              ].map((item) => (
                <button
                  key={item.label}
                  onClick={() => handleFilePick(item.label)}
                  className="min-h-[40px] px-3 py-2 rounded-xl bg-slate-950/90 border border-slate-800 hover:border-cyan-500/40 text-slate-200 flex items-center gap-2 transition-colors cursor-pointer text-left"
                >
                  <item.icon className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
                  <span className="truncate">{item.label}</span>
                </button>
              ))}
            </div>

            {selectedLocalFiles.length > 0 && (
              <div className="pt-2 border-t border-slate-800 space-y-1 text-[11px] font-mono text-slate-300">
                <div className="text-cyan-400">Arquivos inspecionados:</div>
                {selectedLocalFiles.map((f, i) => (
                  <div key={i} className="truncate text-slate-400">
                    {f.name} · {f.sizeKb} KB
                  </div>
                ))}
              </div>
            )}
          </div>

          {/* COMMUNICATION MODULE */}
          <div className="bg-[#060c18]/85 border border-cyan-500/25 rounded-2xl p-4 space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300">
                <Mail className="w-4 h-4 text-cyan-400" />
                <span>COMMUNICATION</span>
              </div>
              <span className="text-[11px] font-mono text-slate-400">Intents</span>
            </div>

            <div className="space-y-2 text-xs">
              {[
                {
                  name: 'Gmail',
                  icon: Mail,
                  url: 'https://mail.google.com',
                  action: 'Abrir caixa de entrada do Gmail e verificar mensagens prioritárias.',
                },
                {
                  name: 'WhatsApp',
                  icon: MessageCircle,
                  url: 'https://web.whatsapp.com',
                  action: 'Abrir WhatsApp para revisar mensagens pendentes.',
                },
                {
                  name: 'Telefone',
                  icon: Phone,
                  url: 'tel:',
                  action: 'Preparar discador telefônico do dispositivo.',
                },
                {
                  name: 'Mensagens (SMS)',
                  icon: MessageSquare,
                  url: 'sms:',
                  action: 'Abrir central de mensagens SMS do aparelho.',
                },
                {
                  name: 'E-mail Padrão',
                  icon: Mail,
                  url: 'mailto:',
                  action: 'Iniciar redação de e-mail pelo cliente oficial.',
                },
              ].map((comm) => (
                <div
                  key={comm.name}
                  className="flex items-center justify-between gap-2 px-3 py-2 rounded-xl bg-slate-950/90 border border-slate-800"
                >
                  <div className="flex items-center gap-2 text-slate-200 min-w-0">
                    <comm.icon className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
                    <span className="truncate">{comm.name}</span>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <button
                      onClick={() =>
                        onQueueAuthorization(
                          `Acesso Autorizado: ${comm.name}`,
                          comm.name,
                          comm.action,
                          'Solicitação acionada pelo módulo COMMUNICATION da Home.'
                        )
                      }
                      className="text-[11px] font-mono text-amber-300 hover:underline cursor-pointer"
                    >
                      Solicitar
                    </button>
                    <a
                      href={comm.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-[11px] font-mono text-cyan-400 hover:underline inline-flex items-center gap-0.5"
                    >
                      <span>Abrir</span>
                      <ExternalLink className="w-3 h-3" />
                    </a>
                  </div>
                </div>
              ))}
            </div>
          </div>

          {/* APPLICATIONS MODULE */}
          <div className="bg-[#060c18]/85 border border-cyan-500/25 rounded-2xl p-4 space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300">
                <AppWindow className="w-4 h-4 text-cyan-400" />
                <span>APPLICATIONS</span>
              </div>
              <button
                onClick={() => onNavigateTab('native_code')}
                className="text-[11px] font-mono text-cyan-400 hover:underline cursor-pointer"
              >
                PackageManager
              </button>
            </div>

            <p className="text-[11px] text-slate-400 leading-relaxed">
              No APK Android, consulta <code>PackageManager</code> para listar apenas apps instalados.
              No navegador, atalhos web oficiais disponíveis:
            </p>

            <div className="grid grid-cols-2 gap-2 text-xs">
              {[
                { name: 'Word Online', url: 'https://www.office.com/launch/word' },
                { name: 'Excel Online', url: 'https://www.office.com/launch/excel' },
                { name: 'PowerPoint', url: 'https://www.office.com/launch/powerpoint' },
                { name: 'Photoshop Web', url: 'https://photoshop.adobe.com' },
              ].map((appItem) => (
                <a
                  key={appItem.name}
                  href={appItem.url}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="min-h-[40px] px-3 py-2 rounded-xl bg-slate-950/90 border border-slate-800 hover:border-cyan-500/40 text-slate-200 flex items-center justify-between gap-1 transition-colors"
                >
                  <span className="truncate">{appItem.name}</span>
                  <ExternalLink className="w-3 h-3 text-cyan-400 shrink-0" />
                </a>
              ))}
            </div>
          </div>

          {/* INTERNET MODULE */}
          <div className="bg-[#060c18]/85 border border-cyan-500/25 rounded-2xl p-4 space-y-3">
            <div className="flex items-center justify-between pb-2 border-b border-slate-800">
              <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300">
                <Globe className="w-4 h-4 text-cyan-400" />
                <span>INTERNET</span>
              </div>
              <button
                onClick={() => setShowPersonalization(true)}
                className="text-[11px] font-mono text-cyan-400 hover:underline cursor-pointer"
              >
                + Atalho
              </button>
            </div>

            <div className="space-y-2 text-xs max-h-[210px] overflow-y-auto pr-1">
              {personalization.shortcuts.map((sc) => (
                <div
                  key={sc.id}
                  className="flex items-center justify-between gap-2 px-3 py-2 rounded-xl bg-slate-950/90 border border-slate-800"
                >
                  <a
                    href={sc.url}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="flex items-center gap-2 text-slate-200 hover:text-cyan-300 min-w-0 flex-1"
                  >
                    <Globe className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
                    <span className="truncate">{sc.label}</span>
                  </a>
                  <button
                    onClick={() => handleRemoveShortcut(sc.id)}
                    aria-label={`Remover atalho ${sc.label}`}
                    className="p-1 text-slate-500 hover:text-rose-400 cursor-pointer shrink-0"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
