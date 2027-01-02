export const MAX_PER_ORDER = 10

export default function Quantity({ value, available, onChange, label = 'Quantidade' }) {
  const max = Math.max(value, Math.min(MAX_PER_ORDER, Math.floor(available)))
  return (
    <label className="quantity">
      <span>{label}</span>
      <select value={value} onChange={(e) => onChange(Number(e.target.value))}>
        {Array.from({ length: max }, (_, i) => <option key={i + 1}>{i + 1}</option>)}
      </select>
    </label>
  )
}
