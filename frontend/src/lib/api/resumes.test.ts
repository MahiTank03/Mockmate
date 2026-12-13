import { validateResumeFile } from './resumes';

describe('validateResumeFile', () => {
  it('accepts a normal PDF', () => {
    expect(validateResumeFile(new File(['%PDF-1.7 hello'], 'Mahi_Resume.PDF', { type: 'application/pdf' }))).toBeNull();
  });

  it('rejects a file that is not a PDF', () => {
    expect(validateResumeFile(new File(['hi'], 'notes.txt', { type: 'text/plain' }))).toMatch(/isn't a PDF/);
  });

  it('rejects an empty file', () => {
    expect(validateResumeFile(new File([], 'empty.pdf', { type: 'application/pdf' }))).toBe('That file is empty.');
  });

  it('rejects a file over 5 MB', () => {
    const big = new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'big.pdf', { type: 'application/pdf' });
    expect(validateResumeFile(big)).toBe('That file is over 5 MB.');
  });
});