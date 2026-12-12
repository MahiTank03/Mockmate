import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import SignupPage from './SignupPage';

function setup() {
  render(<MemoryRouter><SignupPage /></MemoryRouter>);
}

describe('SignupPage', () => {
  it('shows the email error from the mockup when the domain is missing', async () => {
    setup();
    await userEvent.type(screen.getByLabelText('Email address'), 'aarav@example');
    await userEvent.tab();
    expect(screen.getByText('Enter a full email, like you@example.com')).toBeInTheDocument();
  });

  it('does not send the form when it is incomplete', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch');
    setup();
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }));
    expect(fetchSpy).not.toHaveBeenCalled();
    expect(screen.getByText('Enter your email address.')).toBeInTheDocument();
    expect(screen.getByText('Use at least 10 characters.')).toBeInTheDocument();
  });

  it('can show and hide the password', async () => {
    setup();
    const input = screen.getByLabelText('Password');
    expect(input).toHaveAttribute('type', 'password');
    await userEvent.click(screen.getByRole('button', { name: 'Show password' }));
    expect(input).toHaveAttribute('type', 'text');
  });
});