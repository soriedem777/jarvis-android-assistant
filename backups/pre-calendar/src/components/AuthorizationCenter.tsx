import React, { useState } from 'react';
import {
  ShieldCheck,
  Check,
  X,
  Edit3,
  Clock,
  AlertTriangle,
  History,
  Info,
} from 'lucide-react';
import { AuthorizationCard, ActionLog } from '../types/jarvis';

interface AuthorizationCenterProps {
  cards: AuthorizationCard[];
  onAuthorize: (id: string, updatedAction?: string) => void;
  onReject: (id: string) => void;
  historyLogs: ActionLog[];
}

export const AuthorizationCenter: React.FC<AuthorizationCenterProps> = ({
  cards,
  onAuthorize,
  onReject,
  historyLogs,
}) => {
  const [editingCardId, setEditingCardId] = useState<string | null>(null);
  const [editText, setEditText] = useState('');

  const pendingCards = cards.filter((c) => c.status === 'pending');

  const startEdit = (card: AuthorizationCard) => {
    setEditingCardId(card.id);
    setEditText(card.proposedAction);
  };

  const saveEdit = (cardId: string) => {
    onAuthorize(cardId, editText);
    setEditingCardId(null);
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-gradient-to-r from-slate-900/90 via-slate-900/60 to-slate-950 border border-cyan-500/30 rounded-3xl p-6 sm:p-8 backdrop-blur-md shadow-2xl">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
          <div className="space-y-2 max-w-2xl">
            <div className="flex items-center gap-2 text-xs font-mono text-cyan-400">
              <ShieldCheck className="w-4 h-4 text-cyan-400" />
              <span>SISTEMA DE AUTORIZAÇÃO DE AÇÕES & SEGURANÇA</span>
            </div>
            <h2 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-100">
              Consentimento Transparente & Individual
            </h2>
            <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
              Nenhuma ação externa (envio de mensagens, exclusão de dados, alterações na agenda ou
              transações) é realizada pelo JARVIS sem sua confirmação expressa e individualizada.
            </p>
          </div>

          <div className="flex items-center gap-3">
            <div className="px-4 py-2.5 rounded-2xl bg-slate-950 border border-slate-800 text-xs font-mono">
              <span className="text-slate-400">Pendentes: </span>
              <span className="text-amber-400 font-bold text-sm">{pendingCards.length}</span>
            </div>
            <div className="px-4 py-2.5 rounded-2xl bg-slate-950 border border-slate-800 text-xs font-mono">
              <span className="text-slate-400">Auditados: </span>
              <span className="text-emerald-400 font-bold text-sm">{historyLogs.length}</span>
            </div>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Pending Action Cards (7 cols) */}
        <div className="lg:col-span-7 space-y-4">
          <div className="flex items-center justify-between text-xs font-mono text-slate-400">
            <span className="uppercase">Ações Aguardando Confirmação</span>
            <span>{pendingCards.length} para análise</span>
          </div>

          {pendingCards.length === 0 ? (
            <div className="bg-slate-900/40 border border-slate-800 rounded-2xl p-8 text-center space-y-2">
              <Check className="w-8 h-8 text-emerald-400 mx-auto" />
              <h3 className="text-sm font-semibold text-slate-200">
                Nenhuma ação pendente no momento
              </h3>
              <p className="text-xs text-slate-400 max-w-sm mx-auto">
                O JARVIS está em vigília passiva. Quando houver sugestões contextuais relevantes,
                elas aparecerão aqui para sua validação.
              </p>
            </div>
          ) : (
            pendingCards.map((card) => (
              <div
                key={card.id}
                className="bg-slate-900/70 border border-slate-800 hover:border-cyan-500/40 rounded-2xl p-5 space-y-4 transition-all shadow-lg"
              >
                <div className="flex items-start justify-between gap-4">
                  <div>
                    <h3 className="text-sm font-bold text-slate-100">{card.title}</h3>
                    <p className="text-xs text-cyan-400 font-mono mt-0.5">
                      Aplicativo Alvo: {card.targetApp}
                    </p>
                  </div>
                  <div className="flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-amber-950/40 border border-amber-500/30 text-amber-300 text-[10px] font-mono shrink-0">
                    <Clock className="w-3 h-3" />
                    <span>{card.timestamp}</span>
                  </div>
                </div>

                <div className="space-y-2 text-xs">
                  <div className="p-3 rounded-xl bg-slate-950 border border-slate-800/80">
                    <span className="text-[10px] font-mono text-slate-500 block mb-1">
                      MOTIVO DA SUGESTÃO:
                    </span>
                    <p className="text-slate-300 leading-relaxed">{card.reason}</p>
                  </div>

                  <div className="p-3 rounded-xl bg-slate-950 border border-slate-800/80">
                    <span className="text-[10px] font-mono text-slate-500 block mb-1">
                      DADOS UTILIZADOS:
                    </span>
                    <p className="text-slate-400 font-mono text-[11px]">{card.usedData}</p>
                  </div>

                  {editingCardId === card.id ? (
                    <div className="space-y-2">
                      <label className="text-[10px] font-mono text-cyan-400 block">
                        EDITAR AÇÃO ANTES DE EXECUTAR:
                      </label>
                      <textarea
                        value={editText}
                        onChange={(e) => setEditText(e.target.value)}
                        rows={3}
                        className="w-full bg-slate-950 border border-cyan-400 rounded-xl p-3 text-xs text-slate-100 focus:outline-none"
                      />
                      <div className="flex justify-end gap-2">
                        <button
                          onClick={() => setEditingCardId(null)}
                          className="px-3 py-1.5 rounded-lg text-xs font-mono bg-slate-800 text-slate-400"
                        >
                          Cancelar
                        </button>
                        <button
                          onClick={() => saveEdit(card.id)}
                          className="px-3 py-1.5 rounded-lg text-xs font-mono bg-cyan-500 text-slate-950 font-bold"
                        >
                          Salvar & Executar
                        </button>
                      </div>
                    </div>
                  ) : (
                    <div className="p-3 rounded-xl bg-cyan-950/30 border border-cyan-500/30">
                      <span className="text-[10px] font-mono text-cyan-400 block mb-1">
                        AÇÃO PROPOSTA PELO JARVIS:
                      </span>
                      <p className="text-cyan-100 font-medium">{card.proposedAction}</p>
                    </div>
                  )}
                </div>

                {editingCardId !== card.id && (
                  <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-800">
                    <button
                      onClick={() => startEdit(card)}
                      className="px-3 py-1.5 rounded-xl text-xs font-mono bg-slate-800 text-slate-300 hover:text-cyan-300 flex items-center gap-1.5 transition-colors cursor-pointer"
                    >
                      <Edit3 className="w-3.5 h-3.5" />
                      <span>Editar Detalhes</span>
                    </button>

                    <div className="flex items-center gap-2">
                      <button
                        onClick={() => onReject(card.id)}
                        className="px-3.5 py-1.5 rounded-xl text-xs font-mono bg-slate-800 hover:bg-rose-950/50 text-slate-300 hover:text-rose-400 border border-slate-700 hover:border-rose-500/40 flex items-center gap-1.5 transition-colors cursor-pointer"
                      >
                        <X className="w-3.5 h-3.5" />
                        <span>Recusar</span>
                      </button>

                      <button
                        onClick={() => onAuthorize(card.id)}
                        className="px-4 py-1.5 rounded-xl text-xs font-mono bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-bold flex items-center gap-1.5 transition-colors shadow-md shadow-cyan-500/20 cursor-pointer"
                      >
                        <Check className="w-3.5 h-3.5 stroke-[3]" />
                        <span>Autorizar Agora</span>
                      </button>
                    </div>
                  </div>
                )}
              </div>
            ))
          )}
        </div>

        {/* Audit Log Stream (5 cols) */}
        <div className="lg:col-span-5 space-y-4">
          <div className="flex items-center justify-between text-xs font-mono text-slate-400">
            <span className="uppercase flex items-center gap-1.5">
              <History className="w-3.5 h-3.5 text-cyan-400" />
              Histórico & Auditoria
            </span>
            <span>{historyLogs.length} eventos</span>
          </div>

          <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-5 space-y-3 max-h-[600px] overflow-y-auto">
            {historyLogs.length === 0 ? (
              <p className="text-xs font-mono text-slate-500 text-center py-8">
                Nenhuma ação autorizada ou recusada nesta sessão.
              </p>
            ) : (
              historyLogs.map((log) => (
                <div
                  key={log.id}
                  className="p-3 rounded-xl bg-slate-950/80 border border-slate-800/80 text-xs space-y-1"
                >
                  <div className="flex items-center justify-between text-[10px] font-mono">
                    <span
                      className={`font-bold ${
                        log.status === 'executed'
                          ? 'text-emerald-400'
                          : log.status === 'declined'
                          ? 'text-rose-400'
                          : 'text-amber-400'
                      }`}
                    >
                      {log.status === 'executed'
                        ? 'AUTORIZADO'
                        : log.status === 'declined'
                        ? 'RECUSADO'
                        : 'BLOQUEADO'}
                    </span>
                    <span className="text-slate-500">{log.timestamp}</span>
                  </div>
                  <h4 className="font-semibold text-slate-200">{log.action}</h4>
                  <p className="text-[11px] text-slate-400">{log.details}</p>
                </div>
              ))
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
