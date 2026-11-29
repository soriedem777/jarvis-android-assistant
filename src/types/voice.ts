export type VoicePersona = 'masculino' | 'feminino';

export type NeuralTtsEngine =
  | 'gemini_3_8_flash_tts'
  | 'piper_neural_offline'
  | 'sherpa_onnx_local'
  | 'android_speech_neural';

export interface VoiceProfile {
  id: VoicePersona;
  name: string;
  codename: string;
  tagline: string;
  description: string;
  defaultPitch: number; // 0.5 to 1.5
  defaultRate: number;  // 0.5 to 1.5
  defaultVolume: number; // 0.0 to 1.0
  sampleText: string;
  toneCharacteristics: string[];
  geminiVoiceName: string;
}

export interface VoiceSettings {
  persona: VoicePersona;
  speed: number;
  pitch: number;
  volume: number;
  autoSpeak: boolean;
  selectedVoiceUri?: string;
  neuralEngine: NeuralTtsEngine;
  enableAudioVisualizer: boolean;
}

export const VOICE_PROFILES: Record<VoicePersona, VoiceProfile> = {
  masculino: {
    id: 'masculino',
    name: 'J.A.R.V.I.S. (Masculino)',
    codename: 'STARK PROTOCOL MARK-V',
    tagline: 'Adulta, grave, elegante, tecnológica e calma',
    description:
      'Voz masculina adulta e grave em português brasileiro natural, com dicção impecável, ritmo moderado e postura executiva de alta tecnologia inspirada no J.A.R.V.I.S.',
    defaultPitch: 0.84,
    defaultRate: 0.96,
    defaultVolume: 1.0,
    sampleText:
      'Às suas ordens, senhor. Todos os subsistemas de inteligência, telemetria e segurança estão operando com absoluta precisão.',
    toneCharacteristics: [
      'Barítono Grave & Adulto',
      'Dicção Impecável',
      'Ritmo Moderado',
      'Gemini 3.8 Flash TTS',
    ],
    geminiVoiceName: 'Charon',
  },
  feminino: {
    id: 'feminino',
    name: 'F.R.I.D.A.Y. / JARVIS (Feminino)',
    codename: 'TACTICAL LADY MARK-II',
    tagline: 'Madura, elegante, suave, inteligente e acolhedora',
    description:
      'Voz feminina madura e confiante em português brasileiro, com articulação cinematográfica de inteligência artificial de ponta.',
    defaultPitch: 1.1,
    defaultRate: 1.02,
    defaultVolume: 1.0,
    sampleText:
      'Sistemas online, senhor. Estou em vigília no dispositivo e totalmente preparada para antecipar suas necessidades.',
    toneCharacteristics: [
      'Madura & Confiante',
      'Suave & Acolhedora',
      'Cinematográfica',
      'Gemini 3.8 Flash TTS',
    ],
    geminiVoiceName: 'Kore',
  },
};
