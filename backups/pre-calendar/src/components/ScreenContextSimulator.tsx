import React, { useState } from 'react';
import {
  Scan,
  Smartphone,
  ShieldCheck,
  Eye,
  CheckCircle,
  Sparkles,
  ArrowRight,
} from 'lucide-react';
import { ScreenContextData, AuthorizationCard, EngineMode } from '../types/jarvis';

interface ScreenContextSimulatorProps {
  onSuggestAction: (card: AuthorizationCard) => void;
  onScreenScanned: (data: ScreenContextData) => void;
  isScanning: boolean;
  engineMode: EngineMode;
}

const PRESET_SCREENS: ScreenContextData[] = [
  {
    appName: 'WhatsApp Messenger',
    packageName: 'com.whatsapp',
    hasSensitiveFields: false,
    visibleText:
      'Conversa com Carlos Mendes:\n[14:10] Carlos: "Oi! Você conseguiu revisar a proposta comercial Stark Tech? O cliente está pedindo retorno até as 10h de amanhã para liberar o orçamento."',
    suggestedAction: {
      title: 'Sugerir Resposta Rápida no WhatsApp',
      description: 'Responder a Carlos Mendes confirmando a validação da proposta comercial.',
      proposedDraft:
        'Olá Carlos! Revisei a proposta e os termos técnicos estão aprovados. Pode prosseguir com o envio.',
    },
  },
  {
    appName: 'Google Agenda',
    packageName: 'com.google.android.calendar',
    hasSensitiveFields: false,
    visibleText:
      'Quarta-feira, 05 de Novembro:\n09:00 - 11:30: Reunião de Arquitetura\n12:00 - 13:00: Almoço\n16:00 - 17:00: Alinhamento de Metas\n* Espaço vago identificado entre 14:00 e 15:30 *',
    suggestedAction: {
      title: 'Otimização de Horário na Agenda',
      description: 'Sugerir encaixe da sessão de desenvolvimento no bloco livre das 14h às 15h30.',
      proposedDraft:
        'Agendar "Bloco de Foco JARVIS" das 14:00 às 15:30 e ativar modo não perturbe.',
    },
  },
  {
    appName: 'Gmail',
    packageName: 'com.google.android.gm',
    hasSensitiveFields: false,
    visibleText:
      'De: Suporte Stark Cloud <noreply@stark.cloud>\nAssunto: Fatura Mensal de Serviços Disponível\n"Sua fatura de R$ 142,50 com vencimento em 10/11 foi emitida. Clique para visualizar o código de barras."',
    suggestedAction: {
      title: 'Criar Lembrete de Pagamento de Fatura',
      description: 'Criar lembrete seguro para a fatura de R$ 142,50 antes do vencimento.',
      proposedDraft:
        'Lembrete: Pagar fatura Stark Cloud de R$ 142,50 até 09/11 às 09:00.',
    },
  },
];

