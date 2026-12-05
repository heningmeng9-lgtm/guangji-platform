import * as ort from 'onnxruntime-web'

export type PersonBox = { x: number; y: number; width: number; height: number; confidence: number }

let session: Promise<ort.InferenceSession> | undefined

function model() {
  if (!session) {
    // Build this URL at runtime. A literal `/ort/` makes Vite incorrectly try to
    // transform ONNX Runtime's dynamically imported public `.mjs` file.
    ort.env.wasm.wasmPaths = `${window.location.origin}/ort/`
    ort.env.wasm.numThreads = 1
    session = ort.InferenceSession.create('/models/yolov8n.onnx', { executionProviders: ['wasm'], graphOptimizationLevel: 'all' })
  }
  return session
}

function clamp(value: number) { return Math.max(0, Math.min(1, value)) }

export async function detectPerson(video: HTMLVideoElement): Promise<PersonBox | null> {
  if (!video.videoWidth || !video.videoHeight) return null
  const size = 640
  const canvas = document.createElement('canvas')
  canvas.width = size; canvas.height = size
  const context = canvas.getContext('2d', { willReadFrequently: true })
  if (!context) return null
  context.drawImage(video, 0, 0, size, size)
  const pixels = context.getImageData(0, 0, size, size).data
  const input = new Float32Array(3 * size * size)
  for (let pixel = 0, index = 0; pixel < pixels.length; pixel += 4, index++) {
    input[index] = pixels[pixel] / 255
    input[size * size + index] = pixels[pixel + 1] / 255
    input[2 * size * size + index] = pixels[pixel + 2] / 255
  }
  const runtime = await model()
  const result = await runtime.run({ [runtime.inputNames[0]]: new ort.Tensor('float32', input, [1, 3, size, size]) })
  const output = result[runtime.outputNames[0]]
  const dimensions = output.dims
  const channelsFirst = dimensions.length === 3 && dimensions[1] >= 84
  const count = channelsFirst ? dimensions[2] : dimensions[1]
  let best: { x: number; y: number; width: number; height: number; confidence: number } | null = null
  for (let index = 0; index < count; index++) {
    const at = (channel: number) => channelsFirst ? output.data[channel * count + index] as number : output.data[index * dimensions[2] + channel] as number
    const confidence = at(4)
    if (confidence < .42 || (best && confidence <= best.confidence)) continue
    const width = at(2), height = at(3)
    const ratio = width / height
    // Reject whole-frame and implausible boxes; these occur on blank/overexposed
    // frames and must never be presented as a person to the photographer.
    if (width < 22 || height < 30 || width * height > size * size * .68 || ratio < .18 || ratio > 1.35) continue
    best = { x: at(0) - width / 2, y: at(1) - height / 2, width, height, confidence }
  }
  if (!best) return null
  return { x: clamp(best.x / size), y: clamp(best.y / size), width: clamp(best.width / size), height: clamp(best.height / size), confidence: best.confidence }
}
