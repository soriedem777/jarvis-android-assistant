import { getApp, getApps, initializeApp } from 'firebase/app';
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signOut,
  User,
} from 'firebase/auth';
import firebaseConfig from '../../firebase-applet-config.json';

export const CALENDAR_READONLY_SCOPE = 'https://www.googleapis.com/auth/calendar.events.readonly';

const app = getApps().length > 0 ? getApp() : initializeApp(firebaseConfig);
const auth = getAuth(app);

// Token OAuth do Google mantido exclusivamente em memória JavaScript (nunca em localStorage/sessionStorage).
let cachedAccessToken: string | null = null;
let cachedTokenExpiresAt = 0;

function createCalendarReadonlyProvider(forceConsent = false): GoogleAuthProvider {
  const provider = new GoogleAuthProvider();
  provider.addScope(CALENDAR_READONLY_SCOPE);
  provider.setCustomParameters({
    prompt: forceConsent ? 'consent select_account' : 'select_account',
  });
  return provider;
}

export function getCalendarTimeZone(): string {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'America/Sao_Paulo';
  } catch {
    return 'America/Sao_Paulo';
  }
}

export function getCalendarAccessToken(): string | null {
  if (!cachedAccessToken) return null;
  if (cachedTokenExpiresAt > 0 && Date.now() >= cachedTokenExpiresAt - 30_000) {
    return null;
  }
  return cachedAccessToken;
}

export function clearCachedCalendarToken(): void {
  cachedAccessToken = null;
  cachedTokenExpiresAt = 0;
}

export function subscribeCalendarAuthUser(
  callback: (user: User | null, hasMemoryToken: boolean) => void
): () => void {
  return onAuthStateChanged(auth, (user) => {
    if (!user) {
      clearCachedCalendarToken();
    }
    callback(user, Boolean(getCalendarAccessToken()));
  });
}

export async function connectGoogleCalendar(): Promise<{
  email: string | null;
  displayName: string | null;
  hasToken: boolean;
}> {
  const provider = createCalendarReadonlyProvider(true);
  const result = await signInWithPopup(auth, provider);
  const credential = GoogleAuthProvider.credentialFromResult(result);

  if (!credential?.accessToken) {
    throw new Error('O Google não retornou um token de leitura para o Google Agenda.');
  }

  cachedAccessToken = credential.accessToken;
  // Tokens OAuth de navegador expiram em ~1h
  cachedTokenExpiresAt = Date.now() + 55 * 60 * 1000;

  return {
    email: result.user?.email || null,
    displayName: result.user?.displayName || null,
    hasToken: true,
  };
}

export async function disconnectGoogleCalendar(): Promise<void> {
  const token = cachedAccessToken;
  clearCachedCalendarToken();
  try {
    if (token) {
      await fetch('/api/calendar/oauth/revoke', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({}),
      });
    }
  } catch {
    // Mesmo sem rede, token em memória e sessão Firebase são encerrados
  }
  await signOut(auth).catch(() => {});
}
