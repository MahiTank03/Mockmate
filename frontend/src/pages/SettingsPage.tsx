import { DangerZone } from '../components/settings/DangerZone';
import { PrivacyCard } from '../components/settings/PrivacyCard';
import { ProfileCard } from '../components/settings/ProfileCard';

export default function SettingsPage() {
  return (
    <div className="space-y-6 motion-safe:animate-fade-up">
      <h1 className="sr-only">Settings</h1>
      <div className="grid gap-6 lg:grid-cols-2">
        <ProfileCard />
        <PrivacyCard />
      </div>
      <DangerZone />
    </div>
  );
}