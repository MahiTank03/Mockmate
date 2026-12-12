import { LogOut } from 'lucide-react';
import { useAuth } from '../auth/AuthContext';
import { Button } from '../components/ui/Button';

/** Stand-in until the real dashboard is built. Proves login, the cookie and /me all work. */
export default function DashboardPlaceholder() {
  const { user, logout } = useAuth();
  return (
    <main className="grid min-h-screen place-items-center px-6 text-center">
      <div>
        <h1 className="text-5xl font-light tracking-display">
          Welcome, <span className="text-primary">{user?.displayName ?? user?.email}</span>
        </h1>
        <p className="mt-4 text-ink-secondary">You’re logged in. The real dashboard is coming soon.</p>
        <Button variant="secondary" className="mt-8" icon={<LogOut className="size-4" aria-hidden />} onClick={() => void logout()}>
          Log out
        </Button>
      </div>
    </main>
  );
}