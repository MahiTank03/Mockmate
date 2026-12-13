import { FinalCta, PrivacySection } from '../components/landing/ClosingSections';
import { ClaimsShowcase, HowItWorks, Rounds, ScoresShowcase, Statement } from '../components/landing/FeatureSections';
import { HeroSection } from '../components/landing/HeroSection';
import { LandingFooter } from '../components/landing/LandingFooter';
import { LandingNav } from '../components/landing/LandingNav';

export default function LandingPage() {
  return (
    <div className="min-h-screen bg-bg">
      <LandingNav />
      <main>
        <HeroSection />
        <Statement />
        <HowItWorks />
        <ClaimsShowcase />
        <Rounds />
        <ScoresShowcase />
        <PrivacySection />
        <FinalCta />
      </main>
      <LandingFooter />
    </div>
  );
}