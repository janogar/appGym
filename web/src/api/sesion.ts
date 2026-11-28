// El access token vive solo en memoria, nunca en localStorage (decisión 88).
// Al recargar la página se pierde y la sesión se recupera con el refresh (T45).

let token: string | null = null
const alTerminar = new Set<() => void>()

export function obtenerToken(): string | null {
  return token
}

export function guardarToken(nuevo: string): void {
  token = nuevo
}

export function borrarToken(): void {
  token = null
}

/** Registra un aviso para cuando la sesión termina. Devuelve la función que lo quita. */
export function alTerminarSesion(callback: () => void): () => void {
  alTerminar.add(callback)
  return () => {
    alTerminar.delete(callback)
  }
}

/** Borra el token y avisa a los registrados que la sesión terminó. */
export function terminarSesion(): void {
  borrarToken()
  alTerminar.forEach((callback) => callback())
}
