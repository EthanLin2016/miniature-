import { get, post, request } from './client.js'

// 对应 ProjectController：/api/v1/projects
export const listProjects = (pageNum, pageSize) => get('/projects', { pageNum, pageSize })
export const getProject = (id) => get('/projects/' + id)
export const createProject = (dto) => post('/projects', dto)
export const getProjectProgress = (id) => get('/projects/' + id + '/progress')

// 模板下载走二进制响应，单独保留原始 Response
export const downloadTemplate = (entityCode) =>
  request('/io/templates/' + entityCode, { raw: true })
