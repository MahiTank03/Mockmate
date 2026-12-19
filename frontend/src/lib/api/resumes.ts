import { ApiError, api } from './client';

export const MAX_RESUME_MB = 5;

export interface ResumeInfo {
  id: string;
  parseStatus: string;
  confirmed: boolean;
}

/** A resume split into its parts. The same shape is used for what the AI found and what the student confirms. */
export interface ParsedResume {
  education: { college: string; degree: string; graduationYear: number | null };
  skills: string[];
  projects: { name: string; description: string; technologies: string[] }[];
  experience: string[];
  /** Parts the AI was unsure about, or left empty. */
  lowConfidence: string[];
}

export interface ResumeReview {
  id: string;
  parseStatus: string;
  confirmed: boolean;
  data: ParsedResume;
}

/** Quick checks in the browser. The server checks everything again, so this only saves a wasted upload. */
export function validateResumeFile(file: File): string | null {
  if (!file.name.toLowerCase().endsWith('.pdf')) {
    return "That file isn't a PDF. Upload a PDF resume.";
  }
  if (file.size === 0) {
    return 'That file is empty.';
  }
  if (file.size > MAX_RESUME_MB * 1024 * 1024) {
    return `That file is over ${MAX_RESUME_MB} MB.`;
  }
  return null;
}

/** The user's current resume, or null when they have not uploaded one. */
export async function fetchCurrentResume(): Promise<ResumeInfo | null> {
  try {
    return await api<ResumeInfo>('/resumes/current');
  } catch (err) {
    if (err instanceof ApiError && err.status === 404) return null;
    throw err;
  }
}

/** The current resume with what the AI found, or null when there is no resume. */
export async function fetchReview(): Promise<ResumeReview | null> {
  try {
    return await api<ResumeReview>('/resumes/current/review');
  } catch (err) {
    if (err instanceof ApiError && err.status === 404) return null;
    throw err;
  }
}

/** Asks the AI to read the uploaded PDF. Can take up to a minute. */
export function parseResume(id: string) {
  return api<ResumeReview>(`/resumes/${id}/parse`, { method: 'POST' });
}

/** Saves the student's corrected resume and marks it confirmed. */
export function confirmResume(id: string, data: ParsedResume) {
  return api<ResumeReview>(`/resumes/${id}`, { method: 'PUT', body: data });
}

/** Makes an empty resume with no file, for students who type their details in by hand. */
export function createManualResume() {
  return api<ResumeReview>('/resumes/manual', { method: 'POST' });
}

function toApiError(status: number, text: string): ApiError {
  try {
    const body = JSON.parse(text) as { error?: { code?: string; message?: string; field?: string | null } };
    return new ApiError(
      status,
      body.error?.code ?? 'unknown_error',
      body.error?.message ?? 'Something went wrong. Try again.',
      body.error?.field ?? null,
    );
  } catch {
    return new ApiError(status, 'unknown_error', 'Something went wrong. Try again.');
  }
}

/** Uploads the PDF and reports real progress (0 to 100). */
export function uploadResume(file: File, onProgress: (percent: number) => void): Promise<ResumeInfo> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open('POST', '/api/v1/resumes');
    xhr.withCredentials = true;

    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && event.total > 0) {
        onProgress(Math.min(100, Math.round((event.loaded / event.total) * 100)));
      }
    };
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        try {
          resolve(JSON.parse(xhr.responseText) as ResumeInfo);
        } catch {
          reject(new ApiError(xhr.status, 'bad_response', 'Something went wrong. Try again.'));
        }
        return;
      }
      reject(toApiError(xhr.status, xhr.responseText));
    };
    xhr.onerror = () =>
      reject(new ApiError(0, 'network_error', "Can't reach MockMate. Check your connection and try again."));

    const body = new FormData();
    body.append('file', file);
    xhr.send(body);
  });
}