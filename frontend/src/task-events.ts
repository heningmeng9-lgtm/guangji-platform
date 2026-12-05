import { useSessionStore } from './stores/session'

/** Read authenticated SSE without putting credentials in URLs. */
export async function readTaskEvents(id: number, signal: AbortSignal, receive: (name: string, value: any) => void) {
 const response = await fetch(`/api/v1/ai/tasks/${id}/events`, { signal, headers: { Authorization: `Bearer ${useSessionStore().token || ''}` } })
 if (!response.ok || !response.body) throw new Error('任务连接中断，可查询原任务结果。')
 const reader = response.body.getReader(), decoder = new TextDecoder()
 let buffer = '', finished = false
 try {
  while (true) {
   const chunk = await reader.read()
   buffer += decoder.decode(chunk.value, { stream: !chunk.done })
   let match: RegExpExecArray | null
   while ((match = /\r?\n\r?\n/.exec(buffer))) {
    const block = buffer.slice(0, match.index); buffer = buffer.slice(match.index + match[0].length)
    let name = 'message'; const data: string[] = []
    for (const line of block.split(/\r?\n/)) {
     if (line.startsWith('event:')) name = line.slice(6).trim()
     if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''))
    }
    if (!data.length) continue
    receive(name, JSON.parse(data.join('\n')))
    if (name === 'done' || name === 'error') { finished = true; return }
   }
   if (chunk.done) break
  }
  if (!finished) throw new Error('连接已断开，请查询原任务结果；无需重新提问。')
 } finally { await reader.cancel().catch(() => undefined); reader.releaseLock() }
}
