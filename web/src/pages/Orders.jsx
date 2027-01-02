import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { api } from '../api'
import ProductArt from '../components/ProductArt'
import { day, euros } from '../format'
import { useShop } from '../state'
import { reason } from './Checkout'

const STATUS = {
  Success: ['Confirmada', 'ok'],
  Failed: ['Não concluída', 'bad'],
  Pending: ['A processar', 'wait'],
}

export default function Orders() {
  const { session, signOut } = useShop()
  const [orders, setOrders] = useState(null)
  const [error, setError] = useState(false)
  const token = session?.token

  const load = useCallback(() => {
    setError(false)
    api.orders(token).then(setOrders, (e) => (e.status === 401 ? signOut() : setError(true)))
  }, [token]) // eslint-disable-line
  useEffect(() => { if (token) load() }, [token, load])
  useEffect(() => {
    if (!orders?.some((o) => o.status === 'Pending')) return
    const timer = setTimeout(load, 5000)
    return () => clearTimeout(timer)
  }, [orders, load])

  if (!session) return <Navigate to="/entrar?para=/encomendas" replace />
  return (
    <div className="wrap medium">
      <h1>Encomendas</h1>
      {error && <div className="notice"><p>Não conseguimos carregar as encomendas.</p><button className="secondary" onClick={load}>Tentar novamente</button></div>}
      {!orders && !error && <p role="status">A carregar as encomendas…</p>}
      {orders?.length === 0 && <div className="notice"><p>Ainda não fizeste nenhuma encomenda.</p><Link className="button" to="/">Ver produtos</Link></div>}
      {orders?.map((o) => {
        const [label, tone] = STATUS[o.status]
        return (
          <article key={o.transactionId} className="order">
            <header>
              <div><small>Data</small>{day(o.createdAt)}</div>
              <div><small>Total</small>{euros(o.total)}</div>
              {o.deliveryAddress && <div><small>Morada</small>{o.deliveryAddress}</div>}
              <strong className={`badge ${tone}`}>{label}</strong>
            </header>
            {o.status === 'Failed' && <p>{reason(o.detail)} Não te cobrámos nada.</p>}
            {o.status === 'Pending' && <p>Estamos a terminar esta encomenda. Esta página atualiza-se sozinha.</p>}
            <ul>
              {o.items.map((i, n) => (
                <li key={n}><ProductArt name={i.name} /><Link to={`/produto/${i.sku}`}>{i.name}</Link><span>{i.quantity} × {euros(i.unitPrice)}</span></li>
              ))}
            </ul>
            <small>Número {o.transactionId}</small>
          </article>
        )
      })}
    </div>
  )
}
