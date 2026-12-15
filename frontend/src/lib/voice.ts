/** Voice uses the browser's own speech features. No audio is ever sent to or stored by MockMate. */

interface SpokenPart {
  transcript: string;
}

interface ResultEvent {
  results: ArrayLike<ArrayLike<SpokenPart>>;
}

export interface Recognition {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  onresult: ((e: ResultEvent) => void) | null;
  onerror: ((e: { error: string }) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
}

type RecognitionCtor = new () => Recognition;

export const canSpeak = (): boolean =>
  typeof window !== 'undefined' && 'speechSynthesis' in window && typeof SpeechSynthesisUtterance !== 'undefined';

function recognitionCtor(): RecognitionCtor | undefined {
  if (typeof window === 'undefined') return undefined;
  const w = window as unknown as { SpeechRecognition?: RecognitionCtor; webkitSpeechRecognition?: RecognitionCtor };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition;
}

export const canListen = (): boolean => !!recognitionCtor();

export function createRecognizer(): Recognition | null {
  const Ctor = recognitionCtor();
  if (!Ctor) return null;
  const r = new Ctor();
  r.lang = 'en-IN';
  r.continuous = true;
  r.interimResults = true;
  return r;
}

export interface SpeakHandlers {
  onStart?: () => void;
  onEnd?: () => void;
  /** The browser refused to speak because the page has not been clicked yet. */
  onBlocked?: () => void;
}

let current: SpeechSynthesisUtterance | null = null;

export function stopSpeaking() {
  current = null;
  if (canSpeak()) window.speechSynthesis.cancel();
}

export function speak(text: string, handlers: SpeakHandlers = {}) {
  if (!canSpeak() || !text) return;
  const synth = window.speechSynthesis;
  synth.cancel();
  const u = new SpeechSynthesisUtterance(text);
  const voices = synth.getVoices();
  const voice =
    voices.find((v) => /^en[-_](IN|GB|US)/i.test(v.lang) && /natural|google|online/i.test(v.name)) ??
    voices.find((v) => v.lang.toLowerCase().startsWith('en'));
  if (voice) {
    u.voice = voice;
    u.lang = voice.lang;
  } else {
    u.lang = 'en-US';
  }
  u.rate = 0.98;
  // An older sentence being cut off must not switch the robot's mouth off for the new one.
  u.onstart = () => current === u && handlers.onStart?.();
  u.onend = () => current === u && handlers.onEnd?.();
  u.onerror = (e) => {
    if (current !== u) return;
    if (e.error === 'not-allowed') handlers.onBlocked?.();
    else handlers.onEnd?.();
  };
  current = u;
  synth.speak(u);
}

export function readVoicePref(): boolean {
  try {
    return localStorage.getItem('mm-voice') !== 'off';
  } catch {
    return true;
  }
}

export function saveVoicePref(on: boolean) {
  try {
    localStorage.setItem('mm-voice', on ? 'on' : 'off');
  } catch {
    // Not saving is fine.
  }
}

export function micMessage(error: string): string {
  if (error === 'not-allowed' || error === 'service-not-allowed') {
    return 'The microphone is blocked. Click the lock icon in the address bar and allow it.';
  }
  if (error === 'no-speech') return 'I did not hear anything. Press the mic and try again.';
  if (error === 'network') return 'Voice typing needs an internet connection in Chrome.';
  if (error === 'aborted') return '';
  return 'Voice typing stopped. You can keep typing instead.';
}