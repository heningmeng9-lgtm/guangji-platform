import { FilesetResolver, PoseLandmarker } from '@mediapipe/tasks-vision'

export type PoseGuideBox = { x: number; y: number; width: number; height: number; confidence: number; /** 头顶关键点（未外扩）纵坐标，用于判断头顶是否被画面上边缘裁断 */ headTop?: number }

let landmarker: Promise<PoseLandmarker> | null = null

async function getLandmarker() {
  if (!landmarker) landmarker = (async () => {
    const files = await FilesetResolver.forVisionTasks('/mediapipe')
    return PoseLandmarker.createFromOptions(files, {
      baseOptions: { modelAssetPath: '/models/pose_landmarker_lite.task' },
      runningMode: 'VIDEO',
      numPoses: 1,
      minPoseDetectionConfidence: .55,
      minPosePresenceConfidence: .55,
      minTrackingConfidence: .55,
    })
  })()
  return landmarker
}

export async function detectPoseGuide(video: HTMLVideoElement): Promise<PoseGuideBox | null> {
  const result = (await getLandmarker()).detectForVideo(video, performance.now())
  const pose = result.landmarks[0]
  if (!pose?.length) return null
  const visible = pose.filter(point => (point.visibility ?? 1) >= .5)
  if (visible.length < 5) return null
  const xs = visible.map(point => point.x), ys = visible.map(point => point.y)
  const left = Math.max(0, Math.min(...xs) - .08), right = Math.min(1, Math.max(...xs) + .08)
  const top = Math.max(0, Math.min(...ys) - .1), bottom = Math.min(1, Math.max(...ys) + .1)
  return { x: left, y: top, width: right - left, height: bottom - top, confidence: visible.reduce((sum, point) => sum + (point.visibility ?? 1), 0) / visible.length, headTop: Math.max(0, Math.min(...ys)) }
}
