export type OpenCvLike = { Mat?: unknown; goodFeaturesToTrack?: Function; calcOpticalFlowPyrLK?: Function; ORB?: { create: Function } }
let loading: Promise<OpenCvLike | null> | null = null
/** OpenCV is deliberately only requested after a scene guide needs it. */
export function loadOpenCv(): Promise<OpenCvLike | null> {
 if (loading) return loading
 loading = new Promise(resolve => {
  const existing = (window as Window & { cv?: OpenCvLike }).cv
  if (existing?.goodFeaturesToTrack) return resolve(existing)
  const script = document.createElement('script'); script.async = true; script.src = '/opencv/opencv.js'
  const done = () => resolve((window as Window & { cv?: OpenCvLike }).cv || null)
  script.onload = () => window.setTimeout(done, 0); script.onerror = () => resolve(null)
  document.head.append(script)
 })
 return loading
}
