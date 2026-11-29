import React, { useState } from 'react';
import {
  Radio,
  Mic,
  MicOff,
  Square,
  PhoneOff,
  RefreshCw,
  AlertTriangle,
  AudioLines,
  Activity,
  ChevronDown,
  ChevronUp,
} from 'lucide-react';
import {
  AudioDiagnosticEntry,
  AudioDiagnosticsSummary,
  LiveVoiceState,
  MicPermissionState,
} from '../hooks/useJarvisLiveSession';

interface LiveConversationBarProps {
  jarvisActive: boolean;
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
  compact?: boolean;
}

const STATE_UI: Record<
  LiveVoiceState,
  { label: string; dotColor: string; textColor: string; hint: string }
> = {
  off: {
    label: 'Modo Live Desligado',
    dotColor: 'bg-slate-500',
    textColor: 'text-slate-300',
    hint: 'Ative a escuta contínua "Jarvis" ou inicie a conversa bidirecional em tempo real.',
  },
  awaiting_wake: {
    label: 'Aguardando ativação ("Jarvis")',
    dotColor: 'bg-sky-400 animate-pulse',
    textColor: 'text-sky-300',
    hint: 'Microfone em espera local. Diga "Jarvis" para iniciar a sessão.',
  },
  connecting: {
    label: 'Conectando ao Gemini Live...',
    dotColor: 'bg-cyan-300 animate-ping',
    textColor: 'text-cyan-300',
    hint: 'Autenticando sessão segura com token temporário...',
  },
  listening: {
    label: 'Ouvindo (Gemini Live)',
    dotColor: 'bg-cyan-400 animate-pulse',
    textColor: 'text-cyan-300',
    hint: 'Fale naturalmente. Para encerrar, diga "Obrigado, Jarvis".',
  },
  processing: {
    label: 'Processando',
    dotColor: 'bg-indigo-400 animate-pulse',
    textColor: 'text-indigo-300',
    hint: 'Analisando sua fala em tempo real...',
  },
  speaking: {
    label: 'Falando',
    dotColor: 'bg-emerald-400 animate-pulse',
    textColor: 'text-emerald-300',
    hint: 'Você pode interromper falando normalmente ou tocando em Interromper.',
  },
  reconnecting: {
    label: 'Reconectando...',
    dotColor: 'bg-amber-400 animate-ping',
    textColor: 'text-amber-300',
    hint: 'Restabelecendo canal bidirecional com o servidor...',
  },
  error: {
    label: 'Atenção na Conexão / Microfone',
    dotColor: 'bg-rose-400',
    textColor: 'text-rose-300',
    hint: 'Verifique a permissão de microfone ou tente reconectar.',
  },
};

