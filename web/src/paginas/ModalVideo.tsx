import { ActionIcon, AspectRatio, Modal } from '@mantine/core'

import { IconoPlay } from '../componentes/Iconos'
import { embedYoutube } from './youtube'

export interface VideoAbierto {
  nombre: string
  url: string
}

/** Botón chico ▶ al lado de ejercicios con link válido de YouTube. */
export function BotonVideo({
  nombre,
  video,
  alAbrir,
}: {
  nombre: string
  video?: string | null
  alAbrir: (video: VideoAbierto) => void
}) {
  if (!video || embedYoutube(video) === null) {
    return null
  }
  return (
    <ActionIcon
      variant="light"
      color="cyan"
      size="sm"
      radius="xl"
      style={{ flexShrink: 0 }}
      aria-label={`Ver video de ${nombre}`}
      onClick={(evento) => {
        evento.stopPropagation()
        alAbrir({ nombre, url: video })
      }}
    >
      <IconoPlay size={11} />
    </ActionIcon>
  )
}

/** Modal con el reproductor de YouTube; recién monta el iframe cuando se abre. */
export function ModalVideo({ video, alCerrar }: { video: VideoAbierto | null; alCerrar: () => void }) {
  const embedUrl = video === null ? null : embedYoutube(video.url)
  return (
    <Modal opened={video !== null} onClose={alCerrar} title={video?.nombre ?? ''} size="lg" centered>
      {video !== null && embedUrl !== null && (
        <AspectRatio ratio={16 / 9}>
          <iframe
            src={embedUrl}
            title={`Video de ${video.nombre}`}
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            allowFullScreen
            style={{ border: 0, width: '100%', height: '100%' }}
          />
        </AspectRatio>
      )}
    </Modal>
  )
}
