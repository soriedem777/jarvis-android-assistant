import { useState, useEffect, useRef, useCallback } from 'react';
import { VoiceSettings } from '../types/voice';
import { MemoryItem } from '../types/jarvis';
import { AtmosphericData, CalendarQueryPayload } from '../types/system';
import { voiceEngine } from '../utils/voiceEngine';

export interface DeviceLocationState {
  lat?: number;
  lon?: number;
  city?: string;
  permissionGranted?: boolean;
}

export type LiveVoiceState =
  | 'off'
  | 'awaiting_wake'
  | 'connecting'
  | 'listening'
  | 'processing'
  | 'speaking'
  | 'reconnecting'
  | 'error';

export type MicPermissionState = 'prompt' | 'granted' | 'denied' | 'unsupported';

export interface AudioDiagnosticEntry {
  id: number;
  time: string;
  level: 'info' | 'warn' | 'error';
  source: 'MIC' | 'WAKE' | 'LIVE';
  message: string;
}

export interface AudioDiagnosticsSummary {
  environmentLabel: string;
  isNativeAndroid: boolean;
  inIframe: boolean;
  isSecureContext: boolean;
  hardwareSampleRate: number | null;
  packetsSent: number;
  micTrackLabel: string | null;
  wakeEngineAvailable: boolean;
  lastWakeHeard: string;
}

interface UseJarvisLiveSessionOptions {
  jarvisActive: boolean;
  voiceSettings: VoiceSettings;
  soundEffectsEnabled: boolean;
  memories: MemoryItem[];
  deviceLocation?: DeviceLocationState;
  getCalendarBearerToken?: () => string | null;
  calendarTimeZone?: string;
  onTurnCommitted?: (role: 'user' | 'assistant', text: string) => void;
  onReplyUpdated?: (reply: string) => void;
  onWeatherUpdated?: (weather: AtmosphericData) => void;
  onCalendarUpdated?: (calendar: CalendarQueryPayload) => void;
  onCalendarAuthError?: (code?: string, message?: string) => void;
  onBeforeMicAcquire?: () => void;
}

