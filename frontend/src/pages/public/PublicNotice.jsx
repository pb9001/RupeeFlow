import { Link } from 'react-router-dom'

const notices = {
  privacy: ['Privacy information', 'RupeeFlow is a project application. It stores account details and the financial records you enter, and does not connect to banks or payment gateways.'],
  missing: ['Page not found', 'We couldn’t find the page you requested.'],
}

export function PublicNotice({ page }) {
  const [title, text] = notices[page]
  if (page === 'privacy') return <section className="public-width notice privacy-notice"><h1>{title}</h1>
    <p>{text}</p>
    <h2>Account information</h2><p>RupeeFlow stores the name and email address used to register, account role and account status.</p>
    <h2>Financial information</h2><p>Transactions, categories, budgets, savings goals, challenges, bills, splits and related records are stored because you enter or create them in the application.</p>
    <h2>Expected income</h2><p>Income-source expected amounts are planning information. They are not presented as received income.</p>
    <h2>Authentication and sessions</h2><p>Authentication uses bearer JWT access tokens and rotating refresh tokens. The current frontend keeps these values in memory for the active browser tab. Reloading or opening a new tab requires signing in again. Theme preference is stored locally in browser storage.</p>
    <h2>Administrative access</h2><p>Administrator accounts can view aggregate platform counts and manage supported default categories and account statuses. The admin interface does not expose individual financial records.</p>
    <h2>External connections</h2><p>This project does not connect to bank accounts, UPI, payment processors or push/SMS/email notification providers. Password-recovery email delivery is not configured.</p>
    <h2>Account deletion</h2><p>Where the account-deletion endpoint is used, it marks the account inactive and revokes active refresh tokens through the backend. This project privacy page does not establish a production data-retention or deletion policy.</p>
    <p className="privacy-review">This is project privacy information for review before public production deployment. It does not provide legal, regulatory or security guarantees.</p>
    <Link to="/" className="button button--secondary">Back to home</Link></section>
  return <section className="public-width notice"><h1>{title}</h1><p>{text}</p><Link to="/" className="button button--secondary">Back to home</Link></section>
}
