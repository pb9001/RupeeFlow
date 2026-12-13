import { ArrowRight, ChevronDown } from 'lucide-react'
import { Link } from 'react-router-dom'
import { DashboardPreview } from './DashboardPreview'
import { Features, Personalization, HowItWorks, Privacy } from './LandingSections'

function RegisterLink() {
  return <Link to="/register" className="button button--primary">Get Started for Free <ArrowRight size={17} /></Link>
}

export function LandingPage() {
  return <>
    <section className="landing-hero"><div className="public-width hero-grid">
      <div className="hero-copy"><p className="brand-tag"><span />Every rupee matters.</p>
        <h1>Take control<br /> of your <em>money</em>.</h1>
        <p className="hero-description">Track your expenses, build better saving habits and achieve your financial goals — all in one place.</p>
        <div className="hero-actions"><RegisterLink /><Link className="button button--secondary" to="/features">Explore Features <ChevronDown size={16} /></Link></div>
      </div><DashboardPreview />
    </div></section>
    <Features /><Personalization /><HowItWorks /><Privacy />
    <section className="public-width closing-cta"><div><h2>Your financial journey starts here.</h2><p>Start with today’s expenses and build a saving habit that lasts.</p></div><RegisterLink /></section>
  </>
}
