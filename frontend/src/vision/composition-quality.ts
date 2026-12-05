export type GuideState = 'FREE' | 'ANALYZING' | 'ALIGNING' | 'NEAR_READY' | 'READY' | 'LOST' | 'DEGRADED'
export type NormalizedBox = { x: number; y: number; width: number; height: number; confidence?: number }
export type CompositionAnchor = { id: string; role: 'PERSON' | 'SCENE' | 'OBJECT'; x: number; y: number; roi: NormalizedBox; required: boolean }
export type QualityGates = { minAlignment: number; minSharpness: number; minSubjectVisibility: number; maxTiltDegrees: number; stableMillis: number }
export type CompositionGuide = { cropAllowed?: boolean; version?: number; supported?: boolean; sceneType?: string; confidence?: number; targetFrame?: NormalizedBox | null; desiredSubjectBox?: NormalizedBox | null; anchors?: CompositionAnchor[]; qualityGates?: Partial<QualityGates>; direction?: 'LEFT'|'RIGHT'|'UP'|'DOWN'|'FORWARD'|'BACKWARD'|'HOLD'; cameraInstruction?: string; readyInstruction?: string; fallbackInstruction?: string; /** 取景构图说明，解释为什么这样取景。 */ compositionNote?: string; validForSeconds?: number }
export type FrameQuality = { alignment: number; subjectVisibility: number; sharpness: number; levelness: number; requiredAnchorsVisible: boolean; changedTooMuch: boolean; /** 主体被画面边缘裁断（自拍近景头顶被切）时不得判定为已对准 */ subjectCropped?: boolean }

const defaults: QualityGates = { minAlignment: .82, minSharpness: .48, minSubjectVisibility: .75, maxTiltDegrees: 3, stableMillis: 600 }
export function gatesFor(guide?: CompositionGuide | null): QualityGates { return { ...defaults, ...guide?.qualityGates, stableMillis: Math.max(600, guide?.qualityGates?.stableMillis || 600) } }
export function scoreFrame(frame: FrameQuality): number { return .4 * frame.alignment + .25 * frame.subjectVisibility + .2 * frame.sharpness + .15 * frame.levelness }
function clamp01(value: number): number { return Math.min(1, Math.max(0, value)) }
/**
 * 构图对齐度：AI 给的是「主体应该落在哪个区域」，检测给的是「主体现在在哪里」。
 * 因此比较三件事——主体是否落在目标区域内、主体中心与目标中心的距离、主体尺寸与目标是否匹配。
 * 中心偏移按期望框尺寸归一化，因此与变焦、与画幅无关；
 * AI 目标框自带留白，尺寸只做宽松判定，否则真实拍摄永远无法达到 READY。
 */
export function alignmentFor(observed: NormalizedBox | null, desired: NormalizedBox | null): number {
 if (!observed || !desired) return 0
 const observedArea = observed.width * observed.height, desiredArea = desired.width * desired.height
 if (observedArea <= 0 || desiredArea <= 0) return 0
 const dx = observed.x + observed.width / 2 - desired.x - desired.width / 2
 const dy = observed.y + observed.height / 2 - desired.y - desired.height / 2
 const offset = Math.hypot(dx / desired.width, dy / desired.height)
 const centerScore = 1 - clamp01((offset - .1) / .35)
 const overlapWidth = Math.max(0, Math.min(observed.x + observed.width, desired.x + desired.width) - Math.max(observed.x, desired.x))
 const overlapHeight = Math.max(0, Math.min(observed.y + observed.height, desired.y + desired.height) - Math.max(observed.y, desired.y))
 const containment = clamp01((overlapWidth * overlapHeight) / observedArea)
 const ratio = observedArea / desiredArea
 const sizeScore = ratio < 1 ? clamp01((ratio - .25) / .35) : clamp01((2.5 - ratio) / 1.5)
 return clamp01(.5 * containment + .35 * centerScore + .15 * sizeScore)
}
/** Pure state machine: callers supply monotonic timestamps, making it testable without a camera. */
export class CompositionQualityMachine {
 state: GuideState = 'FREE'; private stableSince = 0
 reset(state: GuideState = 'FREE') { this.state = state; this.stableSince = 0; return this.state }
 analyze() { return this.reset('ANALYZING') }
 degrade() { return this.reset('DEGRADED') }
 update(frame: FrameQuality, gates: QualityGates, now = performance.now()): GuideState {
  if (frame.changedTooMuch || !frame.requiredAnchorsVisible) return this.reset('LOST')
  // 对齐门槛必须作用在真实对齐度上：若拿「清晰 + 看得见 + 不倾斜」的加权总分去比 minAlignment，
  // 主体过大、头顶被截断的坏取景也会被判定为已对准。
  const eligible = frame.alignment >= gates.minAlignment && frame.sharpness >= gates.minSharpness && frame.subjectVisibility >= gates.minSubjectVisibility && !frame.subjectCropped
  if (!eligible) { this.stableSince = 0; this.state = !frame.subjectCropped && frame.alignment >= gates.minAlignment * .86 ? 'NEAR_READY' : 'ALIGNING'; return this.state }
  if (!this.stableSince) this.stableSince = now
  this.state = now - this.stableSince >= gates.stableMillis ? 'READY' : 'NEAR_READY'
  return this.state
 }
}

export function canCropGuide(guide:CompositionGuide|null){
 const frame=guide?.targetFrame, required=guide?.anchors?.filter(anchor=>anchor.required)
 if(guide?.cropAllowed!==true || !frame || !required?.length)return false
 return required.every(({roi})=>roi && roi.x>=frame.x && roi.y>=frame.y
  && roi.x+roi.width<=frame.x+frame.width && roi.y+roi.height<=frame.y+frame.height)
}
