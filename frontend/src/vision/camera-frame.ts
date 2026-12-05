/**
 * 取景几何：所有构图坐标都保存在「源图归一化坐标系」（0-1 相对摄像头源画面），
 * 变焦、比例切换、AI 构图框都只是这层坐标到取景框的映射，因此三者永远一致。
 */
export type NormalizedRect = { x: number; y: number; width: number; height: number }

export type FrameGeometry = {
  /** 取景框在预览容器内的像素位置 */
  frame: { left: number; top: number; width: number; height: number }
  /** 显示源画面的元素在取景框内的像素位置与尺寸 */
  element: { left: number; top: number; width: number; height: number }
  /** 当前可见的源图区域（源图归一化坐标） */
  visible: NormalizedRect
}

export const ZOOM_MIN = .5
export const ZOOM_MAX = 3
export const ZOOM_STEPS = [.5, 1, 2, 3] as const

export function clampZoom(value: number): number {
  if (!Number.isFinite(value)) return 1
  return Math.min(ZOOM_MAX, Math.max(ZOOM_MIN, Math.round(value * 100) / 100))
}

/** 取景框在预览容器内按比例居中；宽高由像素计算，不依赖 aspect-ratio。 */
export function frameRect(containerWidth: number, containerHeight: number, ratio: number) {
  if (!containerWidth || !containerHeight || !ratio) return { left: 0, top: 0, width: containerWidth, height: containerHeight }
  const height = containerHeight
  const width = height * ratio
  if (width <= containerWidth) return { left: (containerWidth - width) / 2, top: 0, width, height }
  const scaledWidth = containerWidth
  return { left: 0, top: (containerHeight - scaledWidth / ratio) / 2, width: scaledWidth, height: scaledWidth / ratio }
}

/**
 * 计算取景框、显示元素与可见源图区域。
 * zoom >= 1 时显示元素放大并被取景框裁切（裁掉更多画面）；
 * zoom < 1 时退回完整传感器画面并在框内留边，模拟超广角端。
 */
export function frameGeometry(
  containerWidth: number,
  containerHeight: number,
  ratio: number,
  sourceWidth: number,
  sourceHeight: number,
  zoom: number,
  target?: NormalizedRect | null,
  progress = 0,
): FrameGeometry {
  const frame = frameRect(containerWidth, containerHeight, ratio)
  if (!sourceWidth || !sourceHeight) {
    return { frame, element: { left: 0, top: 0, width: frame.width, height: frame.height }, visible: { x: 0, y: 0, width: 1, height: 1 } }
  }
  const coverScale = Math.max(frame.width / sourceWidth, frame.height / sourceHeight)
  const containScale = Math.min(frame.width / sourceWidth, frame.height / sourceHeight)
  const initialScale = zoom < 1 ? containScale : coverScale * zoom
  const finalScale = target && target.width > 0 && target.height > 0
    ? Math.max(initialScale, coverScale, Math.min(frame.width / (target.width * sourceWidth), frame.height / (target.height * sourceHeight)))
    : initialScale
  const scale = initialScale + (finalScale - initialScale) * progress
  function offset(size: number, viewport: number, center: number) {
    const desired = viewport / 2 - size * (.5 + (center - .5) * progress)
    return size <= viewport ? (viewport - size) / 2 : Math.max(viewport - size, Math.min(0, desired))
  }
  const elementWidth = sourceWidth * scale
  const elementHeight = sourceHeight * scale
  const elementLeft = offset(elementWidth, frame.width, target ? target.x + target.width / 2 : .5)
  const elementTop = offset(elementHeight, frame.height, target ? target.y + target.height / 2 : .5)
  const visibleLeft = Math.max(0, -elementLeft / scale)
  const visibleTop = Math.max(0, -elementTop / scale)
  const visibleRight = Math.min(sourceWidth, (frame.width - elementLeft) / scale)
  const visibleBottom = Math.min(sourceHeight, (frame.height - elementTop) / scale)
  return {
    frame,
    element: { left: elementLeft, top: elementTop, width: elementWidth, height: elementHeight },
    visible: {
      x: visibleLeft / sourceWidth,
      y: visibleTop / sourceHeight,
      width: Math.max(0.001, (visibleRight - visibleLeft) / sourceWidth),
      height: Math.max(0.001, (visibleBottom - visibleTop) / sourceHeight),
    },
  }
}

/** 源图归一化坐标 → 取景框内百分比坐标。 */
export function sourceToView(box: NormalizedRect, geometry: FrameGeometry, mirrored = false): NormalizedRect {
  const { frame, element } = geometry
  const width = box.width * element.width / frame.width
  const height = box.height * element.height / frame.height
  const left = (element.left + box.x * element.width) / frame.width
  return { x: mirrored ? 1 - left - width : left, y: (element.top + box.y * element.height) / frame.height, width, height }
}

/** 取景框内百分比坐标 → 源图归一化坐标。 */
export function viewToSource(box: NormalizedRect, geometry: FrameGeometry, mirrored = false): NormalizedRect {
  const { frame, element } = geometry
  const left = mirrored ? 1 - box.x - box.width : box.x
  return {
    x: (left * frame.width - element.left) / element.width,
    y: (box.y * frame.height - element.top) / element.height,
    width: box.width * frame.width / element.width,
    height: box.height * frame.height / element.height,
  }
}

/**
 * 自动变焦：把当前主体放大到 AI 期望的主体占比。
 * observed 为源图归一化的主体框，desiredShare 为期望主体占分析画面的比例。
 */
export function recommendedZoom(
  observed: NormalizedRect | null,
  desiredShare: number | null,
  visibleWidth: number,
): number | null {
  if (!observed || !desiredShare || observed.width <= 0 || visibleWidth <= 0) return null
  const observedShare = observed.width / visibleWidth
  if (observedShare <= 0) return null
  return clampZoom(Math.min(desiredShare / observedShare, 2.2))
}
