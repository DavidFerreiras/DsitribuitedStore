import { useEffect } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Link, Route, Routes, useLocation } from 'react-router-dom'
import '@fontsource-variable/bricolage-grotesque'
import '@fontsource-variable/hanken-grotesk'
import './styles.css'
import Header from './components/Header'
import { Account, Register, SignIn } from './pages/Account'
import Basket from './pages/Basket'
import Catalog from './pages/Catalog'
import Checkout from './pages/Checkout'
import Orders from './pages/Orders'
import Product from './pages/Product'
import { ShopProvider } from './state'

function App() {
  const { pathname } = useLocation()
  useEffect(() => { window.scrollTo(0, 0) }, [pathname])
  return (
    <>
      <Header />
      <main>
        <Routes>
          <Route path="/" element={<Catalog />} />
          <Route path="/produto/:sku" element={<Product />} />
          <Route path="/cesto" element={<Basket />} />
          <Route path="/checkout" element={<Checkout />} />
          <Route path="/entrar" element={<SignIn />} />
          <Route path="/registar" element={<Register />} />
          <Route path="/conta" element={<Account />} />
          <Route path="/encomendas" element={<Orders />} />
          <Route path="*" element={<div className="wrap notice"><h1>Esta página não existe</h1><Link className="button" to="/">Ver produtos</Link></div>} />
        </Routes>
      </main>
      <footer className="footer"><div className="wrap">
        <p>Loja de demonstração do projeto SIC, ISEL. As encomendas não são enviadas.</p>
      </div></footer>
    </>
  )
}

createRoot(document.getElementById('root')).render(
  <BrowserRouter>
    <ShopProvider><App /></ShopProvider>
  </BrowserRouter>,
)
