import './styles.css'
import { listProjects } from './api/project.js'

const btn = document.getElementById('check')
const result = document.getElementById('result')
const detail = document.getElementById('detail')

btn.addEventListener('click', async () => {
  btn.disabled = true
  result.className = 'result'
  result.textContent = '检测中…'
  detail.hidden = true
  try {
    const data = await listProjects(1, 1)
    result.className = 'result ok'
    result.textContent = '✓ 后端已连通 /api/v1/projects'
    detail.hidden = false
    detail.textContent = JSON.stringify(data, null, 2).slice(0, 2000)
  } catch (e) {
    result.className = 'result fail'
    result.textContent = '✗ ' + e.message
    detail.hidden = false
    detail.textContent = '说明：后端未启动、未闭合 C1 鉴权，或代理目标不正确时均会出现此提示。'
  } finally {
    btn.disabled = false
  }
})
