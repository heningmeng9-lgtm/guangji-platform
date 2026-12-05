// Register the current camera image against the frame sent for analysis.
// Coordinates are sensor-relative, including for the mirrored selfie preview.
export type MotionSample = { pixels: Uint8Array; width: number; height: number }
export type Shift = { x: number; y: number }

export function sampleCamera(video: HTMLVideoElement, canvas: HTMLCanvasElement): MotionSample {
  canvas.width = 96
  canvas.height = Math.max(16, Math.round(96 * video.videoHeight / video.videoWidth))
  const ctx = canvas.getContext('2d', { willReadFrequently: true })!
  ctx.drawImage(video, 0, 0, canvas.width, canvas.height)
  const data = ctx.getImageData(0, 0, canvas.width, canvas.height).data
  const pixels = new Uint8Array(canvas.width * canvas.height)
  for (let i = 0; i < pixels.length; i++) pixels[i] = (data[i*4] + 2*data[i*4+1] + data[i*4+2]) / 4
  return { pixels, width: canvas.width, height: canvas.height }
}

export function cameraShift(reference: MotionSample, live: MotionSample, previous: Shift): Shift | null {
  const { width, height, pixels } = reference
  if (width !== live.width || height !== live.height) return null
  const originX = Math.round(previous.x * width), originY = Math.round(previous.y * height)
  let best = Infinity, shift: Shift | null = null
  for (let dy = originY-9; dy <= originY+9; dy++) {
    for (let dx = originX-9; dx <= originX+9; dx++) {
      let error = 0, count = 0
      for (let y = 2; y < height-2; y += 3) {
        if (y+dy < 0 || y+dy >= height) continue
        for (let x = 2; x < width-2; x += 3) {
          if (x+dx < 0 || x+dx >= width) continue
          const i = y*width+x
          if (Math.abs(pixels[i+1]-pixels[i-1])+Math.abs(pixels[i+width]-pixels[i-width]) < 12) continue
          error += Math.min(65, Math.abs(pixels[i]-live.pixels[i+dy*width+dx]))
          count++
        }
      }
      if (count < 16) continue
      const score = error/count + .05*Math.hypot(dx-originX,dy-originY)
      if (score < best) { best = score; shift = { x: dx/width, y: dy/height } }
    }
  }
  return best < 28 ? shift : null
}
