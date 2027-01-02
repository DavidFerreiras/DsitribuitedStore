const money = new Intl.NumberFormat('pt-PT', { style: 'currency', currency: 'EUR' })
const date = new Intl.DateTimeFormat('pt-PT', { dateStyle: 'long', timeStyle: 'short' })

export const euros = (value) => money.format(value)
export const day = (iso) => date.format(new Date(iso))
/** Adds in cents, because 0.1 + 0.2 isn't 0.3. */
export const sum = (lines) => lines.reduce((total, l) => total + Math.round(l.price * 100) * l.quantity, 0) / 100

export const CATEGORIES = [
  { id: 't-shirts', label: 'T-shirts', kind: 'tee', match: /tee/i },
  { id: 'calcas', label: 'Calças de ganga', kind: 'jeans', match: /jeans/i },
  { id: 'tenis', label: 'Ténis', kind: 'sneaker', match: /sneaker/i },
]
export const categoryOf = (name) => CATEGORIES.find((c) => c.match.test(name))

export const placeName = (code, name) => (code === 'HQ' ? 'Armazém central' : name || `Loja ${code}`)
