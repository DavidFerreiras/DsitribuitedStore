import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import Price from '../components/Price'
import ProductArt from '../components/ProductArt'
import Quantity from '../components/Quantity'
import Stock from '../components/Stock'
import { categoryOf, placeName } from '../format'
import { useShop } from '../state'

export default function Product() {
  const { sku } = useParams()
  const { catalog, add } = useShop()
  const navigate = useNavigate()
  const [quantity, setQuantity] = useState(1)
  const [added, setAdded] = useState(false)
  const [stores, setStores] = useState(null)
  const product = catalog.products.find((p) => p.sku === sku)

  useEffect(() => {
    setQuantity(1)
    setAdded(false)
    setStores(null)
    let current = true
    api.stores(sku).then((s) => current && setStores(s), () => current && setStores([]))
    return () => { current = false }
  }, [sku])

  if (!product) {
    return (
      <div className="wrap notice">
        {catalog.status === 'loading' ? <p role="status">A carregar o produto…</p> : <><p>Este produto não existe ou não é vendido online.</p><Link to="/">Ver todos os produtos</Link></>}
      </div>
    )
  }
  const category = categoryOf(product.name)

  return (
    <div className="wrap">
      <nav className="crumbs" aria-label="Localização">
        <Link to="/">Início</Link>{category && <Link to={`/?categoria=${category.id}`}>{category.label}</Link>}<span>{product.name}</span>
      </nav>
      <div className="product">
        <div className="product-art"><ProductArt name={product.name} title={product.name} /></div>
        <div className="product-info">
          <h1>{product.name}</h1>
          <p>{product.description}</p>
          <dl><dt>Referência</dt><dd>{product.sku}</dd>{category && <><dt>Categoria</dt><dd>{category.label}</dd></>}</dl>
          <h2>Disponibilidade por local</h2>
          {!stores && <p role="status">A consultar as lojas…</p>}
          {stores?.length === 0 && <p>Não conseguimos consultar as lojas neste momento.</p>}
          {stores?.length > 0 && (
            <table className="places">
              <tbody>
                {stores.map((s) => (
                  <tr key={s.storeCode}>
                    <th scope="row">{placeName(s.storeCode, s.storeName)}<small>{s.storeCode === 'HQ' ? 'Só envio' : 'Loja física'}</small></th>
                    <td><Stock available={s.qtyOnHand} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
        <aside className="buy">
          <Price value={product.price} size="large" />
          <small>IVA incluído</small>
          <Stock available={product.available} />
          {product.available > 0 && (
            <>
              <Quantity value={quantity} available={product.available} onChange={setQuantity} />
              <button onClick={() => { add(sku, quantity); setAdded(true) }}>Adicionar ao cesto</button>
              <button className="secondary" onClick={() => { add(sku, quantity); navigate('/checkout') }}>Comprar já</button>
              {added && <p className="done" role="status">Adicionado. <Link to="/cesto">Ver cesto</Link></p>}
            </>
          )}
        </aside>
      </div>
    </div>
  )
}
