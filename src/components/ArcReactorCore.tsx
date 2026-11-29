import React from 'react';
import { EngineMode } from '../types/jarvis';
import { AnimationIntensity } from '../types/system';

interface ArcReactorCoreProps {
  status: 'idle' | 'awaiting_wake' | 'listening' | 'thinking' | 'speaking' | 'disabled';
  engineMode: EngineMode;
  onClick: () => void;
  size?: number;
  animationIntensity?: AnimationIntensity;
  isLoadingAudio?: boolean;
}

export const ArcReactorCore: React.FC<ArcReactorCoreProps> = ({
  status,
  engineMode,
  onClick,
  size = 240,
  animationIntensity = 'normal',
  isLoadingAudio = false,
}) => {
  const effectiveStatus = isLoadingAudio && (status === 'idle' || status === 'awaiting_wake') ? 'thinking' : status;

  const getStatusMeta = () => {
    switch (effectiveStatus) {
      case 'disabled':
        return {
          label: 'OFFLINE',
          sublabel: 'SISTEMA EM ESPERA',
          primary: '#64748b',
          glow: 'rgba(100, 116, 139, 0.15)',
          border: '#475569',
        };
      case 'awaiting_wake':
        return {
          label: 'AGUARDANDO',
          sublabel: 'AGUARDANDO ATIVAÇÃO ("JARVIS")',
          primary: '#38bdf8',
          glow: 'rgba(56, 189, 248, 0.42)',
          border: '#7dd3fc',
        };
      case 'listening':
        return {
          label: 'OUVINDO',
          sublabel: 'CAPTAÇÃO DE VOZ ATIVA',
          primary: '#22d3ee',
          glow: 'rgba(34, 211, 238, 0.58)',
          border: '#67e8f9',
        };
      case 'thinking':
        return {
          label: 'PROCESSANDO',
          sublabel: isLoadingAudio ? 'SÍNTESE VOCAL GEMINI' : 'PROCESSAMENTO NEURAL',
          primary: '#60a5fa',
          glow: 'rgba(96, 165, 250, 0.58)',
          border: '#93c5fd',
        };
      case 'speaking':
        return {
          label: 'FALANDO',
          sublabel: 'EMISSÃO VOCAL ATIVA',
          primary: '#00d2ff',
          glow: 'rgba(0, 210, 255, 0.74)',
          border: '#a5f3fc',
        };
      default:
        return {
          label: 'STANDBY',
          sublabel: engineMode === 'local' ? 'GEMMA LOCAL PRONTO' : 'PRONTO PARA COMANDOS',
          primary: '#0ea5e9',
          glow: 'rgba(14, 165, 233, 0.35)',
          border: '#38bdf8',
        };
    }
  };

  const meta = getStatusMeta();
  const isReduced = animationIntensity === 'reduzida';
  const speedMultiplier =
    animationIntensity === 'suave'
      ? 1.5
      : animationIntensity === 'intensa'
      ? 0.65
      : 1;

  const outerSpinDuration =
    effectiveStatus === 'thinking'
      ? `${2.5 * speedMultiplier}s`
      : effectiveStatus === 'listening'
      ? `${5 * speedMultiplier}s`
      : `${16 * speedMultiplier}s`;

  const innerSpinDuration =
    effectiveStatus === 'thinking'
      ? `${1.8 * speedMultiplier}s`
      : `${10 * speedMultiplier}s`;

  return (
    <div className="flex flex-col items-center gap-3 select-none">
      <button
        type="button"
        onClick={onClick}
        style={{ width: size, height: size }}
        aria-label={`Núcleo Central JARVIS - Estado ${meta.label}`}
        className="relative flex items-center justify-center rounded-full bg-[#040812] p-3 transition-transform duration-300 hover:scale-[1.03] active:scale-[0.97] cursor-pointer focus:outline-none focus-visible:ring-2 focus-visible:ring-cyan-400"
      >
        {/* Outer Halo Light */}
        <div
          className="absolute inset-0 rounded-full blur-2xl transition-all duration-500 pointer-events-none"
          style={{
            backgroundColor: meta.glow,
            opacity:
              effectiveStatus === 'disabled'
                ? 0.2
                : animationIntensity === 'intensa'
                ? 0.9
                : animationIntensity === 'suave'
                ? 0.45
                : 0.65,
          }}
        />

        {/* Listening / Speaking Reactive Ripple Rings */}
        {!isReduced && (effectiveStatus === 'listening' || effectiveStatus === 'speaking') && (
          <>
            <span
              className="absolute -inset-2 rounded-full border border-cyan-400/40 animate-ping pointer-events-none"
              style={{ animationDuration: `${1.8 * speedMultiplier}s` }}
            />
            <span
              className="absolute -inset-5 rounded-full border border-sky-400/20 animate-pulse pointer-events-none"
              style={{ animationDuration: `${1.2 * speedMultiplier}s` }}
            />
          </>
        )}

        {/* Outer Rotating Telemetry Ring */}
        <div
          className="relative w-full h-full rounded-full border border-cyan-500/40 flex items-center justify-center"
          style={{
            borderColor: meta.border,
            boxShadow: `inset 0 0 24px ${meta.glow}`,
          }}
        >
          {/* Rotating Arc Segments */}
          <div
            className="absolute inset-1 rounded-full pointer-events-none"
            style={{
              animation:
                isReduced || effectiveStatus === 'disabled'
                  ? 'none'
                  : `spin ${outerSpinDuration} linear infinite`,
            }}
          >
            {[...Array(16)].map((_, i) => (
              <div
                key={i}
                className="absolute left-1/2 top-0 w-1 h-2.5 -translate-x-1/2 rounded-full"
                style={{
                  backgroundColor: i % 4 === 0 ? meta.border : meta.primary,
                  transformOrigin: `center ${(size - 32) / 2}px`,
                  transform: `rotate(${i * 22.5}deg)`,
                  opacity: effectiveStatus === 'disabled' ? 0.25 : i % 2 === 0 ? 0.9 : 0.4,
                }}
              />
            ))}
          </div>

          {/* Counter-Rotating Inner Geometric Ring */}
          <div
            className="w-[76%] h-[76%] rounded-full border border-dashed flex items-center justify-center"
            style={{
              borderColor: meta.primary,
              animation:
                isReduced || effectiveStatus === 'disabled'
                  ? 'none'
                  : `spin ${innerSpinDuration} linear infinite reverse`,
            }}
          />

          {/* Central Holographic Core */}
          <div
            className={`absolute w-[56%] h-[56%] rounded-full flex flex-col items-center justify-center transition-all duration-300 border ${
              !isReduced && effectiveStatus === 'idle' ? 'animate-pulse' : ''
            }`}
            style={{
              borderColor: meta.border,
              background: `radial-gradient(circle, ${meta.primary}44 0%, #030712 78%)`,
              boxShadow: `0 0 30px ${meta.glow}, inset 0 0 18px ${meta.glow}`,
              transform:
                effectiveStatus === 'speaking'
                  ? 'scale(1.06)'
                  : effectiveStatus === 'listening'
                  ? 'scale(1.03)'
                  : 'scale(1)',
            }}
          >
            <div className="w-7 h-7 rounded-full bg-cyan-100/90 flex items-center justify-center shadow-lg">
              <div
                className="w-3 h-3 rounded-full transition-transform duration-200"
                style={{
                  backgroundColor: meta.primary,
                  transform:
                    effectiveStatus === 'speaking' || effectiveStatus === 'listening'
                      ? 'scale(1.35)'
                      : 'scale(1)',
                }}
              />
            </div>

            <span className="text-[11px] font-mono tracking-[0.2em] text-white font-bold mt-2 uppercase tabular-nums">
              {meta.label}
            </span>
          </div>
        </div>
      </button>

      <div className="text-center space-y-0.5">
        <div className="text-[11px] font-mono text-cyan-300 tracking-wider uppercase">
          {meta.sublabel}
        </div>
        <div className="text-[11px] text-slate-400">
          Toque no núcleo para iniciar ou encerrar comando de voz
        </div>
      </div>
    </div>
  );
};
