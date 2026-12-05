import { Capacitor } from '@capacitor/core'
import { Directory, Filesystem } from '@capacitor/filesystem'
import { Share } from '@capacitor/share'

function base64(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onerror = () => reject(reader.error ?? new Error('读取文件失败'))
    reader.onload = () => {
      const result = String(reader.result || '')
      resolve(result.slice(result.indexOf(',') + 1))
    }
    reader.readAsDataURL(blob)
  })
}

/**
 * Web 保持浏览器下载。Android WebView 对 <a download> 支持不可靠，因此先写入
 * 应用缓存，再打开系统分享面板，由用户保存到相册/文件；不申请宽泛存储权限。
 * CAPACITOR_SERVER_URL 决定原生壳加载的线上地址，不会把 Token 放进 URL。
 */
export async function saveBlobToDevice(blob: Blob, filename: string): Promise<'downloaded' | 'shared'> {
  if (!Capacitor.isNativePlatform()) {
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = filename
    document.body.append(link)
    link.click()
    link.remove()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    return 'downloaded'
  }
  const written = await Filesystem.writeFile({
    path: `guangji/${filename}`,
    data: await base64(blob),
    directory: Directory.Cache,
    recursive: true,
  })
  await Share.share({ title: filename, files: [written.uri] })
  return 'shared'
}