function normalizePtBr(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

function containsWakeWord(text: string): { matched: boolean; trailing: string } {
  const norm = normalizePtBr(text);
  const regex = /\b(jarvis|jarves|jervis|garvis|javis|darvis|charvis)\b[\s,.:;!?-]*(.*)$/i;
  const m = norm.match(regex);
  if (!m) return { matched: false, trailing: '' };
  const origMatch = text.match(/\b(j[aáeé]rvis|garvis|javis|darvis|charvis)\b[\s,.:;!?-]*(.*)$/i);
  return {
    matched: true,
    trailing: origMatch?.[2]?.trim() || m[2]?.trim() || '',
  };
}

function isSessionEndCommand(text: string): boolean {
  const norm = normalizePtBr(text);
  return (
    /\b(muito\s+)?obrigado[\s,]+jarvis\b/.test(norm) ||
    /\bvaleu[\s,]+jarvis\b/.test(norm) ||
    /\bencerrar(\s+a)?(\s+sessao|\s+conversa|\s+atendimento)?\b/.test(norm) ||
    /\bpode\s+descansar(\s+jarvis)?\b/.test(norm) ||
    /\bate\s+logo[\s,]+jarvis\b/.test(norm) ||
    /\btchau[\s,]+jarvis\b/.test(norm)
  );
}

function downsampleTo16k(floatSamples: Float32Array, inputRate: number): Int16Array {
  if (inputRate === 16000) {
    const out = new Int16Array(floatSamples.length);
    for (let i = 0; i < floatSamples.length; i++) {
      const s = Math.max(-1, Math.min(1, floatSamples[i]));
      out[i] = s < 0 ? s * 0x8000 : s * 0x7fff;
    }
    return out;
  }

  const ratio = inputRate / 16000;
  const newLen = Math.floor(floatSamples.length / ratio);
  const out = new Int16Array(newLen);
  for (let i = 0; i < newLen; i++) {
    const pos = i * ratio;
    const idx = Math.floor(pos);
    const frac = pos - idx;
    const s0 = floatSamples[idx] ?? 0;
    const s1 = floatSamples[Math.min(idx + 1, floatSamples.length - 1)] ?? s0;
    const interp = s0 + (s1 - s0) * frac;
    const clamped = Math.max(-1, Math.min(1, interp));
    out[i] = clamped < 0 ? clamped * 0x8000 : clamped * 0x7fff;
  }
  return out;
}

function int16ToBase64(int16: Int16Array): string {
  const bytes = new Uint8Array(int16.buffer, int16.byteOffset, int16.byteLength);
  let binary = '';
  const chunkSize = 0x8000;
  for (let i = 0; i < bytes.length; i += chunkSize) {
    const sub = bytes.subarray(i, i + chunkSize);
    binary += String.fromCharCode(...sub);
  }
  return btoa(binary);
}

function base64ToFloat32Pcm(base64: string): Float32Array {
  const binary = atob(base64);
  const len = binary.length;
  const bytes = new Uint8Array(len);
  for (let i = 0; i < len; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  const int16 = new Int16Array(bytes.buffer, bytes.byteOffset, Math.floor(bytes.byteLength / 2));
  const float32 = new Float32Array(int16.length);
  for (let i = 0; i < int16.length; i++) {
    float32[i] = int16[i] / 32768.0;
  }
  return float32;
}

export function useJarvisLiveSession({
  jarvisActive,
  voiceSettings,
  soundEffectsEnabled,
  memories,
  deviceLocation,
  getCalendarBearerToken,
  calendarTimeZone,
  onTurnCommitted,
  onReplyUpdated,
  onWeatherUpdated,
  onCalendarUpdated,
  onCalendarAuthError,
  onBeforeMicAcquire,
}: UseJarvisLiveSessionOptions) {
  const isNativeAndroid =
    typeof window !== 'undefined' &&
    Boolean((window as any).AndroidBridge || /JarvisAndroidNative/i.test(navigator.userAgent));
  const inIframe = typeof window !== 'undefined' && window.self !== window.top;
  const wakeEngineAvailable =
    typeof window !== 'undefined' &&
    Boolean((window as any).SpeechRecognition || (window as any).webkitSpeechRecognition);

  const [liveState, setLiveState] = useState<LiveVoiceState>('off');
  const [wakeStandbyEnabled, setWakeStandbyEnabled] = useState(false);
  const [micPermission, setMicPermission] = useState<MicPermissionState>('prompt');
  const [liveUserTranscript, setLiveUserTranscript] = useState('');
  const [liveAssistantTranscript, setLiveAssistantTranscript] = useState('');
  const [liveError, setLiveError] = useState<string | null>(null);
  const [micLevel, setMicLevel] = useState(0);
  const [reconnectAttempt, setReconnectAttempt] = useState(0);
  const [diagnosticLogs, setDiagnosticLogs] = useState<AudioDiagnosticEntry[]>([]);
  const [diagnostics, setDiagnostics] = useState<AudioDiagnosticsSummary>({
    environmentLabel: isNativeAndroid
      ? 'Android Nativo (ForegroundService)'
      : inIframe
      ? 'Preview Web (Google AI Studio)'
      : 'Navegador Web',
    isNativeAndroid,
    inIframe,
    isSecureContext: typeof window !== 'undefined' ? Boolean(window.isSecureContext) : false,
    hardwareSampleRate: null,
    packetsSent: 0,
    micTrackLabel: null,
    wakeEngineAvailable,
    lastWakeHeard: '',
  });

  // Refs para evitar closures desatualizadas ou coleta de lixo (GC) em callbacks de áudio/WebSocket
  const liveStateRef = useRef<LiveVoiceState>('off');
  const wakeStandbyRef = useRef(false);
  const jarvisActiveRef = useRef(jarvisActive);
  const voiceSettingsRef = useRef(voiceSettings);
  const soundEnabledRef = useRef(soundEffectsEnabled);
  const memoriesRef = useRef(memories);
  const deviceLocationRef = useRef(deviceLocation);
  const onTurnCommittedRef = useRef(onTurnCommitted);
  const onReplyUpdatedRef = useRef(onReplyUpdated);
  const onWeatherUpdatedRef = useRef(onWeatherUpdated);
  const onCalendarUpdatedRef = useRef(onCalendarUpdated);
  const onCalendarAuthErrorRef = useRef(onCalendarAuthError);
  const getCalendarBearerTokenRef = useRef(getCalendarBearerToken);
  const calendarTimeZoneRef = useRef(calendarTimeZone || 'America/Sao_Paulo');
  const onBeforeMicAcquireRef = useRef(onBeforeMicAcquire);

  const wsRef = useRef<WebSocket | null>(null);
  const wakeRecognitionRef = useRef<any>(null);
  const wakeRestartTimerRef = useRef<number | null>(null);
  const wakeNetworkErrorCountRef = useRef(0);
  const reconnectTimerRef = useRef<number | null>(null);
  const manualCloseRef = useRef(false);
  const endingRequestedRef = useRef(false);
  const endSafetyTimerRef = useRef<number | null>(null);

  const micStreamRef = useRef<MediaStream | null>(null);
  const inputAudioCtxRef = useRef<AudioContext | null>(null);
  const inputSourceNodeRef = useRef<MediaStreamAudioSourceNode | null>(null);
  const inputProcessorRef = useRef<ScriptProcessorNode | null>(null);
  const inputMuteGainRef = useRef<GainNode | null>(null);

  const outputAudioCtxRef = useRef<AudioContext | null>(null);
  const outputGainRef = useRef<GainNode | null>(null);
  const nextStartTimeRef = useRef(0);
  const activeSourcesRef = useRef<Set<AudioBufferSourceNode>>(new Set());

  const userTurnBufferRef = useRef('');
  const assistantTurnBufferRef = useRef('');
  const hadSpeechInTurnRef = useRef(false);
  const lastVoiceTimestampRef = useRef(0);
  const reconnectCountRef = useRef(0);
  const packetsSentRef = useRef(0);
  const zeroFramesCountRef = useRef(0);
  const warnedZeroAudioRef = useRef(false);
  const bargeInSpeechFramesRef = useRef(0);
  const logSeqRef = useRef(1);

  const finishSessionRef = useRef<() => void>(() => {});
  const startLiveSessionRef = useRef<(initialPrompt?: string, isReconnect?: boolean) => void>(() => {});
  const stopAllVoiceActivityRef = useRef<() => void>(() => {});

  const appendLog = useCallback(
    (source: 'MIC' | 'WAKE' | 'LIVE', level: 'info' | 'warn' | 'error', message: string) => {
      const prefix = `[JARVIS-${source}]`;
      if (level === 'error') console.error(prefix, message);
      else if (level === 'warn') console.warn(prefix, message);
      else console.info(prefix, message);

      const entry: AudioDiagnosticEntry = {
        id: logSeqRef.current++,
        time: new Date().toLocaleTimeString('pt-BR'),
        level,
        source,
        message,
      };
      setDiagnosticLogs((prev) => [entry, ...prev].slice(0, 25));
    },
    []
  );

  useEffect(() => {
    liveStateRef.current = liveState;
  }, [liveState]);

  useEffect(() => {
    wakeStandbyRef.current = wakeStandbyEnabled;
  }, [wakeStandbyEnabled]);

  useEffect(() => {
    jarvisActiveRef.current = jarvisActive;
    if (!jarvisActive && liveStateRef.current !== 'off') {
      stopAllVoiceActivityRef.current();
    }
  }, [jarvisActive]);

  useEffect(() => {
    voiceSettingsRef.current = voiceSettings;
    if (outputGainRef.current && outputAudioCtxRef.current) {
      outputGainRef.current.gain.setTargetAtTime(
        Math.max(0, Math.min(1, voiceSettings.volume ?? 1)),
        outputAudioCtxRef.current.currentTime,
        0.02
      );
    }
  }, [voiceSettings]);

  useEffect(() => {
    soundEnabledRef.current = soundEffectsEnabled;
  }, [soundEffectsEnabled]);

  useEffect(() => {
    memoriesRef.current = memories;
  }, [memories]);

  useEffect(() => {
    deviceLocationRef.current = deviceLocation;
    if (deviceLocation && wsRef.current?.readyState === WebSocket.OPEN) {
      try {
        wsRef.current.send(JSON.stringify({ type: 'location', ...deviceLocation }));
      } catch (_) {}
    }
  }, [deviceLocation]);

  useEffect(() => {
    onTurnCommittedRef.current = onTurnCommitted;
  }, [onTurnCommitted]);

  useEffect(() => {
    onReplyUpdatedRef.current = onReplyUpdated;
  }, [onReplyUpdated]);

  useEffect(() => {
    onWeatherUpdatedRef.current = onWeatherUpdated;
  }, [onWeatherUpdated]);

  useEffect(() => {
    onCalendarUpdatedRef.current = onCalendarUpdated;
  }, [onCalendarUpdated]);

  useEffect(() => {
    onCalendarAuthErrorRef.current = onCalendarAuthError;
  }, [onCalendarAuthError]);

  useEffect(() => {
    getCalendarBearerTokenRef.current = getCalendarBearerToken;
  }, [getCalendarBearerToken]);

  useEffect(() => {
    if (calendarTimeZone) {
      calendarTimeZoneRef.current = calendarTimeZone;
    }
  }, [calendarTimeZone]);

  useEffect(() => {
    onBeforeMicAcquireRef.current = onBeforeMicAcquire;
  }, [onBeforeMicAcquire]);

  // Verifica status inicial de permissão de microfone
  useEffect(() => {
    if (typeof navigator === 'undefined' || !navigator.mediaDevices?.getUserMedia) {
      setMicPermission('unsupported');
      appendLog('MIC', 'error', 'API navigator.mediaDevices.getUserMedia indisponível neste contexto.');
      return;
    }
    if (navigator.permissions?.query) {
      navigator.permissions
        .query({ name: 'microphone' as PermissionName })
        .then((perm) => {
          setMicPermission(perm.state as MicPermissionState);
          appendLog('MIC', 'info', `Estado inicial da permissão de microfone: ${perm.state}`);
          perm.onchange = () => {
            setMicPermission(perm.state as MicPermissionState);
            appendLog('MIC', 'info', `Permissão de microfone alterada para: ${perm.state}`);
          };
        })
        .catch(() => {});
    }
  }, [appendLog]);

  // Desbloqueia AudioContexts SINCRONAMENTE dentro do gesto do usuário (evita AudioContext suspenso silencioso)
  const unlockAudioContexts = useCallback(() => {
    try {
      const AudioCtx = window.AudioContext || (window as any).webkitAudioContext;
      if (!AudioCtx) return;

      if (!inputAudioCtxRef.current || inputAudioCtxRef.current.state === 'closed') {
        const inCtx = new AudioCtx();
        inputAudioCtxRef.current = inCtx;
        setDiagnostics((prev) => ({ ...prev, hardwareSampleRate: inCtx.sampleRate }));
      }
      if (inputAudioCtxRef.current.state === 'suspended') {
        inputAudioCtxRef.current.resume().catch(() => {});
      }

      if (!outputAudioCtxRef.current || outputAudioCtxRef.current.state === 'closed') {
        const outCtx = new AudioCtx({ sampleRate: 24000 });
        outputAudioCtxRef.current = outCtx;
        const gain = outCtx.createGain();
        gain.gain.value = Math.max(0, Math.min(1, voiceSettingsRef.current.volume ?? 1));
        gain.connect(outCtx.destination);
        outputGainRef.current = gain;
        nextStartTimeRef.current = outCtx.currentTime;
      }
      if (outputAudioCtxRef.current.state === 'suspended') {
        outputAudioCtxRef.current.resume().catch(() => {});
      }
    } catch (err: any) {
      appendLog('MIC', 'warn', `Aviso ao pré-desbloquear AudioContext: ${err?.message || err}`);
    }
  }, [appendLog]);

  const stopOutputPlayback = useCallback(() => {
    activeSourcesRef.current.forEach((src) => {
      try {
        src.stop();
        src.disconnect();
      } catch (_) {}
    });
    activeSourcesRef.current.clear();
    if (outputAudioCtxRef.current) {
      nextStartTimeRef.current = outputAudioCtxRef.current.currentTime;
    } else {
      nextStartTimeRef.current = 0;
    }
  }, []);

  const stopAudioPipeline = useCallback(() => {
    stopOutputPlayback();

    if (inputProcessorRef.current) {
      try {
        inputProcessorRef.current.onaudioprocess = null;
        inputProcessorRef.current.disconnect();
      } catch (_) {}
      inputProcessorRef.current = null;
    }
    if (inputSourceNodeRef.current) {
      try {
        inputSourceNodeRef.current.disconnect();
      } catch (_) {}
      inputSourceNodeRef.current = null;
    }
    if (inputMuteGainRef.current) {
      try {
        inputMuteGainRef.current.disconnect();
      } catch (_) {}
      inputMuteGainRef.current = null;
    }
    if (inputAudioCtxRef.current) {
      inputAudioCtxRef.current.close().catch(() => {});
      inputAudioCtxRef.current = null;
    }
    if (micStreamRef.current) {
      micStreamRef.current.getTracks().forEach((t) => {
        t.onmute = null;
        t.onunmute = null;
        t.onended = null;
        t.stop();
      });
      micStreamRef.current = null;
    }
    if (outputAudioCtxRef.current) {
      outputAudioCtxRef.current.close().catch(() => {});
      outputAudioCtxRef.current = null;
      outputGainRef.current = null;
    }
    setMicLevel(0);
  }, [stopOutputPlayback]);

  const stopWakeRecognition = useCallback(() => {
    if (wakeRestartTimerRef.current) {
      window.clearTimeout(wakeRestartTimerRef.current);
      wakeRestartTimerRef.current = null;
    }
    if (wakeRecognitionRef.current) {
      try {
        wakeRecognitionRef.current.onend = null;
        wakeRecognitionRef.current.onresult = null;
        wakeRecognitionRef.current.onerror = null;
        wakeRecognitionRef.current.onaudiostart = null;
        wakeRecognitionRef.current.onspeechstart = null;
        wakeRecognitionRef.current.abort();
      } catch (_) {}
      wakeRecognitionRef.current = null;
    }
  }, []);

  const flushTranscriptTurn = useCallback((role: 'user' | 'assistant') => {
    if (role === 'user') {
      const text = userTurnBufferRef.current.trim();
      if (text) {
        onTurnCommittedRef.current?.('user', text);
      }
      userTurnBufferRef.current = '';
      setLiveUserTranscript('');
    } else {
      const text = assistantTurnBufferRef.current.trim();
      if (text) {
        onTurnCommittedRef.current?.('assistant', text);
        onReplyUpdatedRef.current?.(text);
      }
      assistantTurnBufferRef.current = '';
      setLiveAssistantTranscript('');
    }
  }, []);

  const closeLiveWebSocket = useCallback(
    (userInitiated: boolean) => {
      manualCloseRef.current = userInitiated;
      if (endSafetyTimerRef.current) {
        window.clearTimeout(endSafetyTimerRef.current);
        endSafetyTimerRef.current = null;
      }
      if (reconnectTimerRef.current) {
        window.clearTimeout(reconnectTimerRef.current);
        reconnectTimerRef.current = null;
      }
      if (wsRef.current) {
        try {
          if (wsRef.current.readyState === WebSocket.OPEN && userInitiated) {
            wsRef.current.send(JSON.stringify({ type: 'end' }));
          }
          wsRef.current.close(1000, 'Session closed');
        } catch (_) {}
        wsRef.current = null;
      }
      stopAudioPipeline();
      flushTranscriptTurn('user');
      flushTranscriptTurn('assistant');
    },
    [flushTranscriptTurn, stopAudioPipeline]
  );

  const playPcmChunk24k = useCallback((base64Data: string) => {
    let outCtx = outputAudioCtxRef.current;
    if (!outCtx || outCtx.state === 'closed') {
      const AudioCtx = window.AudioContext || (window as any).webkitAudioContext;
      outCtx = new AudioCtx({ sampleRate: 24000 });
      outputAudioCtxRef.current = outCtx;
      const gain = outCtx.createGain();
      gain.gain.value = Math.max(0, Math.min(1, voiceSettingsRef.current.volume ?? 1));
      gain.connect(outCtx.destination);
      outputGainRef.current = gain;
      nextStartTimeRef.current = outCtx.currentTime;
    }
    if (outCtx.state === 'suspended') {
      outCtx.resume().catch(() => {});
    }

    const float32 = base64ToFloat32Pcm(base64Data);
    if (float32.length === 0) return;

    const audioBuffer = outCtx.createBuffer(1, float32.length, 24000);
    audioBuffer.getChannelData(0).set(float32);

    const source = outCtx.createBufferSource();
    source.buffer = audioBuffer;
    source.connect(outputGainRef.current || outCtx.destination);

    const startTime = Math.max(outCtx.currentTime + 0.015, nextStartTimeRef.current);
    source.start(startTime);
    nextStartTimeRef.current = startTime + audioBuffer.duration;

    activeSourcesRef.current.add(source);
    source.onended = () => {
      activeSourcesRef.current.delete(source);
      if (
        activeSourcesRef.current.size === 0 &&
        endingRequestedRef.current &&
        liveStateRef.current !== 'off'
      ) {
        endingRequestedRef.current = false;
        finishSessionRef.current();
      }
    };
  }, []);

  const startWakeWordMonitor = useCallback(() => {
    if (!jarvisActiveRef.current || !wakeStandbyRef.current) return;
    onBeforeMicAcquireRef.current?.();
    stopWakeRecognition();

    const SpeechRecognition =
      (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;

    if (!SpeechRecognition) {
      const msg =
        'Reconhecimento contínuo local de palavra de ativação (Web Speech API) indisponível neste navegador. Use o botão "Conversar ao Vivo".';
      appendLog('WAKE', 'error', msg);
      setLiveError(msg);
      setWakeStandbyEnabled(false);
      wakeStandbyRef.current = false;
      setLiveState('error');
      return;
    }

    setLiveError(null);
    setLiveState('awaiting_wake');
    wakeNetworkErrorCountRef.current = 0;

    try {
      const recognition = new SpeechRecognition();
      recognition.lang = 'pt-BR';
      recognition.continuous = true;
      recognition.interimResults = true;
      recognition.maxAlternatives = 3;

      recognition.onaudiostart = () => {
        appendLog('WAKE', 'info', 'Escuta contínua local da palavra "Jarvis" recebendo áudio do microfone.');
      };

      recognition.onspeechstart = () => {
        appendLog('WAKE', 'info', 'Fala detectada no modo standby; analisando palavra de ativação...');
      };

      recognition.onresult = (event: any) => {
        wakeNetworkErrorCountRef.current = 0;
        let latestText = '';
        for (let i = event.resultIndex; i < event.results.length; i++) {
          const result = event.results[i];
          for (let alt = 0; alt < result.length; alt++) {
            const chunk = result[alt]?.transcript || '';
            if (alt === 0 && chunk) latestText = chunk;
            const hit = containsWakeWord(chunk);
            if (hit.matched) {
              appendLog('WAKE', 'info', `Palavra de ativação "Jarvis" detectada em: "${chunk.trim()}"`);
              setDiagnostics((prev) => ({ ...prev, lastWakeHeard: chunk.trim() }));
              stopWakeRecognition();
              voiceEngine.stop();
              voiceEngine.playUiTone(soundEnabledRef.current, 'activate');
              startLiveSessionRef.current(hit.trailing || undefined, false);
              return;
            }
          }
        }
        if (latestText.trim()) {
          setDiagnostics((prev) => ({ ...prev, lastWakeHeard: latestText.trim() }));
        }
      };

      recognition.onerror = (ev: any) => {
        const errCode = ev?.error || 'unknown';
        appendLog('WAKE', errCode === 'no-speech' ? 'info' : 'warn', `Evento de erro SpeechRecognition: ${errCode}`);

        if (errCode === 'not-allowed' || errCode === 'service-not-allowed') {
          setMicPermission('denied');
          setWakeStandbyEnabled(false);
          wakeStandbyRef.current = false;
          setLiveError(
            'Acesso ao reconhecimento de voz bloqueado pelo navegador/iframe. Verifique as permissões do site ou use "Conversar ao Vivo".'
          );
          setLiveState('error');
          stopWakeRecognition();
        } else if (errCode === 'audio-capture') {
          setWakeStandbyEnabled(false);
          wakeStandbyRef.current = false;
          setLiveError(
            'Nenhum microfone funcional disponível para a escuta contínua ("audio-capture"). Verifique o dispositivo de entrada.'
          );
          setLiveState('error');
          stopWakeRecognition();
        } else if (errCode === 'network') {
          wakeNetworkErrorCountRef.current += 1;
          if (wakeNetworkErrorCountRef.current >= 2) {
            setWakeStandbyEnabled(false);
            wakeStandbyRef.current = false;
            setLiveError(
              'O motor de escuta passiva do navegador falhou por restrição de rede/iframe ("network"). Clique em "Conversar ao Vivo" para falar diretamente via Gemini Live.'
            );
            setLiveState('error');
            stopWakeRecognition();
          }
        }
      };

      recognition.onend = () => {
        if (wakeStandbyRef.current && jarvisActiveRef.current && liveStateRef.current === 'awaiting_wake') {
          wakeRestartTimerRef.current = window.setTimeout(() => {
            if (wakeStandbyRef.current && liveStateRef.current === 'awaiting_wake') {
              try {
                recognition.start();
              } catch (err: any) {
                appendLog('WAKE', 'warn', `Falha ao reiniciar reconhecimento standby: ${err?.message || err}`);
              }
            }
          }, 350);
        }
      };

      wakeRecognitionRef.current = recognition;
      recognition.start();
      appendLog('WAKE', 'info', 'Recognition standby iniciado (lang=pt-BR, continuous=true).');
    } catch (err: any) {
      const msg = err?.message || 'Falha ao iniciar escuta local da palavra "Jarvis".';
      appendLog('WAKE', 'error', msg);
      setLiveError(msg);
      setLiveState('error');
    }
  }, [appendLog, stopWakeRecognition]);

  const finishSessionReturnToStandby = useCallback(() => {
    appendLog('LIVE', 'info', 'Encerrando sessão Gemini Live...');
    closeLiveWebSocket(true);
    voiceEngine.playUiTone(soundEnabledRef.current, 'click');
    if (wakeStandbyRef.current && jarvisActiveRef.current) {
      window.setTimeout(() => {
        if (wakeStandbyRef.current && jarvisActiveRef.current) {
          startWakeWordMonitor();
        }
      }, 200);
    } else {
      setLiveState('off');
    }
  }, [appendLog, closeLiveWebSocket, startWakeWordMonitor]);

  const startLiveSession = useCallback(
    async (initialPrompt?: string, isReconnect = false) => {
      if (!jarvisActiveRef.current) return;

      // Garante desbloqueio síncrono dos AudioContexts e libera qualquer reconhecimento concorrente
      unlockAudioContexts();
      onBeforeMicAcquireRef.current?.();
      stopWakeRecognition();
      voiceEngine.stop();
      closeLiveWebSocket(false);
      manualCloseRef.current = false;
      endingRequestedRef.current = false;
      userTurnBufferRef.current = '';
      assistantTurnBufferRef.current = '';
      packetsSentRef.current = 0;
      zeroFramesCountRef.current = 0;
      warnedZeroAudioRef.current = false;
      bargeInSpeechFramesRef.current = 0;
      setLiveUserTranscript('');
      setLiveAssistantTranscript('');
      setDiagnostics((prev) => ({ ...prev, packetsSent: 0 }));

      if (!isReconnect) {
        reconnectCountRef.current = 0;
        setReconnectAttempt(0);
      }

      setLiveError(null);
      setLiveState(isReconnect ? 'reconnecting' : 'connecting');
      appendLog(
        'LIVE',
        'info',
        `Iniciando sessão Gemini Live (reconnect=${isReconnect}, env=${isNativeAndroid ? 'Android Nativo' : inIframe ? 'AI Studio Preview iFrame' : 'Web'}).`
      );

      if (!navigator.mediaDevices?.getUserMedia) {
        setMicPermission('unsupported');
        const msg = 'Captura de microfone indisponível neste dispositivo, WebView ou contexto inseguro.';
        appendLog('MIC', 'error', msg);
        setLiveError(msg);
        setLiveState('error');
        return;
      }

      try {
        const devices = await navigator.mediaDevices.enumerateDevices();
        const inputs = devices.filter((d) => d.kind === 'audioinput');
        appendLog('MIC', 'info', `Dispositivos de entrada detectados: ${inputs.length}`);
      } catch (_) {}

      // 1. Solicitar microfone com cancelamento de eco e fallback automático caso alguma constraint falhe
      let stream: MediaStream;
      try {
        try {
          stream = await navigator.mediaDevices.getUserMedia({
            audio: {
              echoCancellation: true,
              noiseSuppression: true,
              autoGainControl: true,
              channelCount: 1,
            },
          });
        } catch (constraintErr: any) {
          if (constraintErr?.name === 'OverconstrainedError' || constraintErr?.name === 'TypeError') {
            appendLog('MIC', 'warn', `Fallback para getUserMedia({ audio: true }) após ${constraintErr?.name}`);
            stream = await navigator.mediaDevices.getUserMedia({ audio: true });
          } else {
            throw constraintErr;
          }
        }

        setMicPermission('granted');
        micStreamRef.current = stream;

        const track = stream.getAudioTracks()[0];
        if (!track) {
          throw new Error('MediaStream aberto sem nenhuma faixa de áudio ativa.');
        }

        const settings = track.getSettings?.() || {};
        setDiagnostics((prev) => ({
          ...prev,
          micTrackLabel: track.label || 'Microfone Padrão',
        }));

        appendLog(
          'MIC',
          'info',
          `Microfone capturado: "${track.label || 'padrão'}" (readyState=${track.readyState}, muted=${track.muted}, sampleRate=${settings.sampleRate ?? 'auto'}, echoCancellation=${settings.echoCancellation ?? 'n/a'})`
        );

        track.onmute = () => {
          appendLog('MIC', 'warn', 'Faixa de áudio mutada pelo hardware ou sistema operacional.');
        };
        track.onunmute = () => {
          appendLog('MIC', 'info', 'Faixa de áudio reativada pelo sistema.');
        };
        track.onended = () => {
          appendLog('MIC', 'error', 'Faixa de microfone encerrada inesperadamente pelo sistema.');
          if (liveStateRef.current !== 'off') {
            setLiveError('O microfone foi desconectado ou interrompido pelo sistema.');
          }
        };
      } catch (err: any) {
        const denied =
          err?.name === 'NotAllowedError' ||
          err?.name === 'PermissionDeniedError' ||
          err?.name === 'SecurityError';
        setMicPermission(denied ? 'denied' : 'prompt');
        const msg = denied
          ? 'Permissão de microfone negada ou bloqueada pela política do navegador/iframe. Verifique o ícone de cadeado ou permissões do Preview.'
          : `Falha ao abrir microfone (${err?.name || 'erro'}): ${err?.message || 'verifique se há microfone conectado.'}`;
        appendLog('MIC', 'error', msg);
        setLiveError(msg);
        setLiveState('error');
        return;
      }

      // 2. Solicitar token temporário de uso único no servidor (credenciais protegidas)
      let tokenData: { token: string; wsPath: string };
      try {
        const calendarBearer = getCalendarBearerTokenRef.current?.() || null;
        const headers: Record<string, string> = {
          'Content-Type': 'application/json',
          'X-Time-Zone': calendarTimeZoneRef.current,
        };
        if (calendarBearer) {
          headers.Authorization = `Bearer ${calendarBearer}`;
        }

        const tokenResp = await fetch('/api/jarvis/live-token', {
          method: 'POST',
          headers,
          body: JSON.stringify({
            persona: voiceSettingsRef.current.persona,
            initialPrompt: initialPrompt || '',
            userPreferences: memoriesRef.current.filter((m) => m.category === 'preference'),
            location: deviceLocationRef.current,
            timeZone: calendarTimeZoneRef.current,
          }),
        });
        const body = await tokenResp.json();
        if (!tokenResp.ok || !body?.token) {
          throw new Error(body?.error || 'Falha ao obter token temporário no servidor.');
        }
        tokenData = body;
        appendLog('LIVE', 'info', 'Token temporário obtido no servidor; abrindo túnel WebSocket...');
      } catch (err: any) {
        stopAudioPipeline();
        const msg = err?.message || 'Erro de autenticação segura com o servidor JARVIS.';
        appendLog('LIVE', 'error', msg);
        setLiveError(msg);
        setLiveState('error');
        return;
      }

      // 3. Abrir WebSocket autenticado
      const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
      const wsUrl = `${protocol}//${window.location.host}${tokenData.wsPath}?token=${encodeURIComponent(
        tokenData.token
      )}`;

      const ws = new WebSocket(wsUrl);
      wsRef.current = ws;

      ws.onopen = async () => {
        reconnectCountRef.current = 0;
        setReconnectAttempt(0);
        appendLog('LIVE', 'info', 'WebSocket conectado ao servidor; inicializando pipeline PCM 16 kHz...');

        try {
          const AudioCtx = window.AudioContext || (window as any).webkitAudioContext;
          let inputCtx = inputAudioCtxRef.current;
          if (!inputCtx || inputCtx.state === 'closed') {
            inputCtx = new AudioCtx();
            inputAudioCtxRef.current = inputCtx;
          }
          if (inputCtx.state === 'suspended') {
            await inputCtx.resume();
          }

          setDiagnostics((prev) => ({
            ...prev,
            hardwareSampleRate: inputCtx!.sampleRate,
          }));
          appendLog(
            'MIC',
            'info',
            `AudioContext de entrada ativo (state=${inputCtx.state}, hardwareRate=${inputCtx.sampleRate}Hz -> resample 16000Hz)`
          );

          const source = inputCtx.createMediaStreamSource(stream);
          const processor = inputCtx.createScriptProcessor(4096, 1, 1);
          const muteSink = inputCtx.createGain();
          muteSink.gain.value = 0;

          // Retenção explícita em refs para evitar que o GC pause onaudioprocess no Chromium
          inputSourceNodeRef.current = source;
          inputProcessorRef.current = processor;
          inputMuteGainRef.current = muteSink;

          processor.onaudioprocess = (ev) => {
            if (ws.readyState !== WebSocket.OPEN) return;
            const samples = ev.inputBuffer.getChannelData(0);

            let sumSq = 0;
            let peak = 0;
            for (let i = 0; i < samples.length; i++) {
              const abs = Math.abs(samples[i]);
              if (abs > peak) peak = abs;
              sumSq += samples[i] * samples[i];
            }
            const rms = Math.sqrt(sumSq / samples.length);
            const scaledLevel = Math.min(1, rms * 14);
            setMicLevel(scaledLevel);

            if (peak === 0) {
              zeroFramesCountRef.current += 1;
              if (zeroFramesCountRef.current >= 35 && !warnedZeroAudioRef.current) {
                warnedZeroAudioRef.current = true;
                appendLog(
                  'MIC',
                  'warn',
                  'Captura aberta, porém 35 blocos seguidos vieram zerados (verifique mudo de hardware/SO).'
                );
              }
            } else {
              zeroFramesCountRef.current = 0;
            }

            const now = Date.now();
            if (rms > 0.008) {
              hadSpeechInTurnRef.current = true;
              lastVoiceTimestampRef.current = now;

              if (liveStateRef.current === 'speaking') {
                bargeInSpeechFramesRef.current += 1;
                if (bargeInSpeechFramesRef.current >= 3) {
                  appendLog('LIVE', 'info', 'Fala do usuário detectada durante resposta — interrompendo áudio local.');
                  stopOutputPlayback();
                  flushTranscriptTurn('assistant');
                  setLiveState('listening');
                  bargeInSpeechFramesRef.current = 0;
                }
              } else {
                bargeInSpeechFramesRef.current = 0;
                if (liveStateRef.current === 'processing') {
                  setLiveState('listening');
                }
              }
            } else {
              bargeInSpeechFramesRef.current = 0;
              if (
                hadSpeechInTurnRef.current &&
                now - lastVoiceTimestampRef.current > 950 &&
                liveStateRef.current === 'listening'
              ) {
                hadSpeechInTurnRef.current = false;
                setLiveState('processing');
              }
            }

            const pcm16 = downsampleTo16k(samples, inputCtx!.sampleRate);
            const base64Audio = int16ToBase64(pcm16);
            ws.send(JSON.stringify({ type: 'audio', data: base64Audio }));

            packetsSentRef.current += 1;
            if (packetsSentRef.current === 1) {
              appendLog(
                'LIVE',
                'info',
                `Primeiro pacote PCM 16kHz enviado ao Gemini Live (${pcm16.length * 2} bytes).`
              );
              setDiagnostics((prev) => ({ ...prev, packetsSent: 1 }));
            } else if (packetsSentRef.current % 12 === 0) {
              setDiagnostics((prev) => ({ ...prev, packetsSent: packetsSentRef.current }));
            }
          };

          source.connect(processor);
          processor.connect(muteSink);
          muteSink.connect(inputCtx.destination);
        } catch (audioErr: any) {
          const msg = `Erro ao inicializar captura Web Audio: ${audioErr?.message || audioErr}`;
          appendLog('MIC', 'error', msg);
          setLiveError(msg);
          setLiveState('error');
          closeLiveWebSocket(true);
        }
      };

      ws.onmessage = (event) => {
        try {
          const msg = JSON.parse(event.data);

          if (msg.type === 'ready') {
            appendLog('LIVE', 'info', `Sessão pronta (${msg.model} · voz ${msg.voiceName}).`);
            setLiveState('listening');
          } else if (msg.type === 'tool_call') {
            const label =
              msg.name === 'get_calendar_events'
                ? `Consultando Google Agenda (${msg.args?.dateQuery || 'hoje'})...`
                : `Consultando previsão meteorológica real (${msg.args?.city || 'localização do dispositivo'})...`;
            appendLog('LIVE', 'info', label);
            setLiveState('processing');
          } else if (msg.type === 'weather_update' && msg.weather) {
            appendLog(
              'LIVE',
              'info',
              `Meteorologia atualizada: ${msg.weather.city} (${msg.weather.temperatureC}°C · ${msg.weather.conditionLabel})`
            );
            onWeatherUpdatedRef.current?.(msg.weather);
          } else if (msg.type === 'calendar_update' && msg.calendar) {
            appendLog(
              'LIVE',
              'info',
              `Google Agenda lido (${msg.calendar.rangeLabel}): ${msg.calendar.totalCount} compromisso(s).`
            );
            onCalendarUpdatedRef.current?.(msg.calendar);
          } else if (msg.type === 'calendar_error') {
            appendLog('LIVE', 'warn', msg.error || 'Erro ao consultar Google Agenda.');
            onCalendarAuthErrorRef.current?.(msg.code, msg.error);
          } else if (msg.type === 'input_transcript' && msg.text) {
            if (assistantTurnBufferRef.current.trim()) {
              flushTranscriptTurn('assistant');
            }
            userTurnBufferRef.current = (userTurnBufferRef.current + ' ' + msg.text).trim();
            setLiveUserTranscript(userTurnBufferRef.current);

            if (isSessionEndCommand(userTurnBufferRef.current)) {
              appendLog('LIVE', 'info', 'Comando de encerramento detectado na transcrição.');
              endingRequestedRef.current = true;
              endSafetyTimerRef.current = window.setTimeout(() => {
                if (endingRequestedRef.current) {
                  endingRequestedRef.current = false;
                  finishSessionReturnToStandby();
                }
              }, 7000);
            }
          } else if (msg.type === 'output_transcript' && msg.text) {
            if (userTurnBufferRef.current.trim()) {
              flushTranscriptTurn('user');
            }
            assistantTurnBufferRef.current = assistantTurnBufferRef.current + msg.text;
            setLiveAssistantTranscript(assistantTurnBufferRef.current.trim());
          } else if (msg.type === 'audio' && msg.data) {
            if (userTurnBufferRef.current.trim()) {
              flushTranscriptTurn('user');
            }
            setLiveState('speaking');
            playPcmChunk24k(msg.data);
          } else if (msg.type === 'interrupted') {
            appendLog('LIVE', 'info', 'Interrupção (barge-in) confirmada pelo Gemini Live.');
            stopOutputPlayback();
            flushTranscriptTurn('assistant');
            setLiveState('listening');
          } else if (msg.type === 'turn_complete') {
            flushTranscriptTurn('user');
            flushTranscriptTurn('assistant');
            if (endingRequestedRef.current && activeSourcesRef.current.size === 0) {
              endingRequestedRef.current = false;
              finishSessionReturnToStandby();
            } else if (!endingRequestedRef.current) {
              setLiveState('listening');
            }
          } else if (msg.type === 'error') {
            appendLog('LIVE', 'error', msg.message || 'Erro retornado pelo servidor Gemini Live.');
            setLiveError(msg.message || 'Erro durante a sessão Gemini Live.');
          }
        } catch (_) {}
      };

      ws.onclose = (ev) => {
        appendLog('LIVE', ev.code === 1000 ? 'info' : 'warn', `WebSocket fechado (code=${ev.code})`);
        stopAudioPipeline();
        if (manualCloseRef.current || endingRequestedRef.current) {
          return;
        }
        if (ev.code !== 1000 && jarvisActiveRef.current && reconnectCountRef.current < 3) {
          const nextAttempt = reconnectCountRef.current + 1;
          reconnectCountRef.current = nextAttempt;
          setReconnectAttempt(nextAttempt);
          setLiveState('reconnecting');
          setLiveError(`Conexão interrompida. Reconectando (${nextAttempt}/3)...`);
          reconnectTimerRef.current = window.setTimeout(() => {
            startLiveSession(undefined, true);
          }, nextAttempt * 1200);
        } else if (ev.code !== 1000) {
          setLiveError('A conexão com o Gemini Live foi encerrada. Toque para reconectar.');
          setLiveState('error');
        } else if (wakeStandbyRef.current && jarvisActiveRef.current) {
          startWakeWordMonitor();
        } else {
          setLiveState('off');
        }
      };

      ws.onerror = () => {
        appendLog('LIVE', 'error', 'Falha no canal WebSocket /api/jarvis/live-ws.');
      };
    },
    [
      appendLog,
      closeLiveWebSocket,
      finishSessionReturnToStandby,
      flushTranscriptTurn,
      inIframe,
      isNativeAndroid,
      playPcmChunk24k,
      stopAudioPipeline,
      stopOutputPlayback,
      stopWakeRecognition,
      unlockAudioContexts,
    ]
  );

  const stopAllVoiceActivity = useCallback(() => {
    setWakeStandbyEnabled(false);
    wakeStandbyRef.current = false;
    stopWakeRecognition();
    closeLiveWebSocket(true);
    setLiveError(null);
    setLiveState('off');
  }, [closeLiveWebSocket, stopWakeRecognition]);

  useEffect(() => {
    finishSessionRef.current = finishSessionReturnToStandby;
    startLiveSessionRef.current = startLiveSession;
    stopAllVoiceActivityRef.current = stopAllVoiceActivity;
  }, [finishSessionReturnToStandby, startLiveSession, stopAllVoiceActivity]);

  const toggleWakeStandby = useCallback(async () => {
    if (!jarvisActiveRef.current) return;

    if (wakeStandbyRef.current) {
      appendLog('WAKE', 'info', 'Standby por palavra de ativação desativado pelo usuário.');
      setWakeStandbyEnabled(false);
      wakeStandbyRef.current = false;
      stopWakeRecognition();
      if (liveStateRef.current === 'awaiting_wake' || liveStateRef.current === 'error') {
        setLiveState('off');
      }
      return;
    }

    unlockAudioContexts();
    onBeforeMicAcquireRef.current?.();

    // Garante autorização explícita do microfone antes de permanecer em standby
    try {
      const testStream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const track = testStream.getAudioTracks()[0];
      setDiagnostics((prev) => ({
        ...prev,
        micTrackLabel: track?.label || prev.micTrackLabel || 'Microfone Padrão',
      }));
      appendLog('MIC', 'info', `Autorização de microfone confirmada para standby ("${track?.label || 'padrão'}").`);
      testStream.getTracks().forEach((t) => t.stop());
      setMicPermission('granted');
    } catch (err: any) {
      const denied =
        err?.name === 'NotAllowedError' ||
        err?.name === 'PermissionDeniedError' ||
        err?.name === 'SecurityError';
      setMicPermission(denied ? 'denied' : 'prompt');
      const msg =
        'Para manter a palavra de ativação "Jarvis" em espera, autorize o acesso ao microfone no navegador.';
      appendLog('MIC', 'error', `${msg} (${err?.name || 'erro'})`);
      setLiveError(msg);
      setLiveState('error');
      return;
    }

    setWakeStandbyEnabled(true);
    wakeStandbyRef.current = true;
    // Aguarda breve liberação da faixa pelo SO/Android antes de abrir SpeechRecognition
    window.setTimeout(() => {
      if (wakeStandbyRef.current && jarvisActiveRef.current) {
        startWakeWordMonitor();
      }
    }, 180);
  }, [appendLog, startWakeWordMonitor, stopWakeRecognition, unlockAudioContexts]);

  const interruptAssistantSpeech = useCallback(() => {
    appendLog('LIVE', 'info', 'Reprodução do JARVIS interrompida manualmente.');
    stopOutputPlayback();
    flushTranscriptTurn('assistant');
    if (liveStateRef.current === 'speaking') {
      setLiveState('listening');
    }
  }, [appendLog, flushTranscriptTurn, stopOutputPlayback]);

  // Cleanup ao desmontar a aplicação
  useEffect(() => {
    return () => {
      stopWakeRecognition();
      closeLiveWebSocket(true);
    };
  }, [closeLiveWebSocket, stopWakeRecognition]);

  return {
    liveState,
    wakeStandbyEnabled,
    micPermission,
    liveUserTranscript,
    liveAssistantTranscript,
    liveError,
    micLevel,
    reconnectAttempt,
    diagnosticLogs,
    diagnostics,
    toggleWakeStandby,
    startLiveSession: (promptText?: string) => startLiveSession(promptText, false),
    endLiveSession: finishSessionReturnToStandby,
    stopAllVoiceActivity,
    interruptAssistantSpeech,
    pauseWakeMonitorForManualMic: stopWakeRecognition,
  };
}
