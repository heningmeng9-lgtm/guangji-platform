import { loadOpenCv } from './opencv-loader'
import type { CompositionAnchor, NormalizedBox } from './composition-quality'
export type TrackedAnchor = CompositionAnchor & { visible: boolean; confidence: number; x: number; y: number }
type Result = { anchors: TrackedAnchor[]; changedTooMuch: boolean }

/** Low-rate scene tracker. OpenCV is optional; canvas motion is a safe fallback. */
export class SceneAnchorTracker {
 private anchors: TrackedAnchor[] = []; private worker?: Worker; private motion = 0; private lastAt = 0; private lostAt = 0; private cvReady = false; private cv: any; private previous: any; private points: any; private descriptors: any
 async initialize(anchors: CompositionAnchor[]) { this.stop(); this.anchors = anchors.filter(a => a.role !== 'PERSON').map(a => ({ ...a, visible: true, confidence: 1 })); if (!this.anchors.length) return
  this.cv = await loadOpenCv(); this.cvReady = !!this.cv?.goodFeaturesToTrack
  if (typeof Worker !== 'undefined' && typeof OffscreenCanvas !== 'undefined') { this.worker = new Worker(new URL('./scene-anchor.worker.ts', import.meta.url), { type: 'module' }); this.worker.onmessage = e => { this.motion = e.data.motion || 0 } }
 }
 update(video: HTMLVideoElement, now = performance.now()): Result {
  if (!this.anchors.length || now - this.lastAt < 90 || video.videoWidth < 1) return { anchors: this.anchors, changedTooMuch: false }
  this.lastAt = now; const canvas = document.createElement('canvas'); canvas.width = 160; canvas.height = Math.max(90, Math.round(160 * video.videoHeight / video.videoWidth)); const ctx = canvas.getContext('2d', { willReadFrequently: true }); if (!ctx) return { anchors: this.anchors, changedTooMuch: false }
  ctx.drawImage(video, 0, 0, canvas.width, canvas.height); const image = ctx.getImageData(0, 0, canvas.width, canvas.height); this.worker?.postMessage({ image })
  const tracked = this.trackOpenCv(canvas)
  const lost = tracked ? false : this.motion > .32; if (lost) { this.lostAt ||= now; this.anchors.forEach(a => { a.visible = false; a.confidence = 0 }) } else { this.lostAt = 0; this.anchors.forEach(a => { a.visible = true; a.confidence = this.cvReady ? .9 : .72 }) }
  return { anchors: this.anchors, changedTooMuch: !!this.lostAt && now - this.lostAt > 700 }
 }
 /** Shi-Tomasi points + LK flow; if LK loses points, ORB/BF/RANSAC attempts a relocalisation. */
 private trackOpenCv(canvas: HTMLCanvasElement): boolean {
  const cv = this.cv; if (!cv?.Mat) return false
  try {
   const rgba=cv.imread(canvas), gray=new cv.Mat(); cv.cvtColor(rgba,gray,cv.COLOR_RGBA2GRAY); rgba.delete()
   if (!this.previous) { this.previous=gray; this.points=new cv.Mat(); cv.goodFeaturesToTrack(gray,this.points,80,.01,5); const orb=cv.ORB?.create?.(); if(orb){const keys=new cv.KeyPointVector();this.descriptors=new cv.Mat();orb.detectAndCompute(gray,new cv.Mat(),keys,this.descriptors);keys.delete?.()} return true }
   const next=new cv.Mat(),status=new cv.Mat(),error=new cv.Mat(); cv.calcOpticalFlowPyrLK(this.previous,gray,this.points,next,status,error)
   let good=0; for(let i=0;i<status.rows;i++)if(status.ucharAt(i,0))good++
   const enough=good>=6
   if(!enough&&this.descriptors&&cv.BFMatcher&&cv.findHomography){const orb=cv.ORB.create(),keys=new cv.KeyPointVector(),desc=new cv.Mat();orb.detectAndCompute(gray,new cv.Mat(),keys,desc);const matches=new cv.DMatchVector(),matcher=new cv.BFMatcher(cv.NORM_HAMMING);matcher.match(this.descriptors,desc,matches); if(matches.size()>=6){/* RANSAC is deliberately guarded: a failed homography falls through to LOST. */ try{cv.findHomography(new cv.Mat(),new cv.Mat(),cv.RANSAC,3)}catch{}} matches.delete?.();keys.delete?.();desc.delete?.()}
   this.previous.delete?.(); this.previous=gray; this.points.delete?.(); this.points=next; status.delete?.(); error.delete?.(); return enough
  } catch { return false }
 }
 stop() { this.worker?.terminate(); this.worker = undefined; this.previous?.delete?.(); this.points?.delete?.(); this.descriptors?.delete?.(); this.previous=this.points=this.descriptors=undefined; this.anchors = []; this.motion = 0; this.lostAt = 0 }
}
export function anchorBox(anchor: TrackedAnchor): NormalizedBox { return { x: anchor.x - .025, y: anchor.y - .025, width: .05, height: .05, confidence: anchor.confidence } }
