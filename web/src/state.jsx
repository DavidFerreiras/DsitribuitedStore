import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import { api } from './api'

function read(storage, key, fallback) {
  try {
    return JSON.parse(storage.getItem(key)) ?? fallback
  } catch {
    return fallback
  }
}

function useStored(storage, key, fallback) {
  const [value, setValue] = useState(() => read(storage, key, fallback))
  useEffect(() => {
    try {
      storage.setItem(key, JSON.stringify(value))
    } catch {
      // private window: lasts until the page is closed
    }
  }, [storage, key, value])
  useEffect(() => {
    // what changes in one tab changes in the others, such as signing out
    const sync = (e) => { if (e.storageArea === storage && (e.key === key || e.key === null)) setValue(read(storage, key, fallback)) }
    window.addEventListener('storage', sync)
    return () => window.removeEventListener('storage', sync)
  }, [storage, key]) // eslint-disable-line
  return [value, setValue]
}

const Shop = createContext(null)
export const useShop = () => useContext(Shop)

export function ShopProvider({ children }) {
  // Both stay when the browser is closed. The session ends when its token expires or the customer signs out
  const [stored, setSession] = useStored(localStorage, 'sic.session', null)
  const [basket, setBasket] = useStored(localStorage, 'sic.basket', {})
  const [catalog, setCatalog] = useState({ status: 'loading', products: [] })

  const session = stored && new Date(stored.expiresAt) > new Date() ? stored : null

  const loadCatalog = useCallback(() => {
    return api.catalog().then(
      (products) => setCatalog({ status: 'ready', products }),
      () => setCatalog((c) => ({ ...c, status: c.products.length ? 'ready' : 'error' })),
    )
  }, [])
  useEffect(() => { loadCatalog() }, [loadCatalog])
  useEffect(() => {
    // while the services start there are no products: keep asking until there are
    if (catalog.status === 'loading' || catalog.products.length) return
    const retry = setTimeout(loadCatalog, 3000)
    return () => clearTimeout(retry)
  }, [catalog, loadCatalog])

  const value = useMemo(() => {
    const lines = Object.entries(basket)
      .map(([sku, quantity]) => ({ ...catalog.products.find((p) => p.sku === sku), quantity }))
      .filter((l) => l.sku)
    return {
      session,
      signIn: setSession,
      signOut: () => setSession(null),
      catalog,
      loadCatalog,
      lines,
      count: lines.reduce((n, l) => n + l.quantity, 0),
      add: (sku, quantity = 1) => setBasket((b) => ({ ...b, [sku]: (b[sku] || 0) + quantity })),
      setQuantity: (sku, quantity) => setBasket(({ [sku]: _, ...rest }) => (quantity > 0 ? { ...rest, [sku]: quantity } : rest)),
      clear: () => setBasket({}),
    }
  }, [session?.token, catalog, basket]) // eslint-disable-line

  return <Shop.Provider value={value}>{children}</Shop.Provider>
}
