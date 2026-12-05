/**
 * 画面特征点：纯前端的 Shi-Tomasi 角点检测，用于在取景画面上呈现 AI 识别到的纹理点。
 * 坐标始终是「源图归一化坐标」，因此变焦与比例切换后依然贴合画面内容。
 */
export type ScenePoint = { x: number; y: number; strength: number }

const WORK_WIDTH = 96
const MIN_DISTANCE = 5
const MAX_POINTS = 44

let cached: ScenePoint[] = []
let lastAt = 0

function grayscale(data: Uint8ClampedArray, width: number, height: number) {
  const gray = new Float32Array(width * height)
  for (let index = 0, pixel = 0; index < data.length; index += 4, pixel++) {
    gray[pixel] = .299 * data[index] + .587 * data[index + 1] + .114 * data[index + 2]
  }
  return gray
}

/** Shi-Tomasi 最小特征值响应，配合非极大值抑制挑选稳定的角点。 */
function corners(gray: Float32Array, width: number, height: number) {
  const response = new Float32Array(width * height)
  let strongest = 0
  for (let y = 1; y < height - 1; y++) {
    for (let x = 1; x < width - 1; x++) {
      let a = 0, b = 0, c = 0
      for (let dy = -1; dy <= 1; dy++) {
        for (let dx = -1; dx <= 1; dx++) {
          const index = (y + dy) * width + (x + dx)
          const gx = gray[index + 1] - gray[index - 1]
          const gy = gray[index + width] - gray[index - width]
          a += gx * gx; b += gx * gy; c += gy * gy
        }
      }
      const trace = a + c
      const discriminant = Math.sqrt(Math.max(0, (a - c) * (a - c) + 4 * b * b))
      const value = (trace - discriminant) / 2
      response[y * width + x] = value
      if (value > strongest) strongest = value
    }
  }
  if (strongest <= 0) return []
  const threshold = strongest * .06
  const picked: ScenePoint[] = []
  for (let y = 2; y < height - 2; y++) {
    for (let x = 2; x < width - 2; x++) {
      const value = response[y * width + x]
      if (value < threshold) continue
      let isMaximum = true
      for (let dy = -1; dy <= 1 && isMaximum; dy++) {
        for (let dx = -1; dx <= 1; dx++) {
          if (!dx && !dy) continue
          if (response[(y + dy) * width + (x + dx)] > value) { isMaximum = false; break }
        }
      }
      if (!isMaximum) continue
      picked.push({ x: x / width, y: y / height, strength: value / strongest })
    }
  }
  return picked.sort((a, b) => b.strength - a.strength)
}

/** 低频检测画面纹理点；检测不可用时保留上一帧结果，不生成假数据。 */
export function detectScenePoints(video: HTMLVideoElement, now = performance.now()): ScenePoint[] {
  if (!video.videoWidth || !video.videoHeight) return cached
  if (now - lastAt < 240) return cached
  lastAt = now
  const height = Math.max(72, Math.round(WORK_WIDTH * video.videoHeight / video.videoWidth))
  const canvas = document.createElement('canvas')
  canvas.width = WORK_WIDTH; canvas.height = height
  const context = canvas.getContext('2d', { willReadFrequently: true })
  if (!context) return cached
  context.drawImage(video, 0, 0, WORK_WIDTH, height)
  const data = context.getImageData(0, 0, WORK_WIDTH, height).data
  const found = corners(grayscale(data, WORK_WIDTH, height), WORK_WIDTH, height)
  if (!found.length) return cached
  const selected: ScenePoint[] = []
  for (const point of found) {
    if (selected.length >= MAX_POINTS) break
    if (selected.some(other => Math.hypot(other.x - point.x, other.y - point.y) * WORK_WIDTH < MIN_DISTANCE)) continue
    selected.push(point)
  }
  cached = selected
  return cached
}

export function resetScenePoints() { cached = []; lastAt = 0 }
