import { renovar } from './cliente'
import { ErrorApi, errorDeRed } from './errores'
import type { components } from './esquema'
import { obtenerToken } from './sesion'

export type ClipTecnica = components['schemas']['ClipTecnicaResponse']

export const MAXIMO_CLIP_BYTES = 100 * 1024 * 1024

function errorDeXhr(xhr: XMLHttpRequest): ErrorApi {
  const titulo = xhr.statusText || 'Error'
  const generico = 'Ocurrió un error inesperado. Probá de nuevo en un rato.'
  try {
    const cuerpo = JSON.parse(xhr.responseText) as { title?: unknown; detail?: unknown }
    const tituloProblema = typeof cuerpo.title === 'string' ? cuerpo.title : null
    const detalleProblema = typeof cuerpo.detail === 'string' ? cuerpo.detail : null
    if (tituloProblema !== null || detalleProblema !== null) {
      return new ErrorApi(
        xhr.status,
        tituloProblema ?? titulo,
        detalleProblema ?? tituloProblema ?? generico,
      )
    }
  } catch {
    // Respuesta sin JSON (por ejemplo 413 del proxy).
  }
  if (xhr.status === 413) {
    return new ErrorApi(413, 'Archivo muy grande', 'El clip no puede pesar más de 100 MB.')
  }
  return new ErrorApi(xhr.status, titulo, generico)
}

function enviarXhr(url: string, archivo: File, alProgreso: (porcentaje: number) => void): Promise<XMLHttpRequest> {
  return new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest()
    xhr.open('POST', new URL(url, window.location.origin).toString())
    // Sin corte por tiempo: por datos móviles puede tardar varios minutos (T88, T89).
    xhr.timeout = 0
    const token = obtenerToken()
    if (token !== null) {
      xhr.setRequestHeader('Authorization', `Bearer ${token}`)
    }
    xhr.upload.onprogress = (evento) => {
      if (evento.lengthComputable && evento.total > 0) {
        alProgreso(Math.min(100, Math.round((evento.loaded / evento.total) * 100)))
      }
    }
    xhr.onload = () => resolve(xhr)
    xhr.onerror = () => reject(errorDeRed())
    xhr.onabort = () => reject(errorDeRed())

    const datos = new FormData()
    datos.append('archivo', archivo)
    xhr.send(datos)
  })
}

/**
 * Sube el clip de una serie con progreso (XMLHttpRequest, porque fetch no
 * expone el progreso de subida) y renueva el token una vez ante un 401.
 */
export async function subirClipConProgreso(
  jugadorId: number,
  planId: number,
  serieId: number,
  archivo: File,
  alProgreso: (porcentaje: number) => void,
): Promise<ClipTecnica> {
  if (archivo.size > MAXIMO_CLIP_BYTES) {
    throw new ErrorApi(400, 'Archivo muy grande', 'El clip no puede pesar más de 100 MB.')
  }
  const url = `/api/jugadores/${jugadorId}/planes/${planId}/series/${serieId}/clip`
  let xhr = await enviarXhr(url, archivo, alProgreso)
  if (xhr.status === 401) {
    await renovar()
    alProgreso(0)
    xhr = await enviarXhr(url, archivo, alProgreso)
  }
  if (xhr.status < 200 || xhr.status >= 300) {
    throw errorDeXhr(xhr)
  }
  return JSON.parse(xhr.responseText) as ClipTecnica
}
