import React, { useState } from 'react';
import { Send, Scan, X, Settings, Sparkles, MessageSquare, ChevronDown } from 'lucide-react';

interface FloatingOverlayProps {
  onSendMessage: (text: string) => Promise<string | void>;
  onTriggerScreenAnalysis: () => void;
  onOpenSettings: () => void;
  lastReply: string;
}

export const FloatingAssistantOverlay: React.FC<FloatingOverlayProps> = ({
  onSendMessage,
  onTriggerScreenAnalysis,
  onOpenSettings,
  lastReply,
}) => {
  const [isOpen, setIsOpen] = useState(false);
  const [inputText, setInputText] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!inputText.trim() || isSubmitting) return;
    const text = inputText;
    setInputText('');
    setIsSubmitting(true);
    await onSendMessage(text);
    setIsSubmitting(false);
  };

  return (
    <aside aria-label="Assistente Flutuante JARVIS" className="fixed bottom-6 right-6 z-50 flex flex-col items-end">
      {/* Expanded Floating HUD Panel */}
      {isOpen && (
        <div className="mb-3 w-80 sm:w-96 bg-slate-900/95 border-2 border-cyan-400 rounded-3xl p-4 shadow-2xl backdrop-blur-xl animate-in fade-in slide-in-from-bottom-5 duration-200">
          {/* Header */}
          <div className="flex items-center justify-between pb-3 border-b border-cyan-500/30">
            <div className="flex items-center gap-2">
              <div className="w-2.5 h-2.5 rounded-full bg-cyan-400 animate-ping" />
              <span className="text-xs font-mono font-bold text-cyan-300 uppercase tracking-wider">
                JARVIS Overlay Ativo
              </span>
            </div>

            <div className="flex items-center gap-1">
              <button
                onClick={onOpenSettings}
                className="p-1.5 text-slate-400 hover:text-cyan-400 transition-colors"
                title="Abrir Central de Permissões"
              >
                <Settings className="w-4 h-4" />
              </button>
              <button
                onClick={() => setIsOpen(false)}
                className="p-1.5 text-slate-400 hover:text-white transition-colors"
                title="Minimizar Overlay"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
          </div>

          {/* Quick Screen Vision Trigger */}
          <div className="py-3">
            <button
              onClick={() => {
                onTriggerScreenAnalysis();
                setIsOpen(false);
              }}
              className="w-full py-2 px-3 bg-cyan-950/60 hover:bg-cyan-900/60 text-cyan-300 border border-cyan-500/40 rounded-xl text-xs font-mono flex items-center justify-center gap-2 transition-colors cursor-pointer"
            >
              <Scan className="w-3.5 h-3.5" />
              <span>Analisar Tela Atual (Accessibility)</span>
            </button>
          </div>

          {/* Assistant Recent Response Display */}
          {lastReply && (
            <div className="mb-3 p-3 rounded-xl bg-slate-950/80 border border-slate-800 text-xs text-slate-200 leading-relaxed max-h-32 overflow-y-auto">
              <div className="text-[10px] font-mono text-cyan-400 mb-1 flex items-center gap-1">
                <Sparkles className="w-3 h-3" />
                <span>Última Resposta:</span>
              </div>
              "{lastReply}"
            </div>
          )}

          {/* Quick Voice / Text Input */}
          <form onSubmit={handleSubmit} className="relative flex items-center gap-2">
            <input
              type="text"
              value={inputText}
              onChange={(e) => setInputText(e.target.value)}
              placeholder="Falar ou digitar comando..."
              className="w-full bg-slate-950 border border-slate-700 rounded-xl px-3 py-2 text-xs text-white placeholder-slate-500 focus:outline-none focus:border-cyan-400 font-sans"
            />
            <button
              type="submit"
              disabled={!inputText.trim() || isSubmitting}
              className="p-2 bg-cyan-500 text-slate-950 font-bold rounded-xl hover:bg-cyan-400 disabled:opacity-40 transition-colors cursor-pointer"
            >
              <Send className="w-3.5 h-3.5" />
            </button>
          </form>
        </div>
      )}

      {/* Floating Action Trigger Button (Arc Reactor style) */}
      <button
        onClick={() => setIsOpen(!isOpen)}
        className="relative group w-14 h-14 rounded-full bg-slate-950 border-2 border-cyan-400 shadow-xl shadow-cyan-500/30 flex items-center justify-center transition-all duration-300 hover:scale-105 active:scale-95 cursor-pointer"
        title="Abrir Assistente Flutuante JARVIS (SYSTEM_ALERT_WINDOW)"
      >
        <div className="w-10 h-10 rounded-full bg-cyan-950/80 border border-cyan-400/60 flex items-center justify-center">
          {isOpen ? (
            <ChevronDown className="w-5 h-5 text-cyan-400" />
          ) : (
            <MessageSquare className="w-5 h-5 text-cyan-400 group-hover:scale-110 transition-transform" />
          )}
        </div>

        {/* Outer glowing beacon */}
        <span className="absolute -inset-1 rounded-full border border-cyan-400 animate-ping opacity-25 pointer-events-none" />
      </button>
    </aside>
  );
};