export const ScreenContextSimulator: React.FC<ScreenContextSimulatorProps> = ({
  onSuggestAction,
  onScreenScanned,
  isScanning,
}) => {
  const [selectedScreen, setSelectedScreen] = useState<ScreenContextData>(PRESET_SCREENS[0]);
  const [analyzed, setAnalyzed] = useState(false);

  const handleScan = () => {
    setAnalyzed(true);
    onScreenScanned(selectedScreen);
  };

  const handleSendToAuthorizations = () => {
    if (!selectedScreen.suggestedAction) return;

    const newCard: AuthorizationCard = {
      id: 'auth-screen-' + Date.now(),
      title: selectedScreen.suggestedAction.title,
      description: selectedScreen.suggestedAction.description,
      reason: `Contexto detectado na tela ativa do ${selectedScreen.appName}.`,
      targetApp: selectedScreen.appName,
      usedData: selectedScreen.visibleText.substring(0, 120) + '...',
      proposedAction: selectedScreen.suggestedAction.proposedDraft,
      isSensitive: false,
      isFinancial: false,
      status: 'pending',
      timestamp: new Date().toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }),
    };

    onSuggestAction(newCard);
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-gradient-to-r from-slate-900/90 via-slate-900/60 to-slate-950 border border-cyan-500/30 rounded-3xl p-6 sm:p-8 backdrop-blur-md shadow-2xl">
        <div className="space-y-2 max-w-2xl">
          <div className="flex items-center gap-2 text-xs font-mono text-cyan-400">
            <Scan className="w-4 h-4 text-cyan-400" />
            <span>PERCEPÇÃO CONTEXTUAL & LEITURA DE TELA ANDROID</span>
          </div>
          <h2 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-100">
            Compreensão Não-Invasiva de Contexto
          </h2>
          <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
            No smartphone Android, o JARVIS utiliza o <code>AccessibilityService</code> para
            interpretar mensagens, tarefas e alertas na tela em tempo real, gerando propostas inteligentes
            sem violar sua privacidade.
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Screen Selector & Mobile Frame Simulator (7 cols) */}
        <div className="lg:col-span-7 space-y-4">
          <div className="flex items-center justify-between text-xs font-mono text-slate-400">
            <span className="uppercase">Simulador de Telas do Smartphone</span>
            <span>Escolha o app ativo</span>
          </div>

          {/* Preset Buttons */}
          <div className="flex flex-wrap gap-2">
            {PRESET_SCREENS.map((screen, idx) => (
              <button
                key={idx}
                onClick={() => {
                  setSelectedScreen(screen);
                  setAnalyzed(false);
                }}
                className={`px-3 py-1.5 rounded-xl text-xs font-mono transition-all cursor-pointer ${
                  selectedScreen.appName === screen.appName
                    ? 'bg-cyan-500 text-slate-950 font-bold shadow-md shadow-cyan-500/20'
                    : 'bg-slate-900/70 text-slate-300 border border-slate-800 hover:border-slate-700'
                }`}
              >
                {screen.appName}
              </button>
            ))}
          </div>

          {/* Smartphone Screen Viewport Frame */}
          <div className="bg-slate-950 border-2 border-slate-800 rounded-3xl p-4 sm:p-6 shadow-2xl relative">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800 text-xs font-mono text-slate-400">
              <div className="flex items-center gap-2">
                <Smartphone className="w-4 h-4 text-cyan-400" />
                <span className="text-slate-200 font-semibold">{selectedScreen.appName}</span>
              </div>
              <span className="text-[10px] text-slate-500">{selectedScreen.packageName}</span>
            </div>

            <div className="py-5 font-sans text-xs sm:text-sm text-slate-200 whitespace-pre-wrap leading-relaxed min-h-[140px] bg-slate-900/40 rounded-xl p-4 mt-3 border border-slate-800/80">
              {selectedScreen.visibleText}
            </div>

            <div className="pt-4 flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-1.5 text-[11px] font-mono text-emerald-400">
                <ShieldCheck className="w-3.5 h-3.5" />
                <span>Nenhum campo de senha ou dado bancário detectado</span>
              </div>

              <button
                onClick={handleScan}
                disabled={isScanning}
                className="px-4 py-2 rounded-xl text-xs font-mono bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-bold flex items-center gap-2 transition-all cursor-pointer shadow-md shadow-cyan-500/20"
              >
                <Eye className="w-3.5 h-3.5" />
                <span>{analyzed ? 'Re-analisar Tela' : 'Examinar Tela com JARVIS'}</span>
              </button>
            </div>
          </div>
        </div>

        {/* AI Insight & Action Trigger (5 cols) */}
        <div className="lg:col-span-5 space-y-4">
          <div className="flex items-center justify-between text-xs font-mono text-slate-400">
            <span className="uppercase flex items-center gap-1.5">
              <Sparkles className="w-3.5 h-3.5 text-cyan-400" />
              Percepção Gerada
            </span>
            <span>{analyzed ? 'Pronto' : 'Aguardando exame'}</span>
          </div>

          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 space-y-4">
            {!analyzed ? (
              <div className="py-12 text-center space-y-2">
                <Scan className="w-8 h-8 text-slate-600 mx-auto animate-pulse" />
                <p className="text-xs text-slate-400 font-mono">
                  Toque em "Examinar Tela" para que o JARVIS analise o contexto e gere uma sugestão.
                </p>
              </div>
            ) : (
              <>
                <div className="p-3 rounded-xl bg-cyan-950/40 border border-cyan-500/30 text-xs space-y-1">
                  <span className="text-[10px] font-mono text-cyan-400 font-bold uppercase block">
                    {selectedScreen.suggestedAction?.title}
                  </span>
                  <p className="text-slate-300">
                    {selectedScreen.suggestedAction?.description}
                  </p>
                </div>

                <div className="p-3 rounded-xl bg-slate-950 border border-slate-800 text-xs space-y-1">
                  <span className="text-[10px] font-mono text-slate-400 block">
                    MINUTA DA PROPOSTA:
                  </span>
                  <p className="text-cyan-200 font-medium">
                    "{selectedScreen.suggestedAction?.proposedDraft}"
                  </p>
                </div>

                <div className="pt-2">
                  <button
                    onClick={handleSendToAuthorizations}
                    className="w-full py-2.5 px-4 rounded-xl text-xs font-mono bg-amber-400 hover:bg-amber-300 text-slate-950 font-bold flex items-center justify-center gap-2 transition-all cursor-pointer shadow-lg shadow-amber-400/20"
                  >
                    <span>Enviar para Central de Autorizações</span>
                    <ArrowRight className="w-3.5 h-3.5" />
                  </button>
                  <p className="text-[10px] font-mono text-slate-500 text-center mt-2">
                    A ação só será enviada para o aplicativo mediante sua confirmação.
                  </p>
                </div>
              </>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
