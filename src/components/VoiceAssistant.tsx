import React, { useState, useEffect, useRef } from 'react';
import { Mic, MicOff, Volume2, VolumeX, Send, Sparkles, Sliders, Square } from 'lucide-react';
import { VoiceSettings, VOICE_PROFILES } from '../types/voice';
import { voiceEngine, VoicePlaybackState } from '../utils/voiceEngine';
import { LiveConversationBar } from './LiveConversationBar';
import { LiveControlProps } from './KartikCommandHome';

interface VoiceAssistantProps {
  onSendMessage: (text: string) => Promise<string | void>;
  isProcessing: boolean;
  onStatusChange: (status: 'idle' | 'listening' | 'thinking' | 'speaking') => void;
  lastReply: string;
  voiceSettings: VoiceSettings;
  onUpdateVoiceSettings?: (settings: VoiceSettings) => void;
  onOpenVoiceSettings?: () => void;
  onToggleAutoSpeak?: () => void;
  jarvisActive?: boolean;
  liveControl?: LiveControlProps;
}

export const VoiceAssistant: React.FC<VoiceAssistantProps> = ({
  onSendMessage,
  isProcessing,
  onStatusChange,
  lastReply,
  voiceSettings,
  onUpdateVoiceSettings,
  onOpenVoiceSettings,
  onToggleAutoSpeak,
  jarvisActive = true,
  liveControl,
}) => {
  const [isListening, setIsListening] = useState(false);
  const [transcript, setTranscript] = useState('');
  const [inputText, setInputText] = useState('');
  const [supportedRecognition, setSupportedRecognition] = useState(true);
  const [playbackState, setPlaybackState] = useState<VoicePlaybackState>(voiceEngine.getPlaybackState());
  const recognitionRef = useRef<any>(null);
  const transcriptRef = useRef('');

  useEffect(() => {
    const unsub = voiceEngine.onStateChange((st) => {
      setPlaybackState(st);
      if (st === 'speaking') {
        onStatusChange('speaking');
      } else if (st === 'loading') {
        onStatusChange('thinking');
      } else {
        onStatusChange('idle');
      }
    });
    return () => unsub();
  }, [onStatusChange]);

  useEffect(() => {
    const SpeechRecognition =
      (window as any).SpeechRecognition || (window as any).webkitSpeechRecognition;

    if (SpeechRecognition) {
      try {
        const recognition = new SpeechRecognition();
        recognition.lang = 'pt-BR';
        recognition.continuous = false;
        recognition.interimResults = true;

        recognition.onstart = () => {
          setIsListening(true);
          onStatusChange('listening');
        };

        recognition.onresult = (event: any) => {
          let currentTranscript = '';
          for (let i = 0; i < event.results.length; i++) {
            currentTranscript += event.results[i][0].transcript;
          }
          transcriptRef.current = currentTranscript;
          setTranscript(currentTranscript);
        };

        recognition.onerror = (ev: any) => {
          console.warn('[JARVIS-MIC] Erro no reconhecimento pontual de VoiceAssistant:', ev?.error || ev);
          setIsListening(false);
          onStatusChange('idle');
        };

        recognition.onend = () => {
          setIsListening(false);
          const finalText = transcriptRef.current.trim();
          transcriptRef.current = '';
          if (finalText) {
            handleVoiceSubmit(finalText);
          } else {
            onStatusChange('idle');
          }
        };

        recognitionRef.current = recognition;
      } catch (e) {
        console.warn('Reconhecimento de fala não inicializado:', e);
        setSupportedRecognition(false);
      }
    } else {
      setSupportedRecognition(false);
    }

    return () => {
      if (recognitionRef.current) {
        try {
          recognitionRef.current.abort();
        } catch (_) {}
      }
    };
  }, []);

  const speakWithJarvis = (text: string) => {
    if (!voiceSettings.autoSpeak || !text) return;
    voiceEngine.speak(text, voiceSettings);
  };

  const toggleListening = () => {
    if (liveControl?.liveState === 'speaking') {
      liveControl.onInterruptSpeech();
      return;
    }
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

    if (!recognitionRef.current) {
      const simulatedCmd = prompt('Digite o comando de voz para o JARVIS:', 'Jarvis, está me ouvindo?');
      if (simulatedCmd) {
        handleVoiceSubmit(simulatedCmd);
      }
      return;
    }

    if (isListening) {
      recognitionRef.current.stop();
      setIsListening(false);
      onStatusChange('idle');
    } else {
      liveControl?.onPauseWakeForManualMic?.();
      setTranscript('');
      transcriptRef.current = '';
      try {
        recognitionRef.current.start();
      } catch (err) {
        console.warn('[JARVIS-MIC] Erro ao iniciar escuta:', err);
      }
    }
  };

  const handleVoiceSubmit = async (text: string) => {
    onStatusChange('thinking');
    const reply = await onSendMessage(text);
    // Reproduz exclusivamente a resposta do assistente JARVIS (nunca mensagens do usuário)
    if (reply && typeof reply === 'string' && voiceSettings.autoSpeak) {
      speakWithJarvis(reply);
    }
  };

  const handleTextSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputText.trim() || isProcessing) return;
    const text = inputText;
    setInputText('');
    handleVoiceSubmit(text);
  };

  const quickCommands = [
    'Jarvis, está me ouvindo?',
    'Jarvis, analise essa tela.',
    'Jarvis, resuma essa conversa.',
    'Jarvis, organize meus compromissos.',
    'Jarvis, o que tenho para fazer hoje?',
    'Jarvis, prepare uma resposta.',
  ];

  const currentProfile = VOICE_PROFILES[voiceSettings.persona];

  return (
    <div className="w-full bg-slate-900/60 border border-cyan-500/30 rounded-2xl p-5 backdrop-blur-md shadow-xl space-y-4">
      <div className="flex flex-wrap items-center justify-between pb-3 border-b border-cyan-500/20 gap-3">
        <div className="flex items-center gap-2">
          <Sparkles className="w-4 h-4 text-cyan-400" />
          <h3 className="text-sm font-semibold tracking-wide text-cyan-200 font-mono">
            Voz & Compreensão em Linguagem Natural
          </h3>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {onOpenVoiceSettings && (
            <button
              onClick={onOpenVoiceSettings}
              className="min-h-[40px] flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-mono bg-slate-800 text-slate-300 border border-slate-700 hover:border-cyan-500/40 hover:text-cyan-300 transition-colors cursor-pointer"
              title="Ajustar parâmetros acústicos e vozes"
            >
              <Sliders className="w-3.5 h-3.5 text-cyan-400" />
              <span>Ajustar Voz</span>
            </button>
          )}

          {(playbackState === 'speaking' || playbackState === 'loading') && (
            <button
              onClick={() => voiceEngine.stop()}
              className="min-h-[40px] flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-mono bg-amber-500 text-slate-950 font-bold cursor-pointer"
              title="Interromper reprodução de áudio"
            >
              <Square className="w-3 h-3 fill-current" />
              <span>Interromper</span>
            </button>
          )}

          <button
            onClick={() => {
              if (onToggleAutoSpeak) {
                onToggleAutoSpeak();
              }
              if (voiceSettings.autoSpeak) {
                voiceEngine.stop();
              }
            }}
            className={`min-h-[40px] flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-mono transition-colors cursor-pointer ${
              voiceSettings.autoSpeak
                ? 'bg-cyan-500/10 text-cyan-400 border border-cyan-500/30 hover:bg-cyan-500/20'
                : 'bg-slate-800 text-slate-400 border border-slate-700'
            }`}
            title="Ativar/Desativar respostas faladas automaticamente"
          >
            {voiceSettings.autoSpeak ? (
              <Volume2 className="w-3.5 h-3.5 text-cyan-400" />
            ) : (
              <VolumeX className="w-3.5 h-3.5" />
            )}
            <span>{voiceSettings.autoSpeak ? 'Voz Ativa' : 'Voz Desativada'}</span>
          </button>
        </div>
      </div>

      {/* Live Volume Strip */}
      {onUpdateVoiceSettings && (
        <div className="flex items-center justify-between gap-4 bg-slate-950/70 border border-slate-800 rounded-xl px-4 py-2 text-xs font-mono">
          <span className="text-slate-400">Volume de Saída ({currentProfile.name})</span>
          <div className="flex items-center gap-2">
            <input
              type="range"
              min="0"
              max="1"
              step="0.05"
              value={voiceSettings.volume}
              onChange={(e) => {
                const vol = parseFloat(e.target.value);
                voiceEngine.setLiveVolume(vol);
                onUpdateVoiceSettings({ ...voiceSettings, volume: vol });
              }}
              className="w-28 h-1.5 bg-slate-800 rounded-lg appearance-none cursor-pointer accent-cyan-400"
            />
            <span className="text-cyan-300 font-bold tabular-nums w-9 text-right">
              {Math.round(voiceSettings.volume * 100)}%
            </span>
          </div>
        </div>
      )}

      {/* Modo Bidirecional em Tempo Real (Gemini Live + Ativação "Jarvis") */}
      {liveControl && (
        <LiveConversationBar
          compact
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

      <div className="py-3 flex flex-col items-center">
        <div className="flex items-center gap-1.5 h-6 mb-3">
          {[...Array(11)].map((_, i) => (
            <div
              key={i}
              className={`w-1 rounded-full transition-all duration-150 ${
                isListening || isProcessing || playbackState !== 'idle'
                  ? voiceSettings.persona === 'masculino'
                    ? 'bg-cyan-400 animate-pulse'
                    : 'bg-purple-400 animate-pulse'
                  : 'bg-slate-700 h-2'
              }`}
              style={{
                height:
                  isListening || isProcessing || playbackState !== 'idle'
                    ? `${Math.max(6, Math.sin(i * 0.7 + Date.now() * 0.01) * 22 + 10)}px`
                    : '6px',
                animationDelay: `${i * 70}ms`,
              }}
            />
          ))}
        </div>

        <button
          onClick={toggleListening}
          disabled={isProcessing}
          className={`relative group flex items-center justify-center w-16 h-16 rounded-full transition-all duration-300 cursor-pointer ${
            isListening
              ? voiceSettings.persona === 'masculino'
                ? 'bg-cyan-500 text-slate-950 shadow-lg shadow-cyan-500/50 scale-105'
                : 'bg-purple-500 text-slate-950 shadow-lg shadow-purple-500/50 scale-105'
              : 'bg-slate-800/90 text-cyan-400 border border-cyan-500/40 hover:border-cyan-400 hover:bg-slate-800 hover:shadow-md hover:shadow-cyan-500/20'
          }`}
          title={isListening ? 'Clique para parar escuta' : 'Clique para falar com o JARVIS'}
        >
          {isListening ? (
            <MicOff className="w-7 h-7 animate-pulse text-slate-950" />
          ) : (
            <Mic className="w-7 h-7" />
          )}

          {isListening && (
            <span
              className={`absolute -inset-1 rounded-full border animate-ping opacity-40 pointer-events-none ${
                voiceSettings.persona === 'masculino' ? 'border-cyan-400' : 'border-purple-400'
              }`}
            />
          )}
        </button>

        <span className="text-xs font-mono text-slate-300 mt-2 text-center">
          {isListening
            ? transcript || 'Ouvindo... Diga seu comando em português'
            : isProcessing
            ? 'Processando diretriz...'
            : playbackState === 'loading'
            ? 'Gerando voz Gemini 3.8 Flash TTS...'
            : playbackState === 'speaking'
            ? `JARVIS falando (${currentProfile.name})...`
            : 'Toque para falar ou use os atalhos abaixo'}
        </span>
      </div>

      <div>
        <div className="text-[11px] font-mono text-cyan-400/80 uppercase tracking-wider mb-2">
          Comandos de Voz Rápidos
        </div>
        <div className="flex flex-wrap gap-2">
          {quickCommands.map((cmd, idx) => (
            <button
              key={idx}
              onClick={() => handleVoiceSubmit(cmd)}
              disabled={isProcessing}
              className="min-h-[38px] text-xs text-left px-3 py-1.5 rounded-lg bg-slate-800/80 border border-slate-700/80 text-slate-200 hover:border-cyan-500/50 hover:bg-slate-800 transition-colors cursor-pointer"
            >
              "{cmd}"
            </button>
          ))}
        </div>
      </div>

      <form onSubmit={handleTextSubmit} className="relative flex items-center gap-2">
        <input
          type="text"
          value={inputText}
          onChange={(e) => setInputText(e.target.value)}
          placeholder="Digite um comando para o JARVIS..."
          disabled={isProcessing}
          className="w-full min-h-[44px] bg-slate-950/80 border border-slate-700 rounded-xl px-4 py-2.5 text-sm text-slate-100 placeholder-slate-500 focus:outline-none focus:border-cyan-400 transition-colors font-sans"
        />
        <button
          type="submit"
          disabled={!inputText.trim() || isProcessing}
          className="min-h-[44px] min-w-[44px] flex items-center justify-center bg-cyan-500 text-slate-950 font-bold rounded-xl hover:bg-cyan-400 disabled:opacity-40 disabled:cursor-not-allowed transition-colors cursor-pointer"
          title="Enviar comando"
        >
          <Send className="w-4 h-4" />
        </button>
      </form>

      {!supportedRecognition && (
        <p className="text-[11px] text-amber-400/80 font-mono">
          * Microfone contínuo depende do navegador. Use os comandos rápidos ou campo de texto.
        </p>
      )}
    </div>
  );
};
