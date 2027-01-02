import { useState } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom'
import { api } from '../api'
import { useShop } from '../state'

const MESSAGES = {
  WRONG_CREDENTIALS: 'O e-mail ou a palavra-passe não estão certos.',
  ALREADY_REGISTERED: 'Este e-mail ou NIF já está registado. Se já tens conta, inicia sessão. Se te registaste numa loja, usa o mesmo e-mail e NIF.',
  INVALID_EMAIL: 'Escreve um e-mail válido, como nome@exemplo.pt.',
  INVALID_PASSWORD: 'A palavra-passe precisa de 8 a 72 caracteres.',
  INVALID_NIF: 'O NIF tem 9 algarismos.',
  INVALID_PHONE: 'Escreve um telefone válido, como 912 345 678.',
  NAME_REQUIRED: 'Escreve o teu nome.',
}
const explain = (e) => MESSAGES[e.code]
  || (e.status === 429 ? 'Demasiadas tentativas. Espera um minuto e tenta de novo.' : 'O serviço de contas não responde. Tenta daqui a pouco.')

/** Only paths of this site, so that a link can't send the customer elsewhere. */
const destination = (params) => (/^\/(?![/\\])/.test(params.get('para') || '') ? params.get('para') : '/')

export function Field({ label, hint, ...input }) {
  return (
    <label className="field">
      <span>{label}</span>
      <input {...input} />
      {hint && <small>{hint}</small>}
    </label>
  )
}

function useAccountForm(action) {
  const { signIn } = useShop()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  async function submit(e) {
    e.preventDefault()
    setBusy(true)
    setError(null)
    try {
      signIn(await action(Object.fromEntries(new FormData(e.target))))
      navigate(destination(params), { replace: true })
    } catch (failure) {
      setError(explain(failure))
      setBusy(false)
    }
  }
  return { submit, error, busy, query: params.toString() && `?${params}` }
}

export function SignIn() {
  const { submit, error, busy, query } = useAccountForm(api.login)
  return (
    <div className="wrap narrow">
      <h1>Iniciar sessão</h1>
      <form className="panel" onSubmit={submit}>
        <Field label="E-mail" name="email" type="email" autoComplete="username" required />
        <Field label="Palavra-passe" name="password" type="password" autoComplete="current-password" required />
        {error && <p className="error" role="alert">{error}</p>}
        <button disabled={busy}>{busy ? 'A iniciar sessão…' : 'Iniciar sessão'}</button>
      </form>
      <p>Ainda não tens conta? <Link to={`/registar${query}`}>Criar conta</Link></p>
    </div>
  )
}

export function Register() {
  const { submit, error, busy, query } = useAccountForm(api.register)
  return (
    <div className="wrap narrow">
      <h1>Criar conta</h1>
      <form className="panel" onSubmit={submit}>
        <Field label="Nome" name="name" autoComplete="name" required />
        <Field label="E-mail" name="email" type="email" autoComplete="email" required />
        <Field label="Palavra-passe" name="password" type="password" autoComplete="new-password" minLength={8} maxLength={72} required hint="Pelo menos 8 caracteres" />
        <Field label="NIF (opcional)" name="nif" inputMode="numeric" pattern="\d{9}" title="9 algarismos" hint="Obrigatório se já te registaste numa das lojas" />
        <Field label="Telefone (opcional)" name="phone" type="tel" autoComplete="tel" />
        <Field label="Morada (opcional)" name="address" autoComplete="street-address" />
        {error && <p className="error" role="alert">{error}</p>}
        <button disabled={busy}>{busy ? 'A criar a conta…' : 'Criar conta'}</button>
      </form>
      <p>Já tens conta? <Link to={`/entrar${query}`}>Iniciar sessão</Link></p>
    </div>
  )
}

export function Account() {
  const { session, signOut } = useShop()
  if (!session) return <Navigate to="/entrar?para=/conta" replace />
  const c = session.customer
  return (
    <div className="wrap narrow">
      <h1>A minha conta</h1>
      <dl className="panel details">
        <dt>Nome</dt><dd>{c.name}</dd>
        <dt>E-mail</dt><dd>{c.email}</dd>
        <dt>NIF</dt><dd>{c.nif || 'Não indicado'}</dd>
        <dt>Telefone</dt><dd>{c.phone || 'Não indicado'}</dd>
        <dt>Morada</dt><dd>{c.address || 'Não indicada'}</dd>
      </dl>
      <p className="row"><Link className="button" to="/encomendas">Ver encomendas</Link><button className="secondary" onClick={signOut}>Terminar sessão</button></p>
    </div>
  )
}
