import { api } from './api'

function readProfile(data) {
  if (!data?.id || !data.occupation || typeof data.onboardingCompleted !== 'boolean') {
    throw new Error('Could not read the financial profile.')
  }
  return data
}

export async function getProfile(signal) {
  try {
    return readProfile((await api.get('/profile', { signal })).data)
  } catch (error) {
    if (error.status === 404 && error.message === 'Financial profile not found') return null
    throw error
  }
}

export async function saveProfile(fields, signal) {
  const { data } = await api.put('/profile', fields, { signal })
  return readProfile(data)
}

export async function getRecommendations(signal) {
  const { data } = await api.get('/profile/recommendations', { signal })
  if (!Array.isArray(data) || !data.every(item => typeof item === 'string')) throw new Error('Could not read your recommendations.')
  return data
}

export async function getIncomeSources(signal) {
  const { data } = await api.get('/income-sources', { signal })
  if (!Array.isArray(data)) throw new Error('Could not read your income sources.')
  return data
}

export async function getIncomeComparison(from, to, signal) {
  const { data } = await api.get('/income-sources/comparison', { params: { from, to }, signal })
  if (!Array.isArray(data?.sources) || !Number.isFinite(data.actualIncome) || !Number.isFinite(data.unassignedActualIncome)) {
    throw new Error('Could not read the income comparison.')
  }
  return data
}

export async function createIncomeSource(source, signal) {
  const { data } = await api.post('/income-sources', { ...source, active: true, primary: false }, { signal })
  if (!data?.id) throw new Error('Could not confirm the saved income source.')
  return data
}

export async function updateIncomeSource(id, source, signal) {
  const { data } = await api.put(`/income-sources/${id}`, { ...source, active: true }, { signal })
  return data
}

export async function deactivateIncomeSource(id, signal) {
  await api.delete(`/income-sources/${id}`, { signal })
}
