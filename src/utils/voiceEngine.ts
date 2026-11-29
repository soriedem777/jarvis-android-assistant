import { VoicePersona, VoiceSettings, VOICE_PROFILES } from '../types/voice';

export type VoicePlaybackState = 'idle' | 'loading' | 'speaking';

/**
 * Motor de Voz Cinematográfica do JARVIS
 * - Modo Principal: Gemini 3.8 Flash TTS via rota segura no servidor (/api/jarvis/tts)
 * - Fallback Local: Web Speech API PT-BR com calibração acústica quando offline
 */
class VoiceEngineService {
  private currentAudio: HTMLAudioElement | null = null;
  private currentAudioUrl: string | null = null;
  private abortController: AbortController | null = null;
  private playbackState: VoicePlaybackState = 'idle';
  private speakingListeners: ((speaking: boolean) => void)[] = [];
  private stateListeners: ((state: VoicePlaybackState) => void)[] = [];
  private audioCache: Map<string, string> = new Map(); // cache key -> base64 wav
  private activeRequestToken = 0;

  public onSpeakingChange(callback: (speaking: boolean) => void) {
    this.speakingListeners.push(callback);
    return () => {
      this.speakingListeners = this.speakingListeners.filter((cb) => cb !== callback);
    };
  }

  public onStateChange(callback: (state: VoicePlaybackState) => void) {
    this.stateListeners.push(callback);
    return () => {
      this.stateListeners = this.stateListeners.filter((cb) => cb !== callback);
    };
  }

  private setPlaybackState(state: VoicePlaybackState) {
    this.playbackState = state;
    this.stateListeners.forEach((cb) => cb(state));
    const isSpeaking = state === 'speaking';
    this.speakingListeners.forEach((cb) => cb(isSpeaking));
  }

  public getPlaybackState(): VoicePlaybackState {
    return this.playbackState;
  }

  public getIsSpeaking(): boolean {
    return this.playbackState === 'speaking';
  }

