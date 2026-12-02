import type { CSSProperties } from 'react'

/** Ícono de marca Volt Kinetic de Erreme: bloque carbón con "E" volt y acento cian. */
export function LogoErreme({ size = 28, style }: { size?: number; style?: CSSProperties }) {
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      aria-hidden="true"
      style={{ flexShrink: 0, display: 'block', ...style }}
    >
      <rect width="64" height="64" rx="14" fill="#0B0F14" />
      <rect x="2" y="2" width="60" height="60" rx="12" stroke="#C6F91F" strokeWidth="2.5" />
      <path d="M17 16H47L43 24H26V28H41L38 35H26V40H45L41 48H17V16Z" fill="#C6F91F" />
      <path d="M46 16L52 24L45 24Z" fill="#22D3EE" />
    </svg>
  )
}
