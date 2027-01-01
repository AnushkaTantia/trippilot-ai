export const MAX_FILE_BYTES = 5 * 1024 * 1024

/** Long enough to read the small letters of a ticket */
const LONGEST_SIDE = 2400

/**
 * Phones take photos that are too big to send over a slow connection. A smaller copy also loses the place where the
 * photo was taken, which nobody on the trip needs to know.
 */
async function smallerPhoto(photo: File): Promise<Blob> {
  const picture = await createImageBitmap(photo).catch(() => {
    throw new Error('This photo cannot be opened here. Take a screenshot of it and add that.')
  })
  const scale = Math.min(1, LONGEST_SIDE / Math.max(picture.width, picture.height))
  const canvas = document.createElement('canvas')
  canvas.width = Math.round(picture.width * scale)
  canvas.height = Math.round(picture.height * scale)
  const drawing = canvas.getContext('2d')
  if (!drawing) throw new Error('This browser cannot read photos. Add a PDF.')
  // Parts that let the background through would become black.
  drawing.fillStyle = 'white'
  drawing.fillRect(0, 0, canvas.width, canvas.height)
  drawing.drawImage(picture, 0, 0, canvas.width, canvas.height)
  picture.close()
  return new Promise((resolve, reject) =>
    canvas.toBlob(
      (blob) => (blob ? resolve(blob) : reject(new Error('This photo cannot be opened here.'))),
      'image/jpeg',
      0.85,
    ),
  )
}

/** Makes a ticket ready to send, or says in plain words what is wrong with it. */
export async function prepared(file: File): Promise<Blob> {
  const content = file.type.startsWith('image/') ? await smallerPhoto(file) : file
  if (content.size > MAX_FILE_BYTES) {
    throw new Error('This file is bigger than 5 MB. Take a photo or a screenshot of the page with the ticket.')
  }
  return content
}

/** "240 KB" */
export function fileSize(bytes: number): string {
  return bytes < 1024 * 1024
    ? `${Math.max(1, Math.round(bytes / 1024))} KB`
    : `${(bytes / 1024 / 1024).toFixed(1)} MB`
}
