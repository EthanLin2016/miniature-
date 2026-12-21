import { get, post, put } from './client.js'

// 对应 TaskController：/api/v1/tasks
export const listTasks = (query) => get('/tasks', query)
export const getBoard = (query) => get('/tasks/board', query)
export const getTask = (id) => get('/tasks/' + id)
export const createTask = (dto) => post('/tasks', dto)
export const updateTask = (id, dto) => put('/tasks/' + id, dto)
export const transitionTask = (id, dto) => post('/tasks/' + id + '/transition', dto)
export const moveTask = (id, dto) => put('/tasks/' + id + '/move', dto)
export const setTaskProgress = (id, dto) => put('/tasks/' + id + '/progress', dto)
export const getTaskProgress = (id) => get('/tasks/' + id + '/progress')
