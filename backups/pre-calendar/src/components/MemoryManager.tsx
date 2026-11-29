import React, { useState } from 'react';
import { Database, Plus, Trash2, Edit2, ShieldAlert, Sparkles, Filter } from 'lucide-react';
import { MemoryItem } from '../types/jarvis';

interface MemoryManagerProps {
  memories: MemoryItem[];
  onAddMemory: (item: Omit<MemoryItem, 'id' | 'createdAt' | 'lastUpdated'>) => void;
  onUpdateMemory: (id: string, updated: Partial<MemoryItem>) => void;
  onDeleteMemory: (id: string) => void;
  onClearAll: () => void;
}

export const MemoryManager: React.FC<MemoryManagerProps> = ({
  memories,
  onAddMemory,
  onUpdateMemory,
  onDeleteMemory,
  onClearAll,
}) => {
  const [filter, setFilter] = useState<'all' | 'preference' | 'routine' | 'task' | 'reminder'>('all');
  const [isAdding, setIsAdding] = useState(false);
  const [newTitle, setNewTitle] = useState('');
  const [newContent, setNewContent] = useState('');
  const [newCategory, setNewCategory] = useState<'preference' | 'routine' | 'task' | 'reminder'>('preference');

  const filtered = filter === 'all' ? memories : memories.filter((m) => m.category === filter);

  const handleSubmitNew = (e: React.FormEvent) => {
    e.preventDefault();
    if (!newTitle.trim() || !newContent.trim()) return;
    onAddMemory({
      title: newTitle.trim(),
      content: newContent.trim(),
      category: newCategory,
      confidence: 1.0,
      sourceApp: 'Registro Manual do Usuário',
    });
    setNewTitle('');
    setNewContent('');
    setIsAdding(false);
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-gradient-to-r from-slate-900/90 via-slate-900/60 to-slate-950 border border-cyan-500/30 rounded-3xl p-6 sm:p-8 backdrop-blur-md shadow-2xl">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
          <div className="space-y-2 max-w-2xl">
            <div className="flex items-center gap-2 text-xs font-mono text-cyan-400">
              <Database className="w-4 h-4 text-cyan-400" />
              <span>MEMÓRIA PERSISTENTE LOCAL (ROOM DATABASE)</span>
            </div>
            <h2 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-100">
              Base de Conhecimento & Preferências
            </h2>
            <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
              O JARVIS aprende seus hábitos, horários e preferências de comunicação de forma contínua.
              Todos os dados ficam armazenados exclusivamente no banco de dados SQLite/Room local do seu aparelho.
            </p>
          </div>

          <div className="flex items-center gap-2">
            <button
              onClick={() => setIsAdding(true)}
              className="px-4 py-2.5 rounded-2xl bg-cyan-500 hover:bg-cyan-400 text-slate-950 text-xs font-mono font-bold flex items-center gap-2 transition-all cursor-pointer shadow-lg shadow-cyan-500/20"
            >
              <Plus className="w-4 h-4 stroke-[3]" />
              <span>Nova Memória</span>
            </button>
          </div>
        </div>
      </div>

      {/* Filter Tabs & Counter */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-1.5 p-1 bg-slate-900/80 border border-slate-800 rounded-xl text-xs font-mono">
          <button
            onClick={() => setFilter('all')}
            className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${
              filter === 'all' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            Todas ({memories.length})
          </button>
          <button
            onClick={() => setFilter('preference')}
            className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${
              filter === 'preference' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            Preferências
          </button>
          <button
            onClick={() => setFilter('routine')}
            className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${
              filter === 'routine' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            Rotinas
          </button>
          <button
            onClick={() => setFilter('task')}
            className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${
              filter === 'task' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            Tarefas
          </button>
          <button
            onClick={() => setFilter('reminder')}
            className={`px-3 py-1.5 rounded-lg transition-colors cursor-pointer ${
              filter === 'reminder' ? 'bg-cyan-500 text-slate-950 font-bold' : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            Lembretes
          </button>
        </div>

        {memories.length > 0 && (
          <button
            onClick={() => {
              if (confirm('Tem certeza de que deseja apagar todas as memórias locais aprendidas?')) {
                onClearAll();
              }
            }}
            className="text-xs font-mono text-rose-400 hover:text-rose-300 flex items-center gap-1.5 transition-colors cursor-pointer"
          >
            <Trash2 className="w-3.5 h-3.5" />
            <span>Limpar Memória Local</span>
          </button>
        )}
      </div>

      {/* Add Memory Modal / Box */}
      {isAdding && (
        <form
          onSubmit={handleSubmitNew}
          className="bg-slate-900/90 border border-cyan-400 rounded-2xl p-5 space-y-4 shadow-xl"
        >
          <div className="flex items-center justify-between pb-2 border-b border-slate-800">
            <h3 className="text-sm font-bold text-slate-100 font-mono">
              Adicionar Nova Memória ou Preferência
            </h3>
            <button
              type="button"
              onClick={() => setIsAdding(false)}
              className="text-xs text-slate-400 hover:text-white"
            >
              Fechar
            </button>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div>
              <label className="text-[11px] font-mono text-slate-400 block mb-1">Título</label>
              <input
                type="text"
                value={newTitle}
                onChange={(e) => setNewTitle(e.target.value)}
                placeholder="Ex: Tratar por 'Senhor'"
                className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-100 focus:outline-none focus:border-cyan-400 font-sans"
              />
            </div>

            <div>
              <label className="text-[11px] font-mono text-slate-400 block mb-1">Categoria</label>
              <select
                value={newCategory}
                onChange={(e) => setNewCategory(e.target.value as any)}
                className="w-full bg-slate-950 border border-slate-800 rounded-xl px-3 py-2 text-xs text-slate-100 focus:outline-none focus:border-cyan-400 font-sans"
              >
                <option value="preference">Preferência Pessoal</option>
                <option value="routine">Rotina Diária</option>
                <option value="task">Tarefa Ativa</option>
                <option value="reminder">Lembrete Recorrente</option>
              </select>
            </div>
          </div>

          <div>
            <label className="text-[11px] font-mono text-slate-400 block mb-1">
              Conteúdo & Diretriz
            </label>
            <textarea
              rows={2}
              value={newContent}
              onChange={(e) => setNewContent(e.target.value)}
              placeholder="Descreva o hábito ou diretriz que o JARVIS deve observar..."
              className="w-full bg-slate-950 border border-slate-800 rounded-xl p-3 text-xs text-slate-100 focus:outline-none focus:border-cyan-400 font-sans"
            />
          </div>

          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setIsAdding(false)}
              className="px-3 py-1.5 rounded-xl text-xs font-mono bg-slate-800 text-slate-300"
            >
              Cancelar
            </button>
            <button
              type="submit"
              className="px-4 py-1.5 rounded-xl text-xs font-mono bg-cyan-500 text-slate-950 font-bold"
            >
              Salvar Memória
            </button>
          </div>
        </form>
      )}

      {/* Memory Cards Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {filtered.map((item) => (
          <div
            key={item.id}
            className="bg-slate-900/60 border border-slate-800 hover:border-slate-700 rounded-2xl p-5 space-y-3 transition-colors shadow-md"
          >
            <div className="flex items-start justify-between gap-3">
              <div>
                <span className="text-[10px] font-mono text-cyan-400 uppercase tracking-wider block">
                  {item.category === 'preference'
                    ? 'Preferência'
                    : item.category === 'routine'
                    ? 'Rotina'
                    : item.category === 'task'
                    ? 'Tarefa'
                    : 'Lembrete'}
                </span>
                <h3 className="text-sm font-bold text-slate-100 mt-0.5">{item.title}</h3>
              </div>

              <button
                onClick={() => onDeleteMemory(item.id)}
                className="p-1.5 text-slate-500 hover:text-rose-400 transition-colors"
                title="Excluir memória"
              >
                <Trash2 className="w-4 h-4" />
              </button>
            </div>

            <p className="text-xs text-slate-300 leading-relaxed">{item.content}</p>

            <div className="pt-2 border-t border-slate-800/80 flex items-center justify-between text-[10px] font-mono text-slate-500">
              <span>Fonte: {item.sourceApp || 'Sistema'}</span>
              <span>Cadastrado em {item.createdAt}</span>
            </div>
          </div>
        ))}
      </div>
    </div>
  );
};
