import axios from 'axios'

const http = axios.create({
  baseURL: '/api',
  headers: { 'Content-Type': 'application/json' }
})

export default {
  listWorkflows: (params) => http.get('/workflows', { params }),
  searchWorkflows: (name) => http.get('/workflows', { params: { name } }),
  getWorkflow: (id) => http.get(`/workflows/${id}`),
  createWorkflow: (data) => http.post('/workflows', data),
  updateWorkflow: (id, data) => http.put(`/workflows/${id}`, data),
  deleteWorkflow: (id) => http.delete(`/workflows/${id}`),
  parseMermaid: (mermaidSource) => http.post('/mermaid/parse', { mermaidSource }),
  importMermaid: (id, mermaidSource) => http.post(`/workflows/${id}/import/mermaid`, { mermaidSource }),
  executeWorkflow: (id, data) => http.post(`/workflows/${id}/execute`, data),
  getExecution: (id) => http.get(`/executions/${id}`),
  getNodeExecutions: (id) => http.get(`/executions/${id}/nodes`),
  cancelExecution: (id) => http.post(`/executions/${id}/cancel`),
  publishWorkflow: (id) => http.post(`/workflows/${id}/publish`),
  unpublishWorkflow: (id) => http.post(`/workflows/${id}/unpublish`),
  listPublishedWorkflows: () => http.get('/workflows/published')
}
