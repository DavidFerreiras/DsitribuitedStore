import { categoryOf } from '../format'

// Drawn here because the data has no photographs. The number of the product picks the colour.
const COLOURS = {
  tee: [['#f4f5f7', '#c9ced8'], ['#1b3a8f', '#122a6b'], ['#d4373a', '#a3252a'], ['#2f7d5b', '#1f5b41']],
  jeans: [['#5f83b8', '#47679a'], ['#2c4470', '#1e3156'], ['#93aecf', '#7592b8'], ['#33363d', '#22252b']],
  sneaker: [['#f4f5f7', '#1b3a8f'], ['#d4373a', '#f4f5f7'], ['#2b2f38', '#e6b93c'], ['#8fb8de', '#f4f5f7']],
}

function Tee([main, dark]) {
  return (
    <g strokeLinejoin="round">
      <path d="M68 32 30 52 16 90l28 12 8-16v96h96V86l8 16 28-12-14-38-38-20c-5 12-17 18-32 18S73 44 68 32Z" fill={main} stroke={dark} strokeWidth="3" />
      <path d="M68 32c5 12 17 18 32 18s27-6 32-18" fill="none" stroke={dark} strokeWidth="6" />
      <path d="M52 86V72m96 14V72" stroke={dark} strokeWidth="3" strokeLinecap="round" />
      <path d="M52 174h96" stroke={dark} strokeWidth="2" strokeDasharray="4 3" />
    </g>
  )
}

function Jeans([main, dark]) {
  return (
    <g strokeLinejoin="round">
      <path d="M62 24h76l12 152h-38L100 78l-12 98H50Z" fill={main} stroke={dark} strokeWidth="3" />
      <path d="M61 38h78" stroke={dark} strokeWidth="3" />
      <path d="M100 38v32m0 0c8 0 12-6 12-32" fill="none" stroke={dark} strokeWidth="2.5" />
      <path d="M66 38c0 14 8 20 20 20m48-20c0 14-4 20-14 20" fill="none" stroke="#e6b93c" strokeWidth="2" strokeDasharray="4 3" />
      <circle cx="100" cy="31" r="3" fill="#e6b93c" />
      <path d="M51 166h37m24 0h37" stroke="#e6b93c" strokeWidth="2" strokeDasharray="4 3" />
    </g>
  )
}

function Sneaker([main, accent]) {
  return (
    <g strokeLinejoin="round" stroke="#3a4153" strokeWidth="3">
      <path d="M26 72c12 8 26 6 36-6l14-4c14 26 38 38 72 44 20 4 30 12 30 28H24c-4-22-4-44 2-62Z" fill={main} />
      <path d="M26 72c12 8 26 6 36-6l6 16c-8 14-26 18-44 14Z" fill={accent} />
      <path d="M60 134c8-26 30-34 60-30" fill="none" stroke={accent} strokeWidth="9" />
      <path d="M20 134h160v8c0 8-6 12-14 12H34c-8 0-14-4-14-12Z" fill="#fff" />
      <path d="m84 76-10 12m22-2-10 12m24-2-10 12" strokeLinecap="round" stroke="#3a4153" />
    </g>
  )
}

const DRAW = { tee: Tee, jeans: Jeans, sneaker: Sneaker }

export default function ProductArt({ name, title }) {
  const kind = categoryOf(name)?.kind || 'tee'
  const number = Number(name.match(/\d+$/)?.[0] || 1)
  return (
    <svg className="art" viewBox="0 0 200 200" role={title ? 'img' : undefined} aria-label={title} aria-hidden={title ? undefined : true}>
      {DRAW[kind](COLOURS[kind][(number - 1) % 4])}
    </svg>
  )
}
