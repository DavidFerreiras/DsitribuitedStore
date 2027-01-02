export class ApiError extends Error {
  constructor(status, body) {
    super(body?.error || body?.message || `HTTP ${status}`)
    this.status = status
    this.code = body?.code
    this.body = body
  }
}

async function call(path, { token, body } = {}) {
  let response
  try {
    response = await fetch(`/api/${path}`, {
      method: body ? 'POST' : 'GET',
      headers: {
        ...(body && { 'Content-Type': 'application/json' }),
        ...(token && { Authorization: `Bearer ${token}` }),
      },
      body: body && JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0)
  }
  const data = await response.json().catch(() => null)
  if (!response.ok) throw new ApiError(response.status, data)
  return data
}

export const api = {
  catalog: () => call('catalog'),
  stores: (sku) => call(`catalog/${encodeURIComponent(sku)}/stores`),
  register: (customer) => call('register', { body: customer }),
  login: (credentials) => call('login', { body: credentials }),
  orders: (token) => call('orders', { token }),
  order: (token, order) => call('orders', { token, body: order }),
}
