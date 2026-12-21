import { get, post, request } from './client.js'

// 对应 IOController：/api/v1/io
export const previewImport = (file, entityCode) => {
  const fd = new FormData()
  fd.append('file', file)
  fd.append('entityCode', entityCode)
  return post('/io/import/preview', fd)
}
export const commitImport = (entityCode, batchNo) =>
  post('/io/import/commit', null, { params: { entityCode, batchNo } })
export const getImportResult = (batchNo) => get('/io/import/result/' + batchNo)
export const exportData = (entityCode, query) => post('/io/export', { entityCode, ...query }, { raw: true })
export const getTemplate = (entityCode) => request('/io/templates/' + entityCode, { raw: true })
