import { Link } from 'react-router-dom';

export default function ComingSoon({ title }: { title: string }) {
  return (
    <main className="grid min-h-screen place-items-center px-6 text-center">
      <div>
        <h1 className="text-4xl font-medium tracking-heading">{title}</h1>
        <p className="mt-3 text-ink-secondary">This screen isn’t built yet.</p>
        <Link to="/signup" className="mt-6 inline-block font-semibold text-primary hover:text-primary-hover">
          Back to sign up
        </Link>
      </div>
    </main>
  );
}