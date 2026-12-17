import { useEffect } from 'react';
import { FinalCta, PrivacySection } from '../components/landing/ClosingSections';
import { ClaimsShowcase, HowItWorks, Rounds, ScoresShowcase, Statement } from '../components/landing/FeatureSections';
import { HeroSection } from '../components/landing/HeroSection';
import { LandingFooter } from '../components/landing/LandingFooter';
import { LandingNav } from '../components/landing/LandingNav';

export default function LandingPage() {
  // The sections don't exist yet when the browser first reads the address, so scroll after they appear.
  useEffect(() => {
    const id = window.location.hash.slice(1);
    if (id) document.getElementById(id)?.scrollIntoView?.();
  }, []);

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