export const LiveConversationBar: React.FC<LiveConversationBarProps> = ({
  jarvisActive,
  liveState,
  wakeStandbyEnabled,
  micPermission,
  liveUserTranscript,
  liveAssistantTranscript,
  liveError,
  micLevel,
  diagnosticLogs = [],
  diagnostics,
  onToggleWakeStandby,
  onStartLiveSession,
  onEndLiveSession,
  onInterruptSpeech,
  compact = false,
}) => {
  const [showDiagnostics, setShowDiagnostics] = useState(false);

  const ui = STATE_UI[liveState];
  const isLiveSessionActive =
    liveState === 'connecting' ||
    liveState === 'listening' ||
    liveState === 'processing' ||
    liveState === 'speaking' ||
    liveState === 'reconnecting';

  return (
    <section
      aria-label="Conversação Bidirecional Gemini Live"
      className="bg-[#071020]/90 border border-cyan-500/35 rounded-2xl p-4 space-y-3 shadow-lg"
    >
      {/* Cabeçalho de Estado + Controles */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5 min-w-0">
          <span className={`w-2.5 h-2.5 rounded-full shrink-0 ${ui.dotColor}`} />
          <div className="min-w-0">
            <div className="flex items-center gap-2 text-xs font-mono font-bold">
              <Radio className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
              <span className={`truncate ${ui.textColor}`}>{ui.label}</span>
            </div>
            {!compact && <p className="text-[11px] text-slate-400 truncate">{ui.hint}</p>}
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2 text-xs font-mono">
          {/* Botão Escuta Contínua Palavra-Chave "Jarvis" */}
          <button
            type="button"
            disabled={!jarvisActive}
            onClick={onToggleWakeStandby}
            className={`min-h-[40px] px-3 py-1.5 rounded-xl border flex items-center gap-1.5 transition-colors cursor-pointer whitespace-nowrap disabled:opacity-40 ${
              wakeStandbyEnabled
                ? 'bg-sky-500/20 border-sky-400 text-sky-200 font-bold'
                : 'bg-slate-900 border-slate-700 text-slate-300 hover:border-cyan-500/40'
            }`}
            title='Manter microfone em espera pela palavra de ativação "Jarvis"'
          >
            {wakeStandbyEnabled ? (
              <Mic className="w-3.5 h-3.5 text-sky-300" />
            ) : (
              <MicOff className="w-3.5 h-3.5 text-slate-400" />
            )}
            <span>{wakeStandbyEnabled ? 'Standby "Jarvis": ON' : 'Ativar por "Jarvis"'}</span>
          </button>

          {/* Interromper fala durante reprodução */}
          {liveState === 'speaking' && (
            <button
              type="button"
              onClick={onInterruptSpeech}
              className="min-h-[40px] px-3 py-1.5 rounded-xl bg-amber-500 hover:bg-amber-400 text-slate-950 font-bold flex items-center gap-1.5 cursor-pointer whitespace-nowrap"
            >
              <Square className="w-3 h-3 fill-current" />
              <span>Interromper</span>
            </button>
          )}

          {/* Iniciar / Encerrar Sessão Bidirecional Gemini Live */}
          {isLiveSessionActive ? (
            <button
              type="button"
              onClick={onEndLiveSession}
              className="min-h-[40px] px-3.5 py-1.5 rounded-xl bg-rose-500/20 border border-rose-500/50 text-rose-200 hover:bg-rose-500/30 font-bold flex items-center gap-1.5 cursor-pointer whitespace-nowrap"
            >
              <PhoneOff className="w-3.5 h-3.5" />
              <span>Encerrar Live</span>
            </button>
          ) : (
            <button
              type="button"
              disabled={!jarvisActive}
              onClick={onStartLiveSession}
              className="min-h-[40px] px-3.5 py-1.5 rounded-xl bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-bold flex items-center gap-1.5 cursor-pointer whitespace-nowrap disabled:opacity-40"
            >
              <AudioLines className="w-3.5 h-3.5" />
              <span>{liveState === 'error' ? 'Reconectar Live' : 'Conversar ao Vivo'}</span>
            </button>
          )}

          {/* Toggle de Diagnóstico Real de Áudio */}
          <button
            type="button"
            onClick={() => setShowDiagnostics((v) => !v)}
            className="min-h-[40px] px-2.5 py-1.5 rounded-xl bg-slate-900 border border-slate-700 text-slate-300 hover:border-cyan-500/40 flex items-center gap-1 cursor-pointer whitespace-nowrap"
            title="Abrir logs e diagnóstico de captura de áudio e conexão"
          >
            <Activity className="w-3.5 h-3.5 text-cyan-400" />
            {!compact && <span>Diagnóstico</span>}
            {showDiagnostics ? (
              <ChevronUp className="w-3 h-3 text-slate-400" />
            ) : (
              <ChevronDown className="w-3 h-3 text-slate-400" />
            )}
          </button>
        </div>
      </div>

      {/* Feedback de escuta local durante standby pela palavra "Jarvis" */}
      {liveState === 'awaiting_wake' && diagnostics?.lastWakeHeard && (
        <div className="bg-slate-950/80 border border-sky-500/30 rounded-xl px-3 py-1.5 text-[11px] font-mono text-sky-200 truncate">
          Última captação standby: &ldquo;{diagnostics.lastWakeHeard}&rdquo;
        </div>
      )}

      {/* Medidor acústico em tempo real durante sessão ativa */}
      {isLiveSessionActive && (
        <div className="space-y-2 pt-1">
          <div className="flex items-center gap-3">
            <span className="text-[10px] font-mono text-slate-400 uppercase shrink-0">
              Entrada 16kHz PCM
            </span>
            <div className="flex-1 h-1.5 bg-slate-900 rounded-full overflow-hidden">
              <div
                className="h-full bg-gradient-to-r from-cyan-500 to-emerald-400 transition-all duration-75"
                style={{ width: `${Math.max(4, Math.round(micLevel * 100))}%` }}
              />
            </div>
            <span className="text-[10px] font-mono text-cyan-300 shrink-0 tabular-nums">
              {diagnostics ? `${diagnostics.packetsSent} pcts` : 'Gemini Live'}
            </span>
          </div>

          {(liveUserTranscript || liveAssistantTranscript) && (
            <div className="bg-slate-950/90 border border-slate-800 rounded-xl p-2.5 text-xs space-y-1">
              {liveUserTranscript && (
                <div className="text-cyan-200">
                  <span className="font-mono text-[10px] text-slate-400 mr-1.5">Você:</span>
                  {liveUserTranscript}
                </div>
              )}
              {liveAssistantTranscript && (
                <div className="text-slate-100">
                  <span className="font-mono text-[10px] text-emerald-400 mr-1.5">J.A.R.V.I.S.:</span>
                  {liveAssistantTranscript}
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* Aviso de erro / permissão / reconexão */}
      {liveError && (
        <div className="flex items-center justify-between gap-3 bg-rose-950/40 border border-rose-500/40 rounded-xl px-3 py-2 text-[11px] text-rose-200">
          <div className="flex items-center gap-2 min-w-0">
            <AlertTriangle className="w-3.5 h-3.5 text-rose-400 shrink-0" />
            <span>{liveError}</span>
          </div>
          {micPermission !== 'denied' && (
            <button
              type="button"
              onClick={onStartLiveSession}
              className="text-cyan-300 hover:underline font-mono flex items-center gap-1 shrink-0 cursor-pointer"
            >
              <RefreshCw className="w-3 h-3" />
              <span>Tentar</span>
            </button>
          )}
        </div>
      )}

      {/* Painel Expansível de Diagnóstico de Microfone, WebSocket e Ambiente */}
      {showDiagnostics && (
        <div className="bg-slate-950/95 border border-slate-800 rounded-xl p-3 space-y-2 text-[11px] font-mono">
          {diagnostics && (
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-slate-300 pb-2 border-b border-slate-800">
              <div>
                <span className="text-slate-500 block">Ambiente</span>
                <span className="text-cyan-300">{diagnostics.environmentLabel}</span>
              </div>
              <div>
                <span className="text-slate-500 block">Microfone</span>
                <span className="text-slate-200 truncate block">
                  {micPermission} {diagnostics.micTrackLabel ? `· ${diagnostics.micTrackLabel}` : ''}
                </span>
              </div>
              <div>
                <span className="text-slate-500 block">Taxa / Saída PCM</span>
                <span className="text-slate-200">
                  {diagnostics.hardwareSampleRate ? `${diagnostics.hardwareSampleRate}Hz → 16kHz` : 'Aguardando'} · {diagnostics.packetsSent} pcts
                </span>
              </div>
              <div>
                <span className="text-slate-500 block">Wake Word (Web)</span>
                <span className={diagnostics.wakeEngineAvailable ? 'text-emerald-400' : 'text-amber-400'}>
                  {diagnostics.wakeEngineAvailable ? 'SpeechRecognition OK' : 'Indisponível (use Ao Vivo)'}
                </span>
              </div>
            </div>
          )}

          {!diagnostics?.isNativeAndroid && (
            <p className="text-[10px] text-slate-400">
              No Preview do Google AI Studio a captura usa Web Audio (getUserMedia → PCM 16 kHz) e SpeechRecognition do navegador; no APK Android nativo a captura roda contínua via JarvisForegroundService + AudioRecord 16 kHz.
            </p>
          )}

          <div className="max-h-36 overflow-y-auto space-y-1">
            {diagnosticLogs.length === 0 ? (
              <div className="text-slate-500">
                Toque em &ldquo;Ativar por Jarvis&rdquo; ou &ldquo;Conversar ao Vivo&rdquo; para registrar eventos de áudio.
              </div>
            ) : (
              diagnosticLogs.map((entry) => (
                <div
                  key={entry.id}
                  className={
                    entry.level === 'error'
                      ? 'text-rose-300'
                      : entry.level === 'warn'
                      ? 'text-amber-300'
                      : 'text-slate-300'
                  }
                >
                  <span className="text-slate-500">{entry.time}</span>{' '}
                  <span className="text-cyan-400">[{entry.source}]</span> {entry.message}
                </div>
              ))
            )}
          </div>
        </div>
      )}
    </section>
  );
};
