import { api } from './api'

const readList = path => api.get(path).then(({data}) => data)

export const getChallengeTemplates = () => readList('/challenges/templates')
export const getChallenges = () => readList('/challenges')
export const getChallenge = id => api.get(`/challenges/${id}`).then(({data}) => data)
export const createChallenge = fields => api.post('/challenges', fields).then(({data}) => data)
export const getChallengeEntries = id => readList(`/challenges/${id}/entries`)
export const recordChallengeEntry = (id, fields) => api.post(`/challenges/${id}/entries`, fields).then(({data}) => data)
export const deleteChallengeEntry = (id, entryId) => api.delete(`/challenges/${id}/entries/${entryId}`)
export const updateChallengeStatus = (id, status) => api.patch(`/challenges/${id}/status`, {status}).then(({data}) => data)

export const getSplits = () => readList('/splits')
export const getSplit = id => api.get(`/splits/${id}`).then(({data}) => data)
export const createSplit = fields => api.post('/splits', fields).then(({data}) => data)
export const updateSplit = (id, fields) => api.put(`/splits/${id}`, fields).then(({data}) => data)
export const deleteSplit = id => api.delete(`/splits/${id}`)
export const settleSplit = (splitId, participantId, fields) =>
  api.post(`/splits/${splitId}/participants/${participantId}/settlements`, fields).then(({data}) => data)
