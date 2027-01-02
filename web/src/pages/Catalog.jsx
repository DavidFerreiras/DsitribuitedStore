import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import Price from '../components/Price'
import ProductArt from '../components/ProductArt'
import Stock from '../components/Stock'
import { CATEGORIES, categoryOf, euros } from '../format'
import { useShop } from '../state'

const PRICES = [
  { id: 'ate-20', label: 'Até 20 €', test: (p) => p <= 20 },
  { id: '20-60', label: '20 € a 60 €', test: (p) => p > 20 && p <= 60 },
  { id: 'mais-60', label: 'Mais de 60 €', test: (p) => p > 60 },
]
const ORDERS = {
  nome: ['Nome', (a, b) => a.name.localeCompare(b.name, 'pt')],
  'preco-asc': ['Preço mais baixo', (a, b) => a.price - b.price],
  'preco-desc': ['Preço mais alto', (a, b) => b.price - a.price],
}
const plain = (text) => text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase()

/** A wall of tiles, like the façades: some of them are the products. */
function TileWall({ products }) {
  const cheapest = (kind) => products.filter((p) => categoryOf(p.name)?.kind === kind).sort((a, b) => a.price - b.price)[0]
  const spots = { 2: 'tee', 6: 'sneaker', 9: 'jeans' }
  return (
    <div className="wall">
      {Array.from({ length: 12 }, (_, i) => {
        const product = spots[i] && cheapest(spots[i])
        if (!product) return <span key={i} className="tile" />
        const category = categoryOf(product.name)
        return (
          <Link key={i} className="tile tile-product" to={`/?categoria=${category.id}`}>
            <ProductArt name={product.name} />
            <span>{category.label} desde {euros(product.price)}</span>
          </Link>
        )
      })}
    </div>
  )
}

export default function Catalog() {
  const { catalog, loadCatalog, add } = useShop()
  const [params, setParams] = useSearchParams()
  const [added, setAdded] = useState(null)
  const q = params.get('q') || ''
  const category = params.get('categoria') || ''
  const price = params.get('preco') || ''
  const order = ORDERS[params.get('ordem')] ? params.get('ordem') : 'nome'
  const inStock = params.get('stock') === '1'
  const filtered = Boolean(q || category || price || inStock)

  function set(name, value) {
    const next = new URLSearchParams(params)
    value ? next.set(name, value) : next.delete(name)
    setParams(next, { replace: true })
  }

  const products = catalog.products
    .filter((p) => !category || categoryOf(p.name)?.id === category)
    .filter((p) => plain(`${p.name} ${p.description || ''} ${categoryOf(p.name)?.label || ''}`).includes(plain(q)))
    .filter((p) => !price || PRICES.find((r) => r.id === price)?.test(p.price))
    .filter((p) => !inStock || p.available > 0)
    .sort(ORDERS[order][1])

  return (
    <>
      {!filtered && (
        <section className="hero">
          <div className="wrap hero-inner">
            <div>
              <h1>Roupa para todos os dias, das nossas lojas para a tua casa</h1>
              <p>Encomenda online e enviamos do armazém central. Se lá já não houver, sai da loja do Chiado ou do Porto.</p>
            </div>
            <TileWall products={catalog.products} />
          </div>
        </section>
      )}
      <div className="wrap catalog">
        <aside className="filters" aria-label="Filtros">
          <fieldset>
            <legend>Categoria</legend>
            {[{ id: '', label: 'Todas' }, ...CATEGORIES].map((c) => (
              <label key={c.id}><input type="radio" name="categoria" checked={category === c.id} onChange={() => set('categoria', c.id)} />{c.label}</label>
            ))}
          </fieldset>
          <fieldset>
            <legend>Preço</legend>
            {[{ id: '', label: 'Qualquer preço' }, ...PRICES].map((r) => (
              <label key={r.id}><input type="radio" name="preco" checked={price === r.id} onChange={() => set('preco', r.id)} />{r.label}</label>
            ))}
          </fieldset>
          <fieldset>
            <legend>Disponibilidade</legend>
            <label><input type="checkbox" checked={inStock} onChange={(e) => set('stock', e.target.checked ? '1' : '')} />Só em stock</label>
          </fieldset>
        </aside>
        <section className="results">
          <div className="toolbar">
            <h2>{q ? `Resultados para “${q}”` : CATEGORIES.find((c) => c.id === category)?.label || 'Todos os produtos'}</h2>
            {catalog.status === 'ready' && <span>{products.length} {products.length === 1 ? 'produto' : 'produtos'}</span>}
            <label>Ordenar por{' '}
              <select value={order} onChange={(e) => set('ordem', e.target.value)}>
                {Object.entries(ORDERS).map(([id, [label]]) => <option key={id} value={id}>{label}</option>)}
              </select>
            </label>
          </div>
          {catalog.status === 'loading' && <p className="notice" role="status">A carregar os produtos…</p>}
          {catalog.status === 'error' && (
            <div className="notice"><p>Não conseguimos carregar os produtos. Se a loja acabou de arrancar, aparecem dentro de um minuto.</p><button className="secondary" onClick={loadCatalog}>Tentar novamente</button></div>
          )}
          {catalog.status === 'ready' && catalog.products.length === 0 && (
            <p className="notice" role="status">A loja está a arrancar. Os produtos aparecem aqui dentro de momentos.</p>
          )}
          {catalog.products.length > 0 && products.length === 0 && (
            <div className="notice"><p>Nenhum produto corresponde à pesquisa.</p><Link to="/">Ver todos os produtos</Link></div>
          )}
          <ul className="shelf">
            {products.map((p) => (
              <li key={p.sku}>
                <Link to={`/produto/${p.sku}`} className="shelf-link">
                  <span className="shelf-art"><ProductArt name={p.name} /></span>
                  <span className="shelf-name">{p.name}</span>
                </Link>
                <span className="shelf-description">{p.description}</span>
                <Price value={p.price} />
                <Stock available={p.available} />
                <button disabled={p.available <= 0} onClick={() => { add(p.sku); setAdded(p.sku) }} aria-label={`Adicionar ${p.name} ao cesto`}>
                  {added === p.sku ? 'Adicionado' : 'Adicionar ao cesto'}
                </button>
              </li>
            ))}
          </ul>
        </section>
      </div>
    </>
  )
}
