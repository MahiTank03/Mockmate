/** One place for every call to the backend. Turns error replies into ApiError. */
export class ApiError extends Error {
  status: number;
  code: string;
  field: string | null;

  constructor(status: number, code: string, message: string, field: string | null = null) {
    super(message);
    this.status = status;
    this.code = code;
    this.field = field;
  }
}

/** Sent on the window when the server says the login has run out, so the app can send the person to the login page. */
export const SESSION_EXPIRED_EVENT = 'mockmate:session-expired';

interface ErrorBody {
  error?: { code?: string; message?: string; field?: string | null };
}

export async function api<T>(path: string, options: { method?: string; body?: unknown } = {}): Promise<T> {
  let res: Response;
  try {
    res = await fetch(`/api/v1${path}`, {
      method: options.method ?? 'GET',
      headers: options.body !== undefined ? { 'Content-Type': 'application/json' } : undefined,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
      credentials: 'include',
    });
  } catch {
    throw new ApiError(0, 'network_error', "Can't reach MockMate. Check your connection and try again.");
  }

  if (res.ok) {
    return res.status === 204 ? (undefined as T) : ((await res.json()) as T);
  }

  let body: ErrorBody = {};
  try {
    body = (await res.json()) as ErrorBody;
  } catch {
    // reply wasn't JSON; fall back to a generic message
  }
  // A wrong password is also a 401, but it has its own code, so only "unauthorized" means the login ran out.
  if (res.status === 401 && body.error?.code === 'unauthorized') {
    window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
  }
  throw new ApiError(
    res.status,
    body.error?.code ?? 'unknown_error',
    body.error?.message ?? 'Something went wrong. Try again.',
    body.error?.field ?? null,
  );
}