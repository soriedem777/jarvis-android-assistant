import React from 'react';
import {
  Shield,
  Cpu,
  Battery,
  HardDrive,
  Power,
  AlertOctagon,
  Layers,
  CheckCircle,
  XCircle,
  Clock,
  Sparkles,
} from 'lucide-react';
import { AndroidPermission, DeviceTelemetry, EngineMode } from '../types/jarvis';

interface AndroidControlCenterProps {
  permissions: AndroidPermission[];
  onTogglePermission: (id: string) => void;
  telemetry: DeviceTelemetry;
  onToggleMasterJarvis: () => void;
  onEmergencyStop: () => void;
  onToggleEngineMode: (mode: EngineMode) => void;
}

export const AndroidControlCenter: React.FC<AndroidControlCenterProps> = ({
  permissions,
  onTogglePermission,
  telemetry,
  onToggleMasterJarvis,
  onEmergencyStop,
  onToggleEngineMode,
}) => {
  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-gradient-to-r from-slate-900/90 via-slate-900/60 to-slate-950 border border-cyan-500/30 rounded-3xl p-6 sm:p-8 backdrop-blur-md shadow-2xl">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
          <div className="space-y-2 max-w-2xl">
            <div className="flex items-center gap-2 text-xs font-mono text-cyan-400">
              <Shield className="w-4 h-4 text-cyan-400" />
              <span>CENTRAL DO SISTEMA ANDROID & SUBSISTEMAS</span>
            </div>
            <h2 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-100">
              Segurança, Permissões & Telemetria
            </h2>
            <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
              O JARVIS opera como um serviço em segundo plano nativo no Android. Aqui você controla
              as autorizações de hardware, o consumo de recursos e pode acionar a Parada de Emergência a qualquer momento.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <button
              onClick={onEmergencyStop}
              className="px-4 py-2.5 rounded-2xl bg-rose-600 hover:bg-rose-500 text-white font-mono text-xs font-bold flex items-center gap-2 transition-all shadow-lg shadow-rose-600/30 cursor-pointer"
              title="Interrompe instantaneamente todas as escutas, serviços e tarefas do JARVIS"
            >
              <AlertOctagon className="w-4 h-4" />
              <span>PARADA DE EMERGÊNCIA</span>
            </button>
          </div>
        </div>
      </div>

      {/* Telemetry Strip (4 cards) */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-1">
          <div className="flex items-center justify-between text-slate-400 text-xs font-mono">
            <span>Uso de Bateria</span>
            <Battery className="w-4 h-4 text-emerald-400" />
          </div>
          <div className="text-xl font-bold text-slate-100 font-mono">
            {telemetry.batteryUsageHourly}% <span className="text-xs font-normal text-slate-400">/hora</span>
          </div>
          <div className="text-[10px] text-slate-500 font-mono">Otimizado para vigília contínua</div>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-1">
          <div className="flex items-center justify-between text-slate-400 text-xs font-mono">
            <span>RAM Alocada</span>
            <HardDrive className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="text-xl font-bold text-slate-100 font-mono">
            {telemetry.ramAllocatedMb} <span className="text-xs font-normal text-slate-400">MB</span>
          </div>
          <div className="text-[10px] text-slate-500 font-mono">Gemma Int4 GPU alocado sob demanda</div>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-1">
          <div className="flex items-center justify-between text-slate-400 text-xs font-mono">
            <span>Tempo Ativo</span>
            <Clock className="w-4 h-4 text-amber-400" />
          </div>
          <div className="text-xl font-bold text-slate-100 font-mono">
            {Math.floor(telemetry.backgroundUptimeMinutes / 60)}h {telemetry.backgroundUptimeMinutes % 60}m
          </div>
          <div className="text-[10px] text-slate-500 font-mono">ForegroundService com notificação fixa</div>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-1">
          <div className="flex items-center justify-between text-slate-400 text-xs font-mono">
            <span>Latência On-Device</span>
            <Cpu className="w-4 h-4 text-cyan-400" />
          </div>
          <div className="text-xl font-bold text-slate-100 font-mono">
            {telemetry.localInferenceSpeedMs} <span className="text-xs font-normal text-slate-400">ms</span>
          </div>
          <div className="text-[10px] text-slate-500 font-mono">MediaPipe GenAI NPU/GPU</div>
        </div>
      </div>

      {/* Engine Mode Selector */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Cpu className="w-4 h-4 text-cyan-400" />
            <h3 className="text-xs font-mono text-cyan-300 uppercase font-semibold">
              Estratégia de Execução da Inteligência Artificial
            </h3>
          </div>
          <span className="text-[10px] font-mono text-slate-500">Arquitetura Local-First</span>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 pt-1">
          <button
            onClick={() => onToggleEngineMode('local')}
            className={`p-3 rounded-xl border text-left transition-all cursor-pointer ${
              telemetry.engineMode === 'local'
                ? 'bg-cyan-950/60 border-cyan-400 shadow-md shadow-cyan-500/10'
                : 'bg-slate-950 border-slate-800 hover:border-slate-700'
            }`}
          >
            <div className="text-xs font-bold text-slate-100 flex items-center justify-between">
              <span>Gemma 2B Local</span>
              {telemetry.engineMode === 'local' && (
                <span className="text-[10px] font-mono text-cyan-400">Ativo</span>
              )}
            </div>
            <p className="text-[11px] text-slate-400 mt-1">
              100% on-device no smartphone via MediaPipe. Zero envio de dados para servidores.
            </p>
          </button>

          <button
            onClick={() => onToggleEngineMode('hybrid')}
            className={`p-3 rounded-xl border text-left transition-all cursor-pointer ${
              telemetry.engineMode === 'hybrid'
                ? 'bg-cyan-950/60 border-cyan-400 shadow-md shadow-cyan-500/10'
                : 'bg-slate-950 border-slate-800 hover:border-slate-700'
            }`}
          >
            <div className="text-xs font-bold text-slate-100 flex items-center justify-between">
              <span>Híbrido Autônomo</span>
              {telemetry.engineMode === 'hybrid' && (
                <span className="text-[10px] font-mono text-cyan-400">Recomendado</span>
              )}
            </div>
            <p className="text-[11px] text-slate-400 mt-1">
              Prioriza Gemma local; recorre a modelos estendidos apenas quando expressamente solicitado.
            </p>
          </button>

          <button
            onClick={() => onToggleEngineMode('cloud')}
            className={`p-3 rounded-xl border text-left transition-all cursor-pointer ${
              telemetry.engineMode === 'cloud'
                ? 'bg-cyan-950/60 border-cyan-400 shadow-md shadow-cyan-500/10'
                : 'bg-slate-950 border-slate-800 hover:border-slate-700'
            }`}
          >
            <div className="text-xs font-bold text-slate-100 flex items-center justify-between">
              <span>Gemini 2.5 Flash</span>
              {telemetry.engineMode === 'cloud' && (
                <span className="text-[10px] font-mono text-cyan-400">Ativo</span>
              )}
            </div>
            <p className="text-[11px] text-slate-400 mt-1">
              Raciocínio estendido multimodal na nuvem para pesquisas complexas quando conectado.
            </p>
          </button>
        </div>
      </div>

      {/* Permissions List */}
      <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 space-y-4">
        <div className="flex items-center justify-between pb-3 border-b border-slate-800">
          <div className="flex items-center gap-2">
            <Layers className="w-4 h-4 text-cyan-400" />
            <h3 className="text-xs font-mono text-cyan-300 uppercase font-semibold">
              Permissões do Android Concedidas ao JARVIS
            </h3>
          </div>
          <span className="text-[10px] font-mono text-slate-500">
            {permissions.filter((p) => p.granted).length} de {permissions.length} concedidas
          </span>
        </div>

        <div className="space-y-3">
          {permissions.map((perm) => (
            <div
              key={perm.id}
              className="p-4 rounded-xl bg-slate-950/80 border border-slate-800 flex flex-col sm:flex-row sm:items-center justify-between gap-4 transition-colors"
            >
              <div className="space-y-1">
                <div className="flex items-center gap-2">
                  <h4 className="text-xs font-bold text-slate-200">{perm.name}</h4>
                  {perm.isSpecialAccess && (
                    <span className="text-[9px] font-mono px-1.5 py-0.5 rounded bg-amber-950/40 text-amber-300 border border-amber-500/30">
                      Acesso Especial Android
                    </span>
                  )}
                </div>
                <p className="text-[11px] text-slate-400 leading-relaxed">{perm.description}</p>
                <div className="text-[10px] font-mono text-slate-500">
                  {perm.androidName}
                </div>
              </div>

              <div className="shrink-0">
                <button
                  onClick={() => onTogglePermission(perm.id)}
                  className={`px-3.5 py-1.5 rounded-xl text-xs font-mono font-bold flex items-center gap-1.5 transition-all cursor-pointer ${
                    perm.granted
                      ? 'bg-emerald-950/50 text-emerald-300 border border-emerald-500/40 hover:bg-emerald-900/50'
                      : 'bg-slate-800 text-slate-400 border border-slate-700 hover:text-slate-200'
                  }`}
                >
                  {perm.granted ? (
                    <>
                      <CheckCircle className="w-3.5 h-3.5 text-emerald-400" />
                      <span>Concedida</span>
                    </>
                  ) : (
                    <>
                      <XCircle className="w-3.5 h-3.5 text-slate-500" />
                      <span>Revogada</span>
                    </>
                  )}
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
