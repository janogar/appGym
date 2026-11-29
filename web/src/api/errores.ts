/** Error de un pedido a la API: lo que la web muestra al usuario. */
export class ErrorApi extends Error {
  readonly status: number
  readonly titulo: string
  readonly detalle: string

  constructor(status: number, titulo: string, detalle: string) {
    super(detalle)
    this.name = 'ErrorApi'
    this.status = status
    this.titulo = titulo
    this.detalle = detalle
  }
}

const DETALLE_GENERICO = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'

export function errorDeRed(): ErrorApi {
  return new ErrorApi(0, 'Sin conexión', 'No se pudo conectar con el servidor')
}

/**
 * Convierte una respuesta que no es 2xx en un ErrorApi, con el title y el detail
 * del ProblemDetail (decisión 40) cuando lo trae.
 */
export async function errorDeRespuesta(respuesta: Response): Promise<ErrorApi> {
  const titulo = respuesta.statusText || 'Error'
  let cuerpo: unknown
  try {
    cuerpo = await respuesta.json()
  } catch {
    return new ErrorApi(respuesta.status, titulo, DETALLE_GENERICO)
  }
  if (typeof cuerpo !== 'object' || cuerpo === null) {
    return new ErrorApi(respuesta.status, titulo, DETALLE_GENERICO)
  }
  const problema = cuerpo as { title?: unknown; detail?: unknown }
  const tituloProblema = typeof problema.title === 'string' ? problema.title : null
  const detalleProblema = typeof problema.detail === 'string' ? problema.detail : null
  if (tituloProblema === null && detalleProblema === null) {
    return new ErrorApi(respuesta.status, titulo, DETALLE_GENERICO)
  }
  return new ErrorApi(
    respuesta.status,
    tituloProblema ?? titulo,
    detalleProblema ?? tituloProblema ?? DETALLE_GENERICO,
  )
}

const MAXIMO_DE_REINTENTOS = 3

/**
 * Para el retry de las consultas de TanStack Query: un ErrorApi 4xx no se
 * reintenta (se muestra enseguida); los errores de red (status 0), los 5xx y
 * cualquier otro error se reintentan hasta 3 veces, como hace TanStack por defecto.
 */
export function reintentar(fallos: number, error: unknown): boolean {
  if (error instanceof ErrorApi && error.status >= 400 && error.status <= 499) {
    return false
  }
  return fallos < MAXIMO_DE_REINTENTOS
}
