import { reactive } from 'vue'

type DialogState = {
  open: boolean
  kind: 'confirm' | 'prompt'
  message: string
  value: string
  placeholder: string
  confirmText: string
  destructive: boolean
}

export const dialog = reactive<DialogState>({
  open: false, kind: 'confirm', message: '', value: '', placeholder: '', confirmText: '确定', destructive: false,
})

let resolveDialog: ((value: string | boolean | null) => void) | null = null

function open(kind: DialogState['kind'], message: string, value = '', options: { placeholder?: string; confirmText?: string; destructive?: boolean } = {}) {
  dialog.kind = kind; dialog.message = message; dialog.value = value; dialog.placeholder = options.placeholder || ''
  dialog.confirmText = options.confirmText || '确定'; dialog.destructive = Boolean(options.destructive); dialog.open = true
  return new Promise<string | boolean | null>(resolve => { resolveDialog = resolve })
}

export async function confirm(message: string, options?: { confirmText?: string; destructive?: boolean }) {
  return (await open('confirm', message, '', options)) === true
}

export async function prompt(message: string, initialValue = '', options?: { placeholder?: string; confirmText?: string }) {
  const result = await open('prompt', message, initialValue, options)
  return typeof result === 'string' ? result : null
}

export function closeDialog(result: string | boolean | null) {
  if (!dialog.open) return
  dialog.open = false
  resolveDialog?.(result)
  resolveDialog = null
}
