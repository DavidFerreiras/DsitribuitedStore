export default function Stock({ available }) {
  if (available <= 0) return <span className="stock none">Esgotado</span>
  if (available <= 5) return <span className="stock low">{available === 1 ? 'Última unidade' : `Últimas ${available} unidades`}</span>
  return <span className="stock">Em stock</span>
}
