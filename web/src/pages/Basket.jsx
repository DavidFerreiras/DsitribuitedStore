import { Link } from 'react-router-dom'
import ProductArt from '../components/ProductArt'
import Quantity from '../components/Quantity'
import { euros, sum } from '../format'
import { useShop } from '../state'

export default function Basket() {
  const { lines, count, setQuantity, catalog } = useShop()
  if (!lines.length) {
    return (
      <div className="wrap notice">
        <h1>O teu cesto está vazio</h1>
        {catalog.status === 'error' ? <p>Não conseguimos carregar os produtos. Tenta daqui a pouco.</p> : <Link className="button" to="/">Ver produtos</Link>}
      </div>
    )
  }
  const short = lines.filter((l) => l.quantity > l.available)
  return (
    <div className="wrap two-columns">
      <section>
        <h1>Cesto</h1>
        <ul className="lines">
          {lines.map((l) => (
            <li key={l.sku}>
              <Link to={`/produto/${l.sku}`} className="line-art" aria-hidden="true" tabIndex={-1}><ProductArt name={l.name} /></Link>
              <div>
                <Link to={`/produto/${l.sku}`}>{l.name}</Link>
                <small>{euros(l.price)} por unidade</small>
                {l.quantity > l.available && <p className="error">{l.available > 0 ? `Só temos ${l.available} num mesmo local. Reduz a quantidade.` : 'Esgotou entretanto. Remove-o para continuar.'}</p>}
                <div className="line-actions">
                  <Quantity value={l.quantity} available={l.available} onChange={(n) => setQuantity(l.sku, n)} />
                  <button className="link" onClick={() => setQuantity(l.sku, 0)} aria-label={`Remover ${l.name}`}>Remover</button>
                </div>
              </div>
              <strong>{euros(sum([l]))}</strong>
            </li>
          ))}
        </ul>
      </section>
      <aside className="summary">
        <p>{count} {count === 1 ? 'artigo' : 'artigos'}</p>
        <p className="total"><span>Total</span><strong>{euros(sum(lines))}</strong></p>
        <small>IVA incluído</small>
        {short.length ? <button disabled>Finalizar compra</button> : <Link className="button" to="/checkout">Finalizar compra</Link>}
      </aside>
    </div>
  )
}
