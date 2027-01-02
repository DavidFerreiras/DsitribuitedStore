import { useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { api } from '../api'
import { euros, placeName, sum } from '../format'
import { useShop } from '../state'
import { Field } from './Account'

/** What happened to an order that didn't complete, in words that help the customer. */
export function reason(detail = '') {
  if (detail?.startsWith('Not enough stock')) return 'Um dos produtos esgotou antes de conseguirmos reservá-lo.'
  if (detail?.startsWith('Payment')) return 'O pagamento não foi aceite. Confirma o número e o limite do cartão.'
  return 'Não conseguimos confirmar o stock com as lojas. Tenta daqui a pouco.'
}

const cardFormat = (text) => text.replace(/\D/g, '').slice(0, 16).replace(/(.{4})(?=.)/g, '$1-')

export default function Checkout() {
  const { session, signOut, lines, clear, loadCatalog } = useShop()
  const [card, setCard] = useState('')
  const [address, setAddress] = useState(session?.customer.address || '')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [done, setDone] = useState(null)

  if (done) {
    return (
      <div className="wrap narrow">
        <h1>Encomenda confirmada</h1>
        <div className="panel">
          <p>Pagaste {euros(done.total)}. Enviamos para {done.address}.</p>
          <ul className="sources">
            {done.allocations.map((a) => <li key={a.sku}>{a.quantity} × {done.names[a.sku]} <span>sai de {placeName(a.storeCode)}</span></li>)}
          </ul>
          <small>Número da encomenda: {done.transactionId}</small>
        </div>
        <p className="row"><Link className="button" to="/encomendas">Ver encomendas</Link><Link to="/">Continuar a comprar</Link></p>
      </div>
    )
  }
  if (!session) return <Navigate to="/entrar?para=/checkout" replace />
  if (!lines.length) return <Navigate to="/cesto" replace />

  async function pay(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    const total = sum(lines)
    const names = Object.fromEntries(lines.map((l) => [l.sku, l.name]))
    try {
      const result = await api.order(session.token, {
        cardid: card,
        deliveryAddress: address.trim(),
        itemList: lines.map((l) => ({ sku: l.sku, quantity: l.quantity })),
      })
      setDone({ ...result, total, names, address: address.trim() })
      clear()
    } catch (failure) {
      if (failure.status === 401) return signOut()
      if (failure.body?.sagaState === 'ERROR') setError(`${reason(failure.body.detail)} Não te cobrámos nada.`)
      else if (failure.body?.sagaState) setError('A encomenda não foi concluída e estamos a anulá-la. Se algo foi cobrado, será devolvido. Acompanha em Encomendas.')
      else if (failure.status === 503 || failure.status === 400) setError('Não conseguimos iniciar a encomenda. Não te cobrámos nada. Tenta daqui a pouco.')
      else setError('Perdemos a ligação antes de saber o resultado. Vê em Encomendas se ficou registada antes de tentares de novo.')
      setBusy(false)
    }
    loadCatalog()
  }

  return (
    <form className="wrap two-columns" onSubmit={pay}>
      <section>
        <h1>Finalizar compra</h1>
        <fieldset className="panel" disabled={busy}>
          <legend>Entrega</legend>
          <Field label="Morada" name="address" autoComplete="street-address" required value={address} onChange={(e) => setAddress(e.target.value)} />
        </fieldset>
        <fieldset className="panel" disabled={busy}>
          <legend>Pagamento</legend>
          <Field label="Número do cartão" name="card" inputMode="numeric" autoComplete="off" required pattern="\d{4}-\d{4}-\d{4}-\d{4}" title="16 algarismos" placeholder="0000-0000-0000-0000" value={card} onChange={(e) => setCard(cardFormat(e.target.value))} />
          <details>
            <summary>Cartões de teste</summary>
            <p>Esta loja é uma demonstração: usa um destes, nunca um cartão verdadeiro.</p>
            <ul className="cards">
              {[['5115-5134-5964-0280', 'limite 1500 €'], ['4003-9410-7938-2960', 'limite 500 €'], ['5112-4872-3228-9994', 'limite 100 €']].map(([number, limit]) => (
                <li key={number}><button type="button" className="link" onClick={() => setCard(number)}>{number}</button> {limit}</li>
              ))}
            </ul>
          </details>
        </fieldset>
      </section>
      <aside className="summary">
        <h2>Resumo</h2>
        <ul>{lines.map((l) => <li key={l.sku}><span>{l.quantity} × {l.name}</span><span>{euros(sum([l]))}</span></li>)}</ul>
        <p className="total"><span>Total</span><strong>{euros(sum(lines))}</strong></p>
        <small>IVA incluído</small>
        {error && <p className="error" role="alert">{error}</p>}
        <button disabled={busy}>{busy ? 'A reservar e a pagar…' : `Pagar ${euros(sum(lines))}`}</button>
        {busy && <small role="status">Pode demorar até 30 segundos. Não feches a página.</small>}
      </aside>
    </form>
  )
}
