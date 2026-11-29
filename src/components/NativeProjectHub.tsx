import React, { useState } from 'react';
import {
  FileCode,
  Download,
  Folder,
  File,
  CheckCircle,
  Copy,
  ExternalLink,
  Terminal,
  Cpu,
  Layers,
  Shield,
  Database,
  Radio,
} from 'lucide-react';
import { ANDROID_PROJECT_FILES, AndroidFile } from '../native-project/androidProjectFiles';

export const NativeProjectHub: React.FC = () => {
  const [selectedFile, setSelectedFile] = useState<AndroidFile>(ANDROID_PROJECT_FILES[0]);
  const [copied, setCopied] = useState(false);

  const handleCopyCode = () => {
    navigator.clipboard.writeText(selectedFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const downloadZipUrl = '/api/download-project-zip';

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="bg-gradient-to-r from-slate-900/90 via-slate-900/60 to-slate-950 border border-emerald-500/30 rounded-3xl p-6 sm:p-8 backdrop-blur-md shadow-2xl">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-6">
          <div className="space-y-2 max-w-2xl">
            <div className="flex items-center gap-2 text-xs font-mono text-emerald-400">
              <FileCode className="w-4 h-4 text-emerald-400" />
              <span>CÓDIGO-FONTE NATIVO ANDROID EM KOTLIN & JETPACK COMPOSE</span>
            </div>
            <h2 className="text-2xl sm:text-3xl font-bold tracking-tight text-slate-100">
              Projeto Completo para Android Studio & GitHub Actions
            </h2>
            <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
              Estrutura modular completa em 4 módulos (<code>:app</code>, <code>:core:ai</code>, <code>:core:security</code>, <code>:core:database</code>), 
              com motor neural Gemma on-device, motor de voz cinematográfico (Mark-V / Friday) e pipeline de CI/CD para compilar o APK debug.
            </p>
          </div>

          <div className="shrink-0 flex flex-col gap-2">
            <a
              href={downloadZipUrl}
              download="JARVIS-Android-Studio-Project.zip"
              className="py-3 px-5 rounded-2xl bg-emerald-500 hover:bg-emerald-400 text-slate-950 text-xs font-mono font-bold flex items-center justify-center gap-2 transition-all shadow-lg shadow-emerald-500/20 cursor-pointer"
            >
              <Download className="w-4 h-4 stroke-[3]" />
              <span>Baixar ZIP do Projeto Android</span>
            </a>
            <span className="text-[10px] font-mono text-slate-400 text-center">
              Compatível com Android Studio Ladybug & JDK 17
            </span>
          </div>
        </div>
      </div>

      {/* Modules Summary Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-2">
          <div className="flex items-center gap-2 text-cyan-400 text-xs font-mono font-bold">
            <Layers className="w-4 h-4" />
            <span>Módulo :app</span>
          </div>
          <p className="text-[11px] text-slate-400 leading-relaxed">
            Interface Jetpack Compose, HUD flutuante, telas de conversação, central de voz e serviços em segundo plano.
          </p>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-2">
          <div className="flex items-center gap-2 text-cyan-400 text-xs font-mono font-bold">
            <Cpu className="w-4 h-4" />
            <span>Módulo :core:ai</span>
          </div>
          <p className="text-[11px] text-slate-400 leading-relaxed">
            MediaPipe LLM Gemma 2B local on-device, ContextManager (2048 tokens) e JarvisVoiceEngine (Mark-V & Friday).
          </p>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-2">
          <div className="flex items-center gap-2 text-amber-400 text-xs font-mono font-bold">
            <Shield className="w-4 h-4" />
            <span>Módulo :core:security</span>
          </div>
          <p className="text-[11px] text-slate-400 leading-relaxed">
            AuthorizationManager para consentimento prévio individualizado antes de qualquer ação externa.
          </p>
        </div>

        <div className="bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-2">
          <div className="flex items-center gap-2 text-emerald-400 text-xs font-mono font-bold">
            <Database className="w-4 h-4" />
            <span>Módulo :core:database</span>
          </div>
          <p className="text-[11px] text-slate-400 leading-relaxed">
            Room Database SQLite local para persistência de preferências de comunicação e rotinas sem internet.
          </p>
        </div>
      </div>

      {/* Code Inspector: File Browser + Syntax Preview */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Files List (4 cols) */}
        <div className="lg:col-span-4 bg-slate-900/60 border border-slate-800 rounded-2xl p-4 space-y-2 max-h-[600px] overflow-y-auto">
          <div className="text-xs font-mono text-slate-400 uppercase tracking-wider mb-2 flex items-center justify-between">
            <span>Arquivos do Projeto</span>
            <span>{ANDROID_PROJECT_FILES.length} arquivos</span>
          </div>

          <div className="space-y-1">
            {ANDROID_PROJECT_FILES.map((file, idx) => (
              <button
                key={idx}
                onClick={() => setSelectedFile(file)}
                className={`w-full text-left px-3 py-2 rounded-xl text-xs font-mono flex items-center gap-2 transition-all cursor-pointer ${
                  selectedFile.path === file.path
                    ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 font-bold'
                    : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/60'
                }`}
              >
                <File className="w-3.5 h-3.5 shrink-0 text-cyan-400" />
                <span className="truncate">{file.path}</span>
              </button>
            ))}
          </div>
        </div>

        {/* Right: Code Viewer (8 cols) */}
        <div className="lg:col-span-8 bg-slate-950 border border-slate-800 rounded-2xl p-5 flex flex-col space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-3 pb-3 border-b border-slate-800">
            <div>
              <h3 className="text-sm font-bold text-slate-100 font-mono">
                {selectedFile.path}
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">{selectedFile.description}</p>
            </div>

            <button
              onClick={handleCopyCode}
              className="px-3 py-1.5 rounded-xl text-xs font-mono bg-slate-800 text-slate-300 hover:text-white flex items-center gap-1.5 transition-colors cursor-pointer"
            >
              {copied ? <CheckCircle className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
              <span>{copied ? 'Copiado!' : 'Copiar Código'}</span>
            </button>
          </div>

          <pre className="flex-1 bg-slate-900/70 border border-slate-800/80 rounded-xl p-4 text-xs font-mono text-slate-200 overflow-x-auto leading-relaxed max-h-[500px]">
            {selectedFile.content}
          </pre>
        </div>
      </div>
    </div>
  );
};
