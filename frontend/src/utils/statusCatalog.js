import { reactive } from 'vue'
import api from '../api'

const catalog = reactive({
  loaded: false,
  version: '',
  groups: {}
})

let loading = null

export async function loadStatusCatalog(force = false) {
  if (catalog.loaded && !force) return catalog
  if (loading && !force) return loading
  loading = api.get('/config/status-catalog')
      .then(({ data }) => {
        const groups = {}
        for (const group of data.statusGroups || []) groups[group.code] = group.options || []
        catalog.groups = groups
        catalog.version = data.version || ''
        catalog.loaded = true
        return catalog
      })
      .catch(() => catalog)
      .finally(() => { loading = null })
  return loading
}

export function statusInfo(entity, code) {
  const definition = (catalog.groups[entity] || []).find(item => item.value === code)
  return {
    text: definition?.label || '状态更新中',
    description: definition?.description || '',
    cls: statusClass(code)
  }
}

function statusClass(code) {
  if (['APPROVED', 'COMPLETED', 'PAID', 'RECOMMENDED'].includes(code)) return 'st-pass'
  if (code === 'REJECTED') return 'st-reject'
  if (['CANCELED', 'CLOSED', 'ENDED', 'VOIDED', 'HISTORY'].includes(code)) return 'st-info'
  return 'st-pending'
}
