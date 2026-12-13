import { Check, Lightbulb } from 'lucide-react'
import { occupations } from './occupations'

export function RecommendationsStep({ occupation, recommendations }) {
  const seen = new Set()
  const suggestions = [...recommendations, ...occupations[occupation].suggestions].filter(item => {
    const key = item.trim().toLowerCase().replace(/^saving challenge$/, 'saving challenges').replace(/^savings goal$/, 'savings goals')
    if (!key || seen.has(key)) return false
    seen.add(key)
    return true
  })
  return <>
    <ul className="wizard-tips">{suggestions.map(text => <li key={text}><Check size={16} />{text}</li>)}</ul>
    <div className="wizard-note"><Lightbulb size={19} /><p>All features are available to you. You can change your recommendations later by updating your financial profile.</p></div>
  </>
}
