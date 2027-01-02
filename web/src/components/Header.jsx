import { useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { CATEGORIES } from '../format'
import { useShop } from '../state'

export default function Header() {
  const { session, count } = useShop()
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const [text, setText] = useState('')
  const [category, setCategory] = useState('')
  useEffect(() => {
    setText(params.get('q') || '')
    setCategory(params.get('categoria') || '')
  }, [params])

  function search(e) {
    e.preventDefault()
    const query = new URLSearchParams()
    if (text.trim()) query.set('q', text.trim())
    if (category) query.set('categoria', category)
    navigate(`/?${query}`)
  }

  return (
    <header className="header">
      <div className="header-main wrap">
        <Link to="/" className="logo">
          <img src="/icon.svg" alt="" width="34" height="34" />
          <span>SIC Sales</span>
        </Link>
        <form className="search" role="search" onSubmit={search}>
          <select aria-label="Categoria" value={category} onChange={(e) => setCategory(e.target.value)}>
            <option value="">Tudo</option>
            {CATEGORIES.map((c) => <option key={c.id} value={c.id}>{c.label}</option>)}
          </select>
          <input type="search" aria-label="Pesquisar produtos" placeholder="Pesquisar produtos" value={text} onChange={(e) => setText(e.target.value)} />
          <button>Pesquisar</button>
        </form>
        <nav className="header-links" aria-label="Conta">
          <Link to={session ? '/conta' : '/entrar'}>
            <small>{session ? `Olá, ${session.customer.name.split(' ')[0]}` : 'Olá, inicia sessão'}</small>
            <span>A minha conta</span>
          </Link>
          <Link to="/encomendas">
            <small>Estado e histórico</small>
            <span>Encomendas</span>
          </Link>
          <Link to="/cesto" className="basket-link" aria-label={`Cesto, ${count} ${count === 1 ? 'artigo' : 'artigos'}`}>
            <svg viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" aria-hidden="true"><path d="M3 9h18l-2 11H5ZM8 9l3-6m5 6-3-6" /></svg>
            <b>{count}</b>
            <span>Cesto</span>
          </Link>
        </nav>
      </div>
      <nav className="categories" aria-label="Categorias">
        <div className="wrap">
          <Link to="/">Todos os produtos</Link>
          {CATEGORIES.map((c) => (
            <Link key={c.id} to={`/?categoria=${c.id}`} aria-current={params.get('categoria') === c.id ? 'page' : undefined}>{c.label}</Link>
          ))}
        </div>
      </nav>
    </header>
  )
}
