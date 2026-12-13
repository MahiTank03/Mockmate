import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ApiError } from '../../lib/api/client';
import * as resumes from '../../lib/api/resumes';
import { ResumeStep } from './ResumeStep';

vi.mock('../../lib/api/resumes', async () => {
  const actual = await vi.importActual<typeof import('../../lib/api/resumes')>('../../lib/api/resumes');
  return { ...actual, fetchCurrentResume: vi.fn(), uploadResume: vi.fn() };
});

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const finishedMe = {
  id: '1',
  email: 'mahi@example.com',
  displayName: 'Mahi Tank',
  role: 'student',
  targetRole: 'Backend developer',
  experienceLevel: 'student',
  difficulty: 'intermediate',
  onboardingStep: 4,
  aiConsentGiven: true,
  researchConsent: false,
};

const savedResume = { id: 'r1', parseStatus: 'pending', confirmed: false };

function setup() {
  const onBack = vi.fn();
  const onFinished = vi.fn();
  render(<ResumeStep onBack={onBack} onFinished={onFinished} />);
  return { onBack, onFinished };
}

function chooseFile(file: File) {
  fireEvent.change(screen.getByLabelText('Resume PDF file'), { target: { files: [file] } });
}

const pdf = () => new File(['%PDF-1.7 hello'], 'mahi-resume.pdf', { type: 'application/pdf' });

async function waitUntilLoaded() {
  await waitFor(() => expect(screen.getByLabelText('Resume PDF file')).toBeEnabled());
}

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(resumes.fetchCurrentResume).mockResolvedValue(null);
});

afterEach(() => vi.restoreAllMocks());

describe('ResumeStep', () => {
  it('starts with the dropzone, a Skip button and a disabled Continue', async () => {
    setup();
    await waitUntilLoaded();
    expect(screen.getByRole('heading', { name: 'Upload your resume' })).toBeInTheDocument();
    expect(screen.getByText(/drop your pdf here/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /skip for now/i })).toBeEnabled();
    expect(screen.getByRole('button', { name: /continue/i })).toBeDisabled();
  });

  it('rejects a file that is not a PDF without uploading it', async () => {
    setup();
    await waitUntilLoaded();
    chooseFile(new File(['hi'], 'notes.txt', { type: 'text/plain' }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/isn't a PDF/);
    expect(resumes.uploadResume).not.toHaveBeenCalled();
  });

  it('rejects a file over 5 MB without uploading it', async () => {
    setup();
    await waitUntilLoaded();
    chooseFile(new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'big.pdf', { type: 'application/pdf' }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/over 5 MB/);
    expect(resumes.uploadResume).not.toHaveBeenCalled();
  });

  it('shows live progress and then the uploaded state', async () => {
    let progress: (percent: number) => void = () => {};
    let finishUpload: (resume: resumes.ResumeInfo) => void = () => {};
    vi.mocked(resumes.uploadResume).mockImplementation((...args) => {
      progress = args[1];
      return new Promise((resolve) => {
        finishUpload = resolve;
      });
    });

    setup();
    await waitUntilLoaded();
    chooseFile(pdf());

    const bar = await screen.findByRole('progressbar');
    expect(screen.getByText('mahi-resume.pdf')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /skip for now/i })).toBeDisabled();

    act(() => progress(40));
    expect(bar).toHaveAttribute('aria-valuenow', '40');
    expect(screen.getByText('Uploading...')).toBeInTheDocument();

    act(() => progress(100));
    expect(screen.getByText('Reading your resume...')).toBeInTheDocument();

    act(() => finishUpload(savedResume));
    expect(await screen.findByText(/uploaded\. upload another pdf/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /continue/i })).toBeEnabled();
    expect(screen.queryByRole('button', { name: /skip for now/i })).not.toBeInTheDocument();
  });

  it('shows the server message when the upload is rejected, and keeps Continue disabled', async () => {
    vi.mocked(resumes.uploadResume).mockRejectedValue(
      new ApiError(422, 'scanned_pdf', 'We could not find text in that PDF. It looks like a scan.'),
    );
    setup();
    await waitUntilLoaded();
    chooseFile(pdf());

    expect(await screen.findByRole('alert')).toHaveTextContent(/looks like a scan/i);
    expect(screen.getByRole('button', { name: /continue/i })).toBeDisabled();
    expect(screen.getByRole('button', { name: /skip for now/i })).toBeEnabled();
  });

  it('shows a resume that was uploaded earlier and lets the user continue', async () => {
    vi.mocked(resumes.fetchCurrentResume).mockResolvedValue(savedResume);
    setup();
    expect(await screen.findByText('Your resume')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByRole('button', { name: /continue/i })).toBeEnabled());
  });

  it('finishes onboarding when Continue is clicked', async () => {
    vi.mocked(resumes.fetchCurrentResume).mockResolvedValue(savedResume);
    const spy = vi.spyOn(globalThis, 'fetch').mockImplementation(async () => json(200, finishedMe));
    const { onFinished } = setup();

    await screen.findByText('Your resume');
    await waitFor(() => expect(screen.getByRole('button', { name: /continue/i })).toBeEnabled());
    await userEvent.click(screen.getByRole('button', { name: /continue/i }));

    await waitFor(() => expect(onFinished).toHaveBeenCalledWith(expect.objectContaining({ onboardingStep: 4 })));
    expect(spy.mock.calls[0]?.[0]).toMatch(/\/me\/onboarding\/finish$/);
    expect(spy.mock.calls[0]?.[1]?.method).toBe('POST');
  });

  it('lets the user skip the upload and still finish onboarding', async () => {
    const spy = vi.spyOn(globalThis, 'fetch').mockImplementation(async () => json(200, finishedMe));
    const { onFinished } = setup();

    await waitUntilLoaded();
    await userEvent.click(screen.getByRole('button', { name: /skip for now/i }));

    await waitFor(() => expect(onFinished).toHaveBeenCalledTimes(1));
    expect(spy).toHaveBeenCalledTimes(1);
    expect(resumes.uploadResume).not.toHaveBeenCalled();
  });

  it('goes back to the previous step', async () => {
    const { onBack } = setup();
    await waitUntilLoaded();
    await userEvent.click(screen.getByRole('button', { name: 'Back' }));
    expect(onBack).toHaveBeenCalledTimes(1);
  });
});
