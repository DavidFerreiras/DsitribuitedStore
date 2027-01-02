import { euros } from '../format'

/** Large euros and small cents, as on a shelf label. */
export default function Price({ value, size }) {
  const [whole, cents] = value.toFixed(2).split('.')
  return (
    <span className={`price ${size || ''}`}>
      <span aria-hidden="true">{whole}<sup>,{cents} €</sup></span>
      <span className="sr-only">{euros(value)}</span>
    </span>
  )
}