  public getAvailableVoices(): SpeechSynthesisVoice[] {
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
      return [];
    }
    return window.speechSynthesis.getVoices();
  }

  public getPtBrVoices(): SpeechSynthesisVoice[] {
    const all = this.getAvailableVoices();
    return all.filter(
      (v) =>
        v.lang === 'pt-BR' ||
        v.lang === 'pt_BR' ||
        v.lang.startsWith('pt') ||
        v.name.toLowerCase().includes('brazil') ||
        v.name.toLowerCase().includes('portuguese')
    );
  }

  public selectBestVoice(
    persona: VoicePersona,
    preferredVoiceUri?: string
  ): SpeechSynthesisVoice | null {
    const ptVoices = this.getPtBrVoices();
    if (ptVoices.length === 0) {
      const all = this.getAvailableVoices();
      return all[0] || null;
    }

    if (preferredVoiceUri) {
      const match = ptVoices.find((v) => v.voiceURI === preferredVoiceUri);
      if (match) return match;
    }

    if (persona === 'masculino') {
      const maleVoice = ptVoices.find(
        (v) =>
          v.name.toLowerCase().includes('male') ||
          v.name.toLowerCase().includes('daniel') ||
          v.name.toLowerCase().includes('felipe') ||
          v.name.toLowerCase().includes('homem') ||
          v.name.toLowerCase().includes('antonio') ||
          v.name.toLowerCase().includes('carlos')
      );
      if (maleVoice) return maleVoice;
    } else {
      const femaleVoice = ptVoices.find(
        (v) =>
          v.name.toLowerCase().includes('female') ||
          v.name.toLowerCase().includes('maria') ||
          v.name.toLowerCase().includes('luciana') ||
          v.name.toLowerCase().includes('mulher') ||
          v.name.toLowerCase().includes('helena') ||
          v.name.toLowerCase().includes('vitória')
      );
      if (femaleVoice) return femaleVoice;
    }

    return ptVoices[0];
  }

  /**
   * Atualiza volume em tempo real durante a reprodução ativa
   */
  public setLiveVolume(volume: number) {
    const clamped = Math.max(0, Math.min(1, volume));
    if (this.currentAudio) {
      this.currentAudio.volume = clamped;
    }
  }

  /**
   * Fala exclusivamente respostas do assistente JARVIS (nunca mensagens do usuário).
   * Executa de forma assíncrona sem travar a interface.
   */
  public async speak(
    text: string,
    settings: VoiceSettings,
    onStart?: () => void,
    onEnd?: () => void
  ): Promise<boolean> {
    if (typeof window === 'undefined') return false;
    const cleanText = text?.trim();
    if (!cleanText) return false;

    this.stop();
    const requestToken = ++this.activeRequestToken;

    const useGeminiTts =
      !settings.neuralEngine || settings.neuralEngine === 'gemini_3_8_flash_tts';

    if (useGeminiTts) {
      try {
        this.setPlaybackState('loading');
        const cacheKey = `${settings.persona}::${cleanText}`;
        let base64Audio = this.audioCache.get(cacheKey);
        let mimeType = 'audio/wav';

        if (!base64Audio) {
          this.abortController = new AbortController();
          const resp = await fetch('/api/jarvis/tts', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
              text: cleanText,
              persona: settings.persona,
            }),
            signal: this.abortController.signal,
          });

          if (requestToken !== this.activeRequestToken) return false;

          if (!resp.ok) {
            const errBody = await resp.json().catch(() => ({}));
            if (errBody?.fallbackToBrowser) {
              return this.speakWithBrowserFallback(cleanText, settings, requestToken, onStart, onEnd);
            }
            this.setPlaybackState('idle');
            if (onEnd) onEnd();
            return false;
          }

          const data = await resp.json();
          if (requestToken !== this.activeRequestToken) return false;

          base64Audio = data.audioBase64;
          mimeType = data.mimeType || 'audio/wav';

          if (base64Audio) {
            // Mantém cache enxuto para replay instantâneo sem re-chamada
            if (this.audioCache.size > 25) {
              const firstKey = this.audioCache.keys().next().value;
              if (firstKey) this.audioCache.delete(firstKey);
            }
            this.audioCache.set(cacheKey, base64Audio);
          }
        }

        if (base64Audio && requestToken === this.activeRequestToken) {
          return await this.playWavBase64(base64Audio, mimeType, settings, requestToken, onStart, onEnd);
        }
      } catch (err: any) {
        if (err?.name === 'AbortError') {
          this.setPlaybackState('idle');
          return false;
        }
        console.warn('Gemini 3.8 Flash TTS indisponível, alternando para voz do dispositivo:', err);
        if (requestToken === this.activeRequestToken) {
          return this.speakWithBrowserFallback(cleanText, settings, requestToken, onStart, onEnd);
        }
      }
    }

    return this.speakWithBrowserFallback(cleanText, settings, requestToken, onStart, onEnd);
  }

  private playWavBase64(
    base64Audio: string,
    mimeType: string,
    settings: VoiceSettings,
    requestToken: number,
    onStart?: () => void,
    onEnd?: () => void
  ): Promise<boolean> {
    return new Promise((resolve) => {
      try {
        const binaryStr = atob(base64Audio);
        const bytes = new Uint8Array(binaryStr.length);
        for (let i = 0; i < binaryStr.length; i++) {
          bytes[i] = binaryStr.charCodeAt(i);
        }
        const blob = new Blob([bytes], { type: mimeType });
        const url = URL.createObjectURL(blob);

        if (requestToken !== this.activeRequestToken) {
          URL.revokeObjectURL(url);
          resolve(false);
          return;
        }

        const audio = new Audio(url);
        audio.volume = Math.max(0, Math.min(1, settings.volume ?? 1.0));
        audio.playbackRate = Math.max(0.75, Math.min(1.4, settings.speed || 1.0));

        this.currentAudio = audio;
        this.currentAudioUrl = url;

        audio.onplay = () => {
          if (requestToken !== this.activeRequestToken) return;
          this.setPlaybackState('speaking');
          if (onStart) onStart();
        };

        audio.onended = () => {
          this.cleanupCurrentAudio();
          if (requestToken === this.activeRequestToken) {
            this.setPlaybackState('idle');
            if (onEnd) onEnd();
          }
          resolve(true);
        };

        audio.onerror = () => {
          this.cleanupCurrentAudio();
          if (requestToken === this.activeRequestToken) {
            this.setPlaybackState('idle');
            if (onEnd) onEnd();
          }
          resolve(false);
        };

        audio.play().catch((playErr) => {
          console.warn('Reprodução automática bloqueada pelo navegador:', playErr);
          this.cleanupCurrentAudio();
          this.setPlaybackState('idle');
          if (onEnd) onEnd();
          resolve(false);
        });
      } catch (e) {
        this.cleanupCurrentAudio();
        this.setPlaybackState('idle');
        if (onEnd) onEnd();
        resolve(false);
      }
    });
  }

  private speakWithBrowserFallback(
    text: string,
    settings: VoiceSettings,
    requestToken: number,
    onStart?: () => void,
    onEnd?: () => void
  ): boolean {
    if (typeof window === 'undefined' || !('speechSynthesis' in window)) {
      this.setPlaybackState('idle');
      return false;
    }
    if (requestToken !== this.activeRequestToken) return false;

    window.speechSynthesis.cancel();
    const cadencedText = this.applyCinematicCadence(text);
    const utterance = new SpeechSynthesisUtterance(cadencedText);
    utterance.lang = 'pt-BR';

    const profile = VOICE_PROFILES[settings.persona];
    utterance.pitch = settings.pitch || profile.defaultPitch;
    utterance.rate = settings.speed || profile.defaultRate;
    utterance.volume = Math.max(0, Math.min(1, settings.volume ?? profile.defaultVolume));

    const voice = this.selectBestVoice(settings.persona, settings.selectedVoiceUri);
    if (voice) {
      utterance.voice = voice;
    }

    utterance.onstart = () => {
      if (requestToken !== this.activeRequestToken) return;
      this.setPlaybackState('speaking');
      if (onStart) onStart();
    };

    utterance.onend = () => {
      if (requestToken === this.activeRequestToken) {
        this.setPlaybackState('idle');
        if (onEnd) onEnd();
      }
    };

    utterance.onerror = () => {
      if (requestToken === this.activeRequestToken) {
        this.setPlaybackState('idle');
        if (onEnd) onEnd();
      }
    };

    window.speechSynthesis.speak(utterance);
    return true;
  }

  private cleanupCurrentAudio() {
    if (this.currentAudio) {
      try {
        this.currentAudio.pause();
        this.currentAudio.src = '';
      } catch (_) {}
      this.currentAudio = null;
    }
    if (this.currentAudioUrl) {
      try {
        URL.revokeObjectURL(this.currentAudioUrl);
      } catch (_) {}
      this.currentAudioUrl = null;
    }
  }

  /**
   * Interrompe imediatamente qualquer geração ou reprodução de áudio
   */
  public stop() {
    this.activeRequestToken++;
    if (this.abortController) {
      try {
        this.abortController.abort();
      } catch (_) {}
      this.abortController = null;
    }
    this.cleanupCurrentAudio();
    if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
      window.speechSynthesis.cancel();
    }
    this.setPlaybackState('idle');
  }

  /**
   * Efeito sonoro tecnológico discreto (opcional nas configurações de personalização)
   */
  public playUiTone(enabled: boolean, kind: 'activate' | 'click' | 'confirm' = 'click') {
    if (!enabled || typeof window === 'undefined') return;
    try {
      const AudioCtx = window.AudioContext || (window as any).webkitAudioContext;
      if (!AudioCtx) return;
      const ctx = new AudioCtx();
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = 'sine';
      const now = ctx.currentTime;

      if (kind === 'activate') {
        osc.frequency.setValueAtTime(520, now);
        osc.frequency.exponentialRampToValueAtTime(880, now + 0.14);
        gain.gain.setValueAtTime(0.05, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.16);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.16);
      } else if (kind === 'confirm') {
        osc.frequency.setValueAtTime(660, now);
        osc.frequency.exponentialRampToValueAtTime(990, now + 0.12);
        gain.gain.setValueAtTime(0.04, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.14);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.14);
      } else {
        osc.frequency.setValueAtTime(740, now);
        gain.gain.setValueAtTime(0.025, now);
        gain.gain.exponentialRampToValueAtTime(0.001, now + 0.06);
        osc.connect(gain);
        gain.connect(ctx.destination);
        osc.start(now);
        osc.stop(now + 0.06);
      }

      setTimeout(() => {
        ctx.close().catch(() => {});
      }, 250);
    } catch (_) {}
  }

  private applyCinematicCadence(text: string): string {
    return text
      .replace(/(\b(senhor|senhora)\b)([,.]?)/gi, '$1,')
      .replace(/([.!?])\s+/g, '$1 ')
      .trim();
  }
}

export const voiceEngine = new VoiceEngineService();
