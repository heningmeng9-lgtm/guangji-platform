/// <reference lib="webworker" />
declare const self: DedicatedWorkerGlobalScope
let last: ImageData | null = null
self.onmessage = ({ data }: MessageEvent<{ image: ImageData }>) => {
 const image = data.image
 if (!last) { last = image; self.postMessage({ motion: 0 }); return }
 let delta = 0, samples = 0
 for (let y = 8; y < image.height; y += 12) for (let x = 8; x < image.width; x += 12) { const i = (y * image.width + x) * 4; delta += Math.abs(image.data[i] - last.data[i]); samples++ }
 last = image; self.postMessage({ motion: samples ? delta / samples / 255 : 0 })
}
export {}
