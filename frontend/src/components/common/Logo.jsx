import mark from '../../assets/logos/rupeeflow-icon.svg'

export function Logo({ iconOnly = false }) {
  return <span className="logo"><img src={mark} alt={iconOnly ? 'RupeeFlow' : ''} />{!iconOnly && 'RupeeFlow'}</span>
}
