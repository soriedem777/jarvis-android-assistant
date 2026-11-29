import React, { useEffect, useState } from 'react';
import {
  BellRing,
  CheckCircle2,
  ClipboardList,
  Lock,
  RefreshCw,
  Settings,
  ShieldCheck,
  Sliders,
  XCircle,
} from 'lucide-react';
import {
  ArchitectureOverviewSnapshot,
  ModularIntegrationId,
  ModularOperation,
} from '../types/architecture';
import {
  createNotificationBlueprint,
  decideArchitectureConfirmation,
  fetchArchitectureOverview,
  submitArchitectureTask,
  updateIntegrationSetting,
  updateNotificationBlueprintStatus,
} from '../services/architectureClient';

const OPERATION_LABELS: Record<ModularOperation, string> = {
  read: 'Leitura',
  create: 'Criação',
  edit: 'Edição',
  send: 'Envio',
};

export const IntegrationsConfigCenter: React.FC = () => {
  const [snapshot, setSnapshot] = useState<ArchitectureOverviewSnapshot | null>(null);
  const [loading, setLoading] = useState(true);
  const [notice, setNotice] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [reminderTitle, setReminderTitle] = useState('');
  const [reminderMessage, setReminderMessage] = useState('');
  const [reminderChannel, setReminderChannel] = useState<'reminders' | 'alerts'>('reminders');

  const loadOverview = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchArchitectureOverview();
      setSnapshot(data);
    } catch (err: any) {
      setError(err?.message || 'Erro ao carregar Central de Integrações.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadOverview();
  }, []);

  const handleTogglePermission = async (
    integrationId: ModularIntegrationId,
    operation: ModularOperation,
    nextValue: boolean
  ) => {
    setNotice(null);
    setError(null);
    try {
      const result = await updateIntegrationSetting(integrationId, {
        operations: { [operation]: nextValue },
      });
      if (result.rejectedChanges.length > 0) {
        setNotice(result.rejectedChanges.join(' '));
      }
      await loadOverview();
    } catch (err: any) {
      setError(err?.message || 'Não foi possível alterar a permissão.');
    }
  };

  const handleToggleIntegrationEnabled = async (
    integrationId: ModularIntegrationId,
    nextEnabled: boolean
  ) => {
    setNotice(null);
    setError(null);
    try {
      const result = await updateIntegrationSetting(integrationId, { enabled: nextEnabled });
      if (result.rejectedChanges.length > 0) {
        setNotice(result.rejectedChanges.join(' '));
      }
      await loadOverview();
    } catch (err: any) {
      setError(err?.message || 'Não foi possível alterar estado da integração.');
    }
  };

  const handleSimulatePreparedCheck = async (
    integrationId: ModularIntegrationId,
    operation: ModularOperation,
    title: string
  ) => {
    setNotice(null);
    setError(null);
    try {
      const task = await submitArchitectureTask({
        title,
        integrationId,
        operation,
        payload: { origem: 'Central Modular' },
      });
      setNotice(`Tarefa "${task.title}" processada no estágio: ${task.stage}.`);
      await loadOverview();
    } catch (err: any) {
      setError(err?.message || 'Erro ao enviar tarefa modular.');
    }
  };

  const handleScheduleReminder = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reminderTitle.trim() || !reminderMessage.trim()) return;
    setNotice(null);
    setError(null);
    try {
      await createNotificationBlueprint({
        title: reminderTitle.trim(),
        message: reminderMessage.trim(),
        channel: reminderChannel,
      });
      setReminderTitle('');
      setReminderMessage('');
      setNotice('Lembrete estrutural agendado em canal separado do JarvisForegroundService.');
      await loadOverview();
    } catch (err: any) {
      setError(err?.message || 'Erro ao agendar lembrete.');
    }
  };

  const handleConfirmDecision = async (id: string, decision: 'approve' | 'reject') => {
    try {
      await decideArchitectureConfirmation(id, decision);
      await loadOverview();
    } catch (err: any) {
      setError(err?.message || 'Erro ao decidir confirmação.');
    }
  };

  const handleNotificationStatus = async (id: string, status: 'acknowledged' | 'cancelled') => {
    try {
      await updateNotificationBlueprintStatus(id, status);
      await loadOverview();
    } catch (err: any) {
      setError(err?.message || 'Erro ao atualizar notificação.');
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-gradient-to-r from-slate-900/90 via-slate-900/60 to-slate-950 border border-cyan-500/30 rounded-3xl p-6 sm:p-8 shadow-2xl">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="space-y-2 max-w-3xl">
            <div className="flex items-center gap-2 text-xs font-mono text-cyan-400">
              <Settings className="w-4 h-4" />
              <span>ARQUITETURA MODULAR JARVIS · PROJETO {snapshot?.gcpProjectId || 'pivotal-myth-399017'}</span>
            </div>
            <h2 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-100">
              Central de Integrações, Permissões & Tarefas
            </h2>
            <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
              Estrutura independente para futuros conectores sem afetar Gemini Live, microfone, wake word
              &ldquo;Jarvis&rdquo;, ForegroundService ou previsões meteorológicas. Google Agenda permanece
              travado em leitura (Fase 1) e conectores não configurados permanecem desativados.
            </p>
          </div>

          <button
            onClick={loadOverview}
            disabled={loading}
            className="px-4 py-2.5 rounded-xl bg-slate-900 border border-cyan-500/30 hover:border-cyan-400 text-xs font-mono text-cyan-300 flex items-center gap-2 cursor-pointer shrink-0"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${loading ? 'animate-spin' : ''}`} />
            <span>Atualizar Painel</span>
          </button>
        </div>

        {snapshot && (
          <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 mt-5 text-[11px] font-mono">
            <div className="bg-slate-950/80 border border-emerald-500/30 rounded-xl px-3 py-2 text-emerald-300">
              Agenda: Somente Leitura (Fase 1)
            </div>
            <div className="bg-slate-950/80 border border-amber-500/30 rounded-xl px-3 py-2 text-amber-300">
              Envio Automático: Bloqueado
            </div>
            <div className="bg-slate-950/80 border border-cyan-500/30 rounded-xl px-3 py-2 text-cyan-300">
              Gemini Live: Não Bloqueante
            </div>
            <div className="bg-slate-950/80 border border-slate-700 rounded-xl px-3 py-2 text-slate-300">
              WhatsApp: Fora desta Etapa
            </div>
          </div>
        )}
      </div>

      {notice && (
        <div className="bg-amber-950/40 border border-amber-500/40 rounded-xl px-4 py-3 text-xs font-mono text-amber-200">
          {notice}
        </div>
      )}

      {error && (
        <div className="bg-rose-950/40 border border-rose-500/40 rounded-xl px-4 py-3 text-xs font-mono text-rose-200">
          {error}
        </div>
      )}

      {/* 1 & 2 & 6. Central de Integrações + Permissões por Operação + Configurações */}
      <section className="space-y-4">
        <div className="flex items-center justify-between text-xs font-mono text-cyan-300 uppercase">
          <span className="flex items-center gap-2">
            <Sliders className="w-4 h-4" />
            1. Central de Integrações · 2. Permissões por Operação · 6. Configurações
          </span>
          <span className="text-slate-400">
            {snapshot?.integrations.length || 0} módulos registrados
          </span>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {(snapshot?.integrations || []).map((item) => (
            <div
              key={item.integrationId}
              className="bg-slate-900/70 border border-slate-800 rounded-2xl p-5 space-y-4"
            >
              <div className="flex items-start justify-between gap-3">
                <div className="space-y-1">
                  <div className="flex items-center gap-2 flex-wrap">
                    <h3 className="text-sm font-bold text-slate-100">{item.displayName}</h3>
                    <span
                      className={`text-[10px] font-mono px-2 py-0.5 rounded border ${
                        item.status === 'active_readonly'
                          ? 'bg-emerald-950/50 text-emerald-300 border-emerald-500/40'
                          : 'bg-slate-950 text-amber-300 border-amber-500/30'
                      }`}
                    >
                      {item.status === 'active_readonly'
                        ? 'Ativo (Somente Leitura)'
                        : 'Preparado (Não Ativado)'}
                    </span>
                  </div>
                  <p className="text-[11px] font-mono text-slate-400">
                    {item.provider}
                    {item.gcpProjectId ? ` · Projeto ${item.gcpProjectId}` : ''}
                  </p>
                </div>

                <button
                  onClick={() => handleToggleIntegrationEnabled(item.integrationId, !item.enabled)}
                  className={`px-3 py-1.5 rounded-xl text-[11px] font-mono font-bold border cursor-pointer ${
                    item.enabled
                      ? 'bg-cyan-500/20 border-cyan-400 text-cyan-200'
                      : 'bg-slate-950 border-slate-700 text-slate-400'
                  }`}
                >
                  {item.enabled ? 'Habilitado' : 'Desativado'}
                </button>
              </div>

              <p className="text-xs text-slate-300 leading-relaxed">{item.notes}</p>
              {item.health?.diagnosticMessage && (
                <div className="text-[11px] font-mono text-slate-400 bg-slate-950/80 border border-slate-800 rounded-xl px-3 py-2">
                  {item.health.diagnosticMessage}
                </div>
              )}

              {/* Permissões por Operação: Leitura, Criação, Edição, Envio */}
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                {(['read', 'create', 'edit', 'send'] as ModularOperation[]).map((op) => {
                  const perm = item.permissions[op];
                  return (
                    <button
                      key={op}
                      onClick={() => handleTogglePermission(item.integrationId, op, !perm.enabled)}
                      title={perm.policyReason || OPERATION_LABELS[op]}
                      className={`p-2.5 rounded-xl border text-left transition-colors cursor-pointer ${
                        perm.lockedByPolicy
                          ? 'bg-slate-950/70 border-slate-800 text-slate-500'
                          : perm.enabled
                          ? 'bg-emerald-950/40 border-emerald-500/40 text-emerald-200'
                          : 'bg-slate-950 border-slate-800 text-slate-300 hover:border-cyan-500/30'
                      }`}
                    >
                      <div className="flex items-center justify-between text-[11px] font-mono font-bold">
                        <span>{OPERATION_LABELS[op]}</span>
                        {perm.lockedByPolicy ? (
                          <Lock className="w-3 h-3 text-amber-400" />
                        ) : perm.enabled ? (
                          <CheckCircle2 className="w-3 h-3 text-emerald-400" />
                        ) : (
                          <XCircle className="w-3 h-3 text-slate-500" />
                        )}
                      </div>
                      <div className="text-[10px] font-mono mt-1 truncate">
                        {perm.lockedByPolicy
                          ? 'Bloqueado'
                          : perm.enabled
                          ? 'Permitido'
                          : 'Desativado'}
                      </div>
                    </button>
                  );
                })}
              </div>

              <div className="flex flex-wrap gap-2 pt-1">
                <button
                  onClick={() =>
                    handleSimulatePreparedCheck(
                      item.integrationId,
                      'read',
                      `Verificar leitura em ${item.displayName}`
                    )
                  }
                  className="px-3 py-1.5 rounded-lg bg-slate-950 border border-slate-700 hover:border-cyan-400 text-[11px] font-mono text-slate-200 cursor-pointer"
                >
                  Testar Tarefa (Leitura)
                </button>
                <button
                  onClick={() =>
                    handleSimulatePreparedCheck(
                      item.integrationId,
                      item.integrationId === 'google_calendar' || item.integrationId === 'android_notifications'
                        ? 'create'
                        : 'send',
                      `Validar trava de segurança em ${item.displayName}`
                    )
                  }
                  className="px-3 py-1.5 rounded-lg bg-slate-950 border border-slate-700 hover:border-amber-400 text-[11px] font-mono text-amber-200 cursor-pointer"
                >
                  Testar Bloqueio / Confirmação
                </button>
              </div>
            </div>
          ))}
        </div>
      </section>

      {/* 3, 4 e 5: Central de Confirmações + Central de Notificações + Gerenciador de Tarefas */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* 3. Central de Confirmações */}
        <section className="bg-slate-900/70 border border-slate-800 rounded-2xl p-5 space-y-3">
          <div className="flex items-center gap-2 text-xs font-mono font-bold text-amber-300 uppercase">
            <ShieldCheck className="w-4 h-4" />
            <span>3. Central de Confirmações</span>
          </div>
          <p className="text-[11px] text-slate-400">
            Exige autorização explícita antes de ações externas. Envios automáticos e escrita na agenda permanecem bloqueados.
          </p>
          <div className="space-y-2 max-h-64 overflow-y-auto">
            {(snapshot?.confirmations || []).length === 0 ? (
              <div className="text-[11px] font-mono text-slate-500 bg-slate-950/70 border border-slate-800 rounded-xl p-3">
                Nenhuma solicitação externa na fila.
              </div>
            ) : (
              snapshot?.confirmations.map((conf) => (
                <div
                  key={conf.id}
                  className="bg-slate-950/90 border border-slate-800 rounded-xl p-3 space-y-2 text-xs"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-slate-100">{conf.title}</span>
                    <span className="text-[10px] font-mono text-amber-300 uppercase">{conf.status}</span>
                  </div>
                  <p className="text-[11px] text-slate-400">{conf.decisionNote || conf.description}</p>
                  {conf.status === 'pending' && (
                    <div className="flex gap-2">
                      <button
                        onClick={() => handleConfirmDecision(conf.id, 'approve')}
                        className="px-2.5 py-1 rounded-lg bg-cyan-500 text-slate-950 font-mono text-[11px] font-bold cursor-pointer"
                      >
                        Autorizar
                      </button>
                      <button
                        onClick={() => handleConfirmDecision(conf.id, 'reject')}
                        className="px-2.5 py-1 rounded-lg bg-slate-800 text-slate-300 font-mono text-[11px] cursor-pointer"
                      >
                        Recusar
                      </button>
                    </div>
                  )}
                </div>
              ))
            )}
          </div>
        </section>

        {/* 4. Central de Notificações */}
        <section className="bg-slate-900/70 border border-slate-800 rounded-2xl p-5 space-y-3">
          <div className="flex items-center gap-2 text-xs font-mono font-bold text-cyan-300 uppercase">
            <BellRing className="w-4 h-4" />
            <span>4. Central de Notificações</span>
          </div>
          <p className="text-[11px] text-slate-400">
            Prepara lembretes agendados e alertas em canais separados do serviço contínuo de voz (`JarvisForegroundService`).
          </p>
          <form onSubmit={handleScheduleReminder} className="space-y-2">
            <input
              type="text"
              value={reminderTitle}
              onChange={(e) => setReminderTitle(e.target.value)}
              placeholder="Título do lembrete estrutural"
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-100 focus:outline-none focus:border-cyan-400"
            />
            <input
              type="text"
              value={reminderMessage}
              onChange={(e) => setReminderMessage(e.target.value)}
              placeholder="Mensagem do alerta"
              className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-100 focus:outline-none focus:border-cyan-400"
            />
            <div className="flex gap-2">
              <select
                value={reminderChannel}
                onChange={(e) => setReminderChannel(e.target.value as 'reminders' | 'alerts')}
                className="bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs font-mono text-slate-200"
              >
                <option value="reminders">Canal: Lembretes</option>
                <option value="alerts">Canal: Alertas</option>
              </select>
              <button
                type="submit"
                className="flex-1 px-3 py-2 rounded-xl bg-cyan-500 hover:bg-cyan-400 text-slate-950 font-mono text-xs font-bold cursor-pointer"
              >
                Preparar Lembrete
              </button>
            </div>
          </form>

          <div className="space-y-2 max-h-44 overflow-y-auto">
            {(snapshot?.notifications || []).map((notif) => (
              <div
                key={notif.id}
                className="bg-slate-950/90 border border-slate-800 rounded-xl p-2.5 text-xs space-y-1"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="font-semibold text-slate-100">{notif.title}</span>
                  <span className="text-[10px] font-mono text-cyan-300 uppercase">{notif.status}</span>
                </div>
                <p className="text-[11px] text-slate-400">{notif.message}</p>
                {notif.status === 'scheduled' && (
                  <div className="flex gap-2 pt-1">
                    <button
                      onClick={() => handleNotificationStatus(notif.id, 'acknowledged')}
                      className="px-2 py-0.5 rounded bg-emerald-950/60 border border-emerald-500/40 text-emerald-300 text-[10px] font-mono cursor-pointer"
                    >
                      Confirmar
                    </button>
                    <button
                      onClick={() => handleNotificationStatus(notif.id, 'cancelled')}
                      className="px-2 py-0.5 rounded bg-slate-800 text-slate-300 text-[10px] font-mono cursor-pointer"
                    >
                      Cancelar
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        </section>

        {/* 5. Gerenciador de Tarefas */}
        <section className="bg-slate-900/70 border border-slate-800 rounded-2xl p-5 space-y-3">
          <div className="flex items-center gap-2 text-xs font-mono font-bold text-emerald-300 uppercase">
            <ClipboardList className="w-4 h-4" />
            <span>5. Gerenciador de Tarefas</span>
          </div>
          <p className="text-[11px] text-slate-400">
            Organiza etapas, resultados e falhas de forma assíncrona sem bloquear o canal de áudio Gemini Live.
          </p>
          <div className="space-y-2 max-h-72 overflow-y-auto">
            {(snapshot?.tasks || []).length === 0 ? (
              <div className="text-[11px] font-mono text-slate-500 bg-slate-950/70 border border-slate-800 rounded-xl p-3">
                Nenhuma tarefa modular registrada ainda. Use os botões &ldquo;Testar Tarefa&rdquo; nos conectores.
              </div>
            ) : (
              snapshot?.tasks.map((task) => (
                <div
                  key={task.id}
                  className="bg-slate-950/90 border border-slate-800 rounded-xl p-3 space-y-1.5 text-xs"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold text-slate-100">{task.title}</span>
                    <span className="text-[10px] font-mono text-emerald-300 uppercase">{task.stage}</span>
                  </div>
                  <div className="text-[10px] font-mono text-slate-400">
                    {task.integrationId} · {OPERATION_LABELS[task.operation]} · Live livre
                  </div>
                  {task.errorDetail && (
                    <p className="text-[11px] text-amber-300">{task.errorDetail}</p>
                  )}
                  {task.resultSummary && (
                    <p className="text-[11px] text-emerald-300">{task.resultSummary}</p>
                  )}
                </div>
              ))
            )}
          </div>
        </section>
      </div>
    </div>
  );
};
