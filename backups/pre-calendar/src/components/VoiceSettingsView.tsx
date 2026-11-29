import React, { useState, useEffect, useRef } from 'react';
import {
  Volume2,
  VolumeX,
  Play,
  Square,
  Sparkles,
  Sliders,
  RotateCcw,
  Check,
  Cpu,
  Radio,
  User,
  ShieldCheck,
  AudioWaveform,
  Loader2,
} from 'lucide-react';
import { VoiceSettings, VoicePersona, VOICE_PROFILES, NeuralTtsEngine } from '../types/voice';
import { voiceEngine, VoicePlaybackState } from '../utils/voiceEngine';

interface VoiceSettingsViewProps {
  settings: VoiceSettings;
  onUpdateSettings: (newSettings: VoiceSettings) => void;
}

export const VoiceSettingsView: React.FC<VoiceSettingsViewProps> = ({
  settings,
  onUpdateSettings,
}) => {
  const [playbackState, setPlaybackState] = useState<VoicePlaybackState>(voiceEngine.getPlaybackState());
  const [testCustomText, setTestCustomText] = useState('');
  const [availableVoices, setAvailableVoices] = useState<SpeechSynthesisVoice[]>([]);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const animFrameRef = useRef<number | null>(null);

  useEffect(() => {
    const updateVoices = () => {
      const ptVoices = voiceEngine.getPtBrVoices();
      setAvailableVoices(ptVoices.length > 0 ? ptVoices : voiceEngine.getAvailableVoices());
    };

    updateVoices();
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.onvoiceschanged = updateVoices;
    }
  }, []);

  useEffect(() => {
    const unsubscribe = voiceEngine.onStateChange((st) => {
      setPlaybackState(st);
    });
    return () => {
      unsubscribe();
    };
  }, []);

  const isPlayingTest = playbackState === 'speaking';
  const isLoadingTest = playbackState === 'loading';

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let step = 0;
    const render = () => {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      const bars = 36;
      const barWidth = canvas.width / bars - 2;

      for (let i = 0; i < bars; i++) {
        let height = 4;
        if (isPlayingTest) {
          const wave = Math.sin(i * 0.35 + step * 0.12) * Math.cos(step * 0.08);
          const noise = Math.sin((i + step) * 0.5);
          height = Math.max(4, Math.abs(wave * 45) + Math.abs(noise * 25));
        } else if (isLoadingTest) {
          height = Math.max(4, Math.abs(Math.sin(i * 0.4 + step * 0.1) * 18));
        }

        const x = i * (barWidth + 2);
        const y = (canvas.height - height) / 2;

        const isMale = settings.persona === 'masculino';
        const gradient = ctx.createLinearGradient(0, y, 0, y + height);
        if (isMale) {
          gradient.addColorStop(0, '#22d3ee');
          gradient.addColorStop(1, '#0284c7');
        } else {
          gradient.addColorStop(0, '#f472b6');
          gradient.addColorStop(1, '#a855f7');
        }

        ctx.fillStyle = isPlayingTest || isLoadingTest ? gradient : '#334155';
        ctx.beginPath();
        ctx.roundRect(x, y, barWidth, height, 2);
        ctx.fill();
      }

      step += 1;
      animFrameRef.current = requestAnimationFrame(render);
    };

    render();

    return () => {
      if (animFrameRef.current) {
        cancelAnimationFrame(animFrameRef.current);
      }
    };
  }, [isPlayingTest, isLoadingTest, settings.persona]);

  const activeProfile = VOICE_PROFILES[settings.persona];

  const handleSelectPersona = (persona: VoicePersona) => {
    const profile = VOICE_PROFILES[persona];
    onUpdateSettings({
      ...settings,
      persona,
      pitch: profile.defaultPitch,
      speed: profile.defaultRate,
      volume: profile.defaultVolume,
    });
    voiceEngine.stop();
  };

  const handleTestVoice = () => {
    if (isPlayingTest || isLoadingTest) {
      voiceEngine.stop();
      return;
    }

    const textToSpeak = testCustomText.trim() || activeProfile.sampleText;
    voiceEngine.speak(textToSpeak, settings);
  };

  const handleResetDefaults = () => {
    onUpdateSettings({
      ...settings,
      pitch: activeProfile.defaultPitch,
      speed: activeProfile.defaultRate,
      volume: activeProfile.defaultVolume,
      neuralEngine: 'gemini_3_8_flash_tts',
    });
  };

  return (
    <div className="space-y-6">
      <div className="bg-gradient-to-r from-slate-900/90 via-slate-900/70 to-slate-950 border border-cyan-500/30 rounded-3xl p-6 sm:p-8 backdrop-blur-md shadow-2xl relative overflow-hidden">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6 relative z-10">
          <div className="space-y-2 max-w-2xl">
            <div className="flex items-center gap-2 text-xs font-mono text-cyan-400">
              <AudioWaveform className="w-4 h-4 text-cyan-400" />
              <span>SISTEMA AVANÇADO DE VOZ & GEMINI 3.8 FLASH TTS</span>
            </div>
            <h2 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-100">
              Identidade Vocal Cinematográfica em Português
            </h2>
            <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
              Voz gerada pelo modelo <strong>Gemini 3.8 Flash TTS</strong> no servidor seguro (com chave protegida),
              calibrada para timbre masculino adulto, grave, elegante e com dicção executiva impecável em Português Brasileiro.
            </p>
          </div>

          <div className="shrink-0 flex flex-col items-start md:items-end gap-2">
            <button
              onClick={() => {
                const next = !settings.autoSpeak;
                if (!next) voiceEngine.stop();
                onUpdateSettings({ ...settings, autoSpeak: next });
              }}
              className={`min-h-[44px] flex items-center gap-2.5 px-4 py-2.5 rounded-2xl text-xs font-mono font-medium transition-all cursor-pointer ${
                settings.autoSpeak
                  ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 hover:bg-cyan-500/30 shadow-lg shadow-cyan-500/10'
                  : 'bg-slate-800 text-slate-400 border border-slate-700 hover:text-slate-200'
              }`}
            >
              {settings.autoSpeak ? <Volume2 className="w-4 h-4 text-cyan-400" /> : <VolumeX className="w-4 h-4" />}
              <span>{settings.autoSpeak ? 'Voz do JARVIS: ATIVADA' : 'Voz do JARVIS: DESATIVADA'}</span>
            </button>
            <span className="text-[11px] font-mono text-slate-400">
              {settings.autoSpeak
                ? 'Apenas respostas do assistente são faladas automaticamente'
                : 'Modo silencioso — apenas transcrição por texto'}
            </span>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 space-y-5">
          <div className="text-xs font-mono text-slate-400 uppercase tracking-wider flex items-center justify-between">
            <span>Selecione a Persona Vocal</span>
            <span className="text-cyan-400">Português Brasileiro (PT-BR)</span>
          </div>

          <div
            onClick={() => handleSelectPersona('masculino')}
            className={`p-5 rounded-2xl border transition-all cursor-pointer relative overflow-hidden ${
              settings.persona === 'masculino'
                ? 'bg-gradient-to-br from-cyan-950/40 via-slate-900 to-slate-950 border-cyan-400 shadow-xl shadow-cyan-500/10'
                : 'bg-slate-900/50 border-slate-800 hover:border-slate-700 hover:bg-slate-900/80'
            }`}
          >
            <div className="flex items-start justify-between gap-4">
              <div className="flex items-start gap-3.5">
                <div
                  className={`w-11 h-11 rounded-xl flex items-center justify-center shrink-0 transition-colors ${
                    settings.persona === 'masculino'
                      ? 'bg-cyan-500 text-slate-950 font-bold'
                      : 'bg-slate-800 text-slate-400'
                  }`}
                >
                  <User className="w-5 h-5" />
                </div>
                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-base font-bold text-slate-100">
                      {VOICE_PROFILES.masculino.name}
                    </h3>
                    {settings.persona === 'masculino' && (
                      <span className="text-[11px] font-mono text-cyan-300">· Ativo</span>
                    )}
                  </div>
                  <p className="text-xs text-cyan-400 font-mono mt-0.5">
                    {VOICE_PROFILES.masculino.tagline}
                  </p>
                  <p className="text-xs text-slate-300 mt-2 leading-relaxed">
                    {VOICE_PROFILES.masculino.description}
                  </p>
                </div>
              </div>

              <div
                className={`w-5 h-5 rounded-full border flex items-center justify-center shrink-0 mt-1 ${
                  settings.persona === 'masculino'
                    ? 'border-cyan-400 bg-cyan-500 text-slate-950'
                    : 'border-slate-700'
                }`}
              >
                {settings.persona === 'masculino' && <Check className="w-3.5 h-3.5 stroke-[3]" />}
              </div>
            </div>

            <div className="mt-4 pt-3 border-t border-slate-800/80 flex flex-wrap items-center gap-2 text-[11px] font-mono text-slate-400">
              {VOICE_PROFILES.masculino.toneCharacteristics.map((trait, idx) => (
                <React.Fragment key={idx}>
                  {idx > 0 && <span aria-hidden="true">·</span>}
                  <span>{trait}</span>
                </React.Fragment>
              ))}
            </div>
          </div>

          <div
            onClick={() => handleSelectPersona('feminino')}
            className={`p-5 rounded-2xl border transition-all cursor-pointer relative overflow-hidden ${
              settings.persona === 'feminino'
                ? 'bg-gradient-to-br from-purple-950/40 via-slate-900 to-slate-950 border-purple-400 shadow-xl shadow-purple-500/10'
                : 'bg-slate-900/50 border-slate-800 hover:border-slate-700 hover:bg-slate-900/80'
            }`}
          >
            <div className="flex items-start justify-between gap-4">
              <div className="flex items-start gap-3.5">
                <div
                  className={`w-11 h-11 rounded-xl flex items-center justify-center shrink-0 transition-colors ${
                    settings.persona === 'feminino'
                      ? 'bg-purple-500 text-slate-950 font-bold'
                      : 'bg-slate-800 text-slate-400'
                  }`}
                >
                  <Sparkles className="w-5 h-5" />
                </div>
                <div>
                  <div className="flex items-center gap-2">
                    <h3 className="text-base font-bold text-slate-100">
                      {VOICE_PROFILES.feminino.name}
                    </h3>
                    {settings.persona === 'feminino' && (
                      <span className="text-[11px] font-mono text-purple-300">· Ativa</span>
                    )}
                  </div>
                  <p className="text-xs text-purple-400 font-mono mt-0.5">
                    {VOICE_PROFILES.feminino.tagline}
                  </p>
                  <p className="text-xs text-slate-300 mt-2 leading-relaxed">
                    {VOICE_PROFILES.feminino.description}
                  </p>
                </div>
              </div>

              <div
                className={`w-5 h-5 rounded-full border flex items-center justify-center shrink-0 mt-1 ${
                  settings.persona === 'feminino'
                    ? 'border-purple-400 bg-purple-500 text-slate-950'
                    : 'border-slate-700'
                }`}
              >
                {settings.persona === 'feminino' && <Check className="w-3.5 h-3.5 stroke-[3]" />}
              </div>
            </div>

            <div className="mt-4 pt-3 border-t border-slate-800/80 flex flex-wrap items-center gap-2 text-[11px] font-mono text-slate-400">
              {VOICE_PROFILES.feminino.toneCharacteristics.map((trait, idx) => (
                <React.Fragment key={idx}>
                  {idx > 0 && <span aria-hidden="true">·</span>}
                  <span>{trait}</span>
                </React.Fragment>
              ))}
            </div>
          </div>

          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 space-y-4">
            <div className="flex items-center justify-between">
              <span className="text-xs font-mono text-cyan-300 uppercase font-semibold flex items-center gap-1.5">
                <Radio className="w-3.5 h-3.5" />
                Auditorium de Demonstração Vocal
              </span>
              <span className="text-[11px] font-mono text-slate-400">
                {isLoadingTest
                  ? 'Sintetizando com Gemini 3.8...'
                  : isPlayingTest
                  ? 'Reproduzindo áudio...'
                  : 'Pronto para teste'}
              </span>
            </div>

            <div className="h-16 bg-slate-950/90 rounded-xl border border-slate-800/80 flex items-center justify-center overflow-hidden px-4">
              <canvas
                ref={canvasRef}
                width={480}
                height={60}
                className="w-full h-full"
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-[11px] font-mono text-slate-400">
                Texto de Teste (deixe em branco para usar a frase característica da persona):
              </label>
              <input
                type="text"
                value={testCustomText}
                onChange={(e) => setTestCustomText(e.target.value)}
                placeholder={`Ex: "${activeProfile.sampleText}"`}
                className="w-full min-h-[42px] bg-slate-950 border border-slate-800 rounded-xl px-4 py-2 text-xs text-slate-200 placeholder-slate-600 focus:outline-none focus:border-cyan-400 font-sans"
              />
            </div>

            <div className="flex flex-wrap items-center gap-3">
              <button
                onClick={handleTestVoice}
                className={`min-h-[44px] flex-1 py-2.5 px-4 rounded-xl text-xs font-mono font-bold flex items-center justify-center gap-2 transition-all cursor-pointer ${
                  isPlayingTest || isLoadingTest
                    ? 'bg-amber-500 hover:bg-amber-400 text-slate-950 shadow-lg shadow-amber-500/20'
                    : settings.persona === 'masculino'
                    ? 'bg-cyan-500 hover:bg-cyan-400 text-slate-950 shadow-lg shadow-cyan-500/20'
                    : 'bg-purple-500 hover:bg-purple-400 text-slate-950 shadow-lg shadow-purple-500/20'
                }`}
              >
                {isLoadingTest ? (
                  <>
                    <Loader2 className="w-4 h-4 animate-spin" />
                    <span>Gerando Áudio (Toque para Cancelar)</span>
                  </>
                ) : isPlayingTest ? (
                  <>
                    <Square className="w-3.5 h-3.5 fill-current" />
                    <span>Interromper Reprodução</span>
                  </>
                ) : (
                  <>
                    <Play className="w-3.5 h-3.5 fill-current" />
                    <span>Ouvir Voz de Teste</span>
                  </>
                )}
              </button>

              <button
                onClick={handleResetDefaults}
                className="min-h-[44px] px-3.5 py-2.5 rounded-xl bg-slate-800 text-slate-300 hover:text-slate-100 hover:bg-slate-700 text-xs font-mono flex items-center gap-1.5 transition-colors cursor-pointer"
                title="Restaurar parâmetros recomendados para a persona"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                <span>Padrões</span>
              </button>
            </div>
          </div>
        </div>

        <div className="lg:col-span-5 space-y-5">
          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 space-y-5">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Sliders className="w-4 h-4 text-cyan-400" />
                <h3 className="text-xs font-mono text-cyan-300 uppercase font-semibold">
                  Motor de Síntese & Controle Acústico
                </h3>
              </div>
              <span className="text-[11px] font-mono text-slate-500">Ajuste Dinâmico</span>
            </div>

            {/* Motor selector */}
            <div className="space-y-2">
              <label className="text-xs font-mono text-slate-300 block">
                Motor de Geração Vocal
              </label>
              <select
                value={settings.neuralEngine}
                onChange={(e) =>
                  onUpdateSettings({
                    ...settings,
                    neuralEngine: e.target.value as NeuralTtsEngine,
                  })
                }
                className="w-full min-h-[40px] bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-200 focus:outline-none focus:border-cyan-400 font-sans"
              >
                <option value="gemini_3_8_flash_tts">Gemini 3.8 Flash TTS (Cinematográfico - Servidor Seguro)</option>
                <option value="piper_neural_offline">Piper Neural Offline / Dispositivo Local</option>
              </select>
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between text-xs font-mono">
                <span className="text-slate-300">Velocidade de Fala</span>
                <span className="text-cyan-400 font-bold tabular-nums">{settings.speed.toFixed(2)}x</span>
              </div>
              <input
                type="range"
                min="0.75"
                max="1.4"
                step="0.02"
                value={settings.speed}
                onChange={(e) =>
                  onUpdateSettings({ ...settings, speed: parseFloat(e.target.value) })
                }
                className="w-full h-1.5 bg-slate-800 rounded-lg appearance-none cursor-pointer accent-cyan-400"
              />
              <div className="flex items-center justify-between text-[10px] font-mono text-slate-500">
                <span>0.75x (Pausado)</span>
                <span>1.0x (Moderado)</span>
                <span>1.4x (Rápido)</span>
              </div>
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between text-xs font-mono">
                <span className="text-slate-300">Tom & Gravidade (Fallback Local)</span>
                <span className="text-cyan-400 font-bold tabular-nums">{settings.pitch.toFixed(2)}</span>
              </div>
              <input
                type="range"
                min="0.5"
                max="1.5"
                step="0.02"
                value={settings.pitch}
                onChange={(e) =>
                  onUpdateSettings({ ...settings, pitch: parseFloat(e.target.value) })
                }
                className="w-full h-1.5 bg-slate-800 rounded-lg appearance-none cursor-pointer accent-cyan-400"
              />
              <div className="flex items-center justify-between text-[10px] font-mono text-slate-500">
                <span>0.5 (Barítono Grave)</span>
                <span>1.0 (Neutro)</span>
                <span>1.5 (Agudo)</span>
              </div>
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between text-xs font-mono">
                <span className="text-slate-300">Volume de Saída</span>
                <span className="text-cyan-400 font-bold tabular-nums">{Math.round(settings.volume * 100)}%</span>
              </div>
              <input
                type="range"
                min="0"
                max="1.0"
                step="0.05"
                value={settings.volume}
                onChange={(e) => {
                  const vol = parseFloat(e.target.value);
                  voiceEngine.setLiveVolume(vol);
                  onUpdateSettings({ ...settings, volume: vol });
                }}
                className="w-full h-1.5 bg-slate-800 rounded-lg appearance-none cursor-pointer accent-cyan-400"
              />
              <div className="flex items-center justify-between text-[10px] font-mono text-slate-500">
                <span>0% (Mudo)</span>
                <span>50%</span>
                <span>100% Máximo</span>
              </div>
            </div>

            <div className="space-y-2 pt-2 border-t border-slate-800">
              <label className="text-xs font-mono text-slate-300 block">
                Voz Base de Contingência (Modo Offline)
              </label>
              <select
                value={settings.selectedVoiceUri || ''}
                onChange={(e) =>
                  onUpdateSettings({ ...settings, selectedVoiceUri: e.target.value || undefined })
                }
                className="w-full min-h-[40px] bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-200 focus:outline-none focus:border-cyan-400 font-sans"
              >
                <option value="">Automática (Melhor correspondência PT-BR)</option>
                {availableVoices.map((v, i) => (
                  <option key={i} value={v.voiceURI}>
                    {v.name} ({v.lang})
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 space-y-3">
            <div className="flex items-center gap-2">
              <Cpu className="w-4 h-4 text-emerald-400" />
              <h3 className="text-xs font-mono text-emerald-300 uppercase font-semibold">
                Arquitetura Vocal Segura & Híbrida
              </h3>
            </div>

            <p className="text-xs text-slate-300 leading-relaxed">
              Na interface web e conectada, as falas são sintetizadas pelo <strong>Gemini 3.8 Flash TTS</strong> no servidor sem expor chaves no navegador. No APK Android offline, o motor <strong>Piper TTS / Sherpa-ONNX</strong> garante operação sem internet.
            </p>

            <div className="space-y-2 text-xs font-mono">
              <div className="flex items-center justify-between p-2 rounded-lg bg-slate-950 border border-slate-800">
                <span className="text-slate-400">Modelo Principal:</span>
                <span className="text-cyan-400 font-bold">gemini-3.8-flash-tts</span>
              </div>
              <div className="flex items-center justify-between p-2 rounded-lg bg-slate-950 border border-slate-800">
                <span className="text-slate-400">Voz Executiva (M):</span>
                <span className="text-slate-200">Charon (Barítono PT-BR)</span>
              </div>
              <div className="flex items-center justify-between p-2 rounded-lg bg-slate-950 border border-slate-800">
                <span className="text-slate-400">Fallback Offline Android:</span>
                <span className="text-emerald-400">pt_BR-faber-medium.onnx</span>
              </div>
            </div>

            <div className="flex items-center gap-2 text-[11px] font-mono text-slate-400 pt-1">
              <ShieldCheck className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
              <span>Chave da API protegida no servidor · Reprodução assíncrona</span>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
};